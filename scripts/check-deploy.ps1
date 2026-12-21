<#
.SYNOPSIS
    Comprueba un despliegue del backend: salud, latencia, seguridad y certificado TLS.

.DESCRIPTION
    1. Salud: /actuator/health y el estado de cada componente (Postgres, Redis, Neo4j...).
    2. Latencia: N peticiones seguidas a /actuator/health (cada una hace ping a las bases de datos).
    3. Seguridad: la API pide token, Swagger y los endpoints sensibles de actuator no están expuestos,
       y las cabeceras de seguridad llegan.
    4. Certificado: días que le quedan (solo con https).
    Termina con código 1 si algo falla, así sirve también en un pipeline.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\check-deploy.ps1 -BaseUrl https://api.midominio.com

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\check-deploy.ps1 -BaseUrl http://localhost:8080 -Requests 100 -MaxP95Ms 300
#>
param(
    [Parameter(Mandatory = $true)][string]$BaseUrl,
    [int]$Requests = 50,
    [int]$MaxP95Ms = 500,
    [int]$MinCertDays = 14
)

$ErrorActionPreference = 'Stop'
try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 -bor [Net.SecurityProtocolType]::Tls13
} catch {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}
Add-Type -AssemblyName System.Net.Http

$BaseUrl = $BaseUrl.TrimEnd('/')
$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(10)

$script:failures = 0
$script:warnings = 0

function Write-Result([string]$level, [string]$message) {
    switch ($level) {
        'OK' { Write-Host "  [OK]    $message" -ForegroundColor Green }
        'AVISO' { $script:warnings++; Write-Host "  [AVISO] $message" -ForegroundColor Yellow }
        'FALLO' { $script:failures++; Write-Host "  [FALLO] $message" -ForegroundColor Red }
    }
}

function Invoke-Timed([string]$path) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $response = $client.GetAsync("$BaseUrl$path").GetAwaiter().GetResult()
    $body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
    $sw.Stop()
    [pscustomobject]@{
        Status   = [int]$response.StatusCode
        Body     = $body
        Ms       = $sw.Elapsed.TotalMilliseconds
        Response = $response
    }
}

function Get-Percentile([double[]]$sorted, [double]$p) {
    $index = [math]::Max(0, [math]::Ceiling($p / 100 * $sorted.Count) - 1)
    $sorted[$index]
}

Write-Host "`nComprobando $BaseUrl" -ForegroundColor Cyan

# ---------------------------------------------------------------- 1. Salud
Write-Host "`n1. Salud"
try {
    $health = Invoke-Timed '/actuator/health'
} catch {
    $cause = $_.Exception
    while ($cause.InnerException) { $cause = $cause.InnerException }
    if ($cause -is [System.Threading.Tasks.TaskCanceledException]) {
        Write-Result 'FALLO' "No respondió en $($client.Timeout.TotalSeconds) s (¿alguna base de datos no contesta?)"
    } else {
        Write-Result 'FALLO' "No responde: $($cause.Message)"
    }
    exit 1
}

if ($health.Status -eq 200) {
    Write-Result 'OK' ("HTTP 200 en {0:N0} ms (primera petición: incluye DNS, conexión y TLS)" -f $health.Ms)
} else {
    Write-Result 'FALLO' "HTTP $($health.Status) (503 = algún componente está DOWN)"
}

$healthJson = $null
try { $healthJson = $health.Body | ConvertFrom-Json } catch { Write-Result 'FALLO' 'La respuesta no es JSON' }

if ($healthJson) {
    if ($healthJson.components) {
        foreach ($component in $healthJson.components.PSObject.Properties) {
            $status = $component.Value.status
            $level = if ($status -eq 'UP') { 'OK' } else { 'FALLO' }
            Write-Result $level ("{0,-12} {1}" -f $component.Name, $status)
        }
    } else {
        Write-Result 'AVISO' "Estado global $($healthJson.status), sin desglose por componente (management.endpoint.health.show-components)"
    }
}

# ---------------------------------------------------------------- 2. Latencia
Write-Host "`n2. Latencia ($Requests peticiones a /actuator/health, conexión reutilizada)"
$times = New-Object System.Collections.Generic.List[double]
$errors = 0
for ($i = 0; $i -lt $Requests; $i++) {
    try {
        $r = Invoke-Timed '/actuator/health'
        $times.Add($r.Ms)
        if ($r.Status -ne 200) { $errors++ }
    } catch {
        $errors++
    }
}

if ($times.Count -gt 0) {
    $sorted = [double[]]($times | Sort-Object)
    $p95 = Get-Percentile $sorted 95
    Write-Host ("         min {0,6:N0}  med {1,6:N0}  p95 {2,6:N0}  p99 {3,6:N0}  max {4,6:N0}   (ms)" -f `
            $sorted[0], (Get-Percentile $sorted 50), $p95, (Get-Percentile $sorted 99), $sorted[-1])
    if ($p95 -le $MaxP95Ms) {
        Write-Result 'OK' ("p95 {0:N0} ms <= {1} ms" -f $p95, $MaxP95Ms)
    } else {
        Write-Result 'FALLO' ("p95 {0:N0} ms > {1} ms" -f $p95, $MaxP95Ms)
    }
}
if ($errors -eq 0) {
    Write-Result 'OK' 'Sin errores'
} else {
    Write-Result 'FALLO' "$errors de $Requests peticiones fallaron o no dieron 200"
}

# ---------------------------------------------------------------- 3. Seguridad
Write-Host "`n3. Seguridad"
if ($BaseUrl -notlike 'https://*') {
    Write-Result 'AVISO' 'Sin HTTPS: en producción la API debe ir detrás de TLS'
}

$me = Invoke-Timed '/api/v1/users/me'
if ($me.Status -eq 401) {
    Write-Result 'OK' 'La API exige token (/api/v1/users/me sin token -> 401)'
} else {
    Write-Result 'FALLO' "/api/v1/users/me sin token devolvió $($me.Status), se esperaba 401"
}

foreach ($path in '/actuator/env', '/actuator/beans', '/actuator/heapdump') {
    $r = Invoke-Timed $path
    if ($r.Status -eq 200) {
        Write-Result 'FALLO' "$path está expuesto"
    } else {
        Write-Result 'OK' "$path no accesible ($($r.Status))"
    }
}

$docs = Invoke-Timed '/v3/api-docs'
if ($docs.Status -eq 200) {
    Write-Result 'AVISO' 'Swagger/OpenAPI está público (SWAGGER_ENABLED=false para quitarlo)'
} else {
    Write-Result 'OK' "Swagger no expuesto ($($docs.Status))"
}

foreach ($header in 'Strict-Transport-Security', 'X-Content-Type-Options', 'X-Frame-Options', 'Content-Security-Policy') {
    if ($health.Response.Headers.Contains($header)) {
        Write-Result 'OK' "Cabecera $header"
    } else {
        Write-Result 'AVISO' "Falta la cabecera $header (¿la quita el proxy?)"
    }
}

# ---------------------------------------------------------------- 4. Certificado
if ($BaseUrl -like 'https://*') {
    Write-Host "`n4. Certificado TLS"
    $servicePoint = [Net.ServicePointManager]::FindServicePoint([Uri]$BaseUrl)
    if ($servicePoint.Certificate) {
        $cert = New-Object System.Security.Cryptography.X509Certificates.X509Certificate2 $servicePoint.Certificate
        $days = [math]::Floor(($cert.NotAfter - (Get-Date)).TotalDays)
        $message = "Caduca el {0:yyyy-MM-dd} (quedan {1} días) - {2}" -f $cert.NotAfter, $days, $cert.Subject
        if ($days -ge $MinCertDays) { Write-Result 'OK' $message } else { Write-Result 'FALLO' $message }
    } else {
        Write-Result 'AVISO' 'No se pudo leer el certificado'
    }
}

# ---------------------------------------------------------------- Resumen
$client.Dispose()
Write-Host ''
if ($script:failures -gt 0) {
    Write-Host "RESULTADO: $($script:failures) fallo(s), $($script:warnings) aviso(s)" -ForegroundColor Red
    exit 1
}
Write-Host "RESULTADO: todo OK, $($script:warnings) aviso(s)" -ForegroundColor Green
exit 0
