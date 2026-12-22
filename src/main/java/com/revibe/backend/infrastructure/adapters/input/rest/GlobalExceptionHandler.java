package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.domain.exception.*;
import com.revibe.backend.infrastructure.adapters.input.rest.logging.LogContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Convierte excepciones en respuestas RFC 9457 (ProblemDetail, application/problem+json). Heredar de
 * ResponseEntityExceptionHandler hace que los errores estándar de Spring (JSON mal formado, método no permitido...)
 * también salgan como ProblemDetail.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Cualquier excepción sin handler propio es un fallo nuestro: se registra con la traza y la app recibe un 500
     * genérico (sin detalles internos) con el id de petición, para encontrar el log si el usuario lo reporta.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Error no controlado en {} {}", request.getMethod(), request.getRequestURI(), ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ha ocurrido un error inesperado");
        pd.setTitle("Error interno");
        pd.setProperty("requestId", MDC.get(LogContext.REQUEST_ID));
        return pd;
    }

    /** Los errores estándar de Spring que acaban en 5xx también son fallos nuestros. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(@NonNull
    Exception ex, @Nullable
    Object body, @NonNull
    HttpHeaders headers, @NonNull
    HttpStatusCode statusCode, @NonNull
    WebRequest request) {
        if (statusCode.is5xxServerError()) {
            log.error("Error {} en {}", statusCode.value(), request.getDescription(false), ex);
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ProblemDetail handleUserAlreadyExists(UserAlreadyExistsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Usuario ya existente");
        pd.setProperty("field", ex.getField().name().toLowerCase(java.util.Locale.ROOT));
        return pd;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        pd.setTitle("Credenciales incorrectas");
        return pd;
    }

    /** 403 con "status" (pending / suspended) para que la app sepa qué pantalla enseñar. */
    @ExceptionHandler(AccountNotActiveException.class)
    public ProblemDetail handleAccountNotActive(AccountNotActiveException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Cuenta no activa");
        pd.setProperty("status", ex.getStatus().name().toLowerCase(Locale.ROOT));
        return pd;
    }

    /** 429 con Retry-After (segundos), la cabecera estándar para decirle al cliente cuándo reintentar. */
    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ProblemDetail> handleTooManyRequests(TooManyRequestsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        pd.setTitle("Demasiados intentos");
        pd.setProperty("retryAfterSeconds", ex.getRetryAfter().toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfter().toSeconds()))
                .body(pd);
    }

    @ExceptionHandler(InvalidPasswordResetCodeException.class)
    public ProblemDetail handleInvalidPasswordResetCode(InvalidPasswordResetCodeException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("Código no válido");
        return pd;
    }

    @ExceptionHandler(InvalidTwoFactorCodeException.class)
    public ProblemDetail handleInvalidTwoFactorCode(InvalidTwoFactorCodeException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        pd.setTitle("Código 2FA no válido");
        return pd;
    }

    @ExceptionHandler(InvalidTwoFactorStateException.class)
    public ProblemDetail handleInvalidTwoFactorState(InvalidTwoFactorStateException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Estado de la 2FA no válido");
        return pd;
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(SessionNotFoundException.class)
    public ProblemDetail handleSessionNotFound(SessionNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Sesión no encontrada");
        return pd;
    }

    @ExceptionHandler(PrivateProfileException.class)
    public ProblemDetail handlePrivateProfile(PrivateProfileException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Cuenta privada");
        return pd;
    }

    @ExceptionHandler(UsernameChangeTooSoonException.class)
    public ProblemDetail handleUsernameChangeTooSoon(UsernameChangeTooSoonException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Username cambiado hace poco");
        pd.setProperty("nextChangeAt", ex.getNextChangeAt().toString());
        return pd;
    }

    @ExceptionHandler(InvalidUserDataException.class)
    public ProblemDetail handleInvalidUserData(InvalidUserDataException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(InvalidEventDataException.class)
    public ProblemDetail handleInvalidEventData(InvalidEventDataException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos del evento no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(EventNotFoundException.class)
    public ProblemDetail handleEventNotFound(EventNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(NotEventOrganizerException.class)
    public ProblemDetail handleNotEventOrganizer(NotEventOrganizerException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin permiso");
        return pd;
    }

    @ExceptionHandler(EventNotEditableException.class)
    public ProblemDetail handleEventNotEditable(EventNotEditableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Evento no editable");
        return pd;
    }

    @ExceptionHandler(AlreadyParticipantException.class)
    public ProblemDetail handleAlreadyParticipant(AlreadyParticipantException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Ya participas");
        return pd;
    }

    @ExceptionHandler(EventFullException.class)
    public ProblemDetail handleEventFull(EventFullException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Evento completo");
        return pd;
    }

    @ExceptionHandler(EventNotJoinableException.class)
    public ProblemDetail handleEventNotJoinable(EventNotJoinableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("No puedes unirte");
        return pd;
    }

    @ExceptionHandler(NotParticipantException.class)
    public ProblemDetail handleNotParticipant(NotParticipantException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("No participas");
        return pd;
    }

    @ExceptionHandler(OwnerCannotLeaveException.class)
    public ProblemDetail handleOwnerCannotLeave(OwnerCannotLeaveException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("El organizador no puede salir");
        return pd;
    }

    @ExceptionHandler(SocialRelationNotFoundException.class)
    public ProblemDetail handleSocialRelationNotFound(SocialRelationNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(SocialRelationConflictException.class)
    public ProblemDetail handleSocialRelationConflict(SocialRelationConflictException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Conflicto con la relación");
        return pd;
    }

    @ExceptionHandler(InvalidChatMessageException.class)
    public ProblemDetail handleInvalidChatMessage(InvalidChatMessageException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos del mensaje no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(ChatNotAvailableException.class)
    public ProblemDetail handleChatNotAvailable(ChatNotAvailableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin acceso al chat");
        return pd;
    }

    @ExceptionHandler(ChatMessageNotFoundException.class)
    public ProblemDetail handleChatMessageNotFound(ChatMessageNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(EventAccessDeniedException.class)
    public ProblemDetail handleEventAccessDenied(EventAccessDeniedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin acceso al evento");
        return pd;
    }

    @ExceptionHandler(ParticipantNotRemovableException.class)
    public ProblemDetail handleParticipantNotRemovable(ParticipantNotRemovableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("No se puede quitar al participante");
        return pd;
    }

    @ExceptionHandler(ParticipantNotFoundException.class)
    public ProblemDetail handleParticipantNotFound(ParticipantNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(RoleChangeNotAllowedException.class)
    public ProblemDetail handleRoleChangeNotAllowed(RoleChangeNotAllowedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("No se puede cambiar el rol");
        return pd;
    }

    @ExceptionHandler(NoPendingInvitationException.class)
    public ProblemDetail handleNoPendingInvitation(NoPendingInvitationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Sin invitación pendiente");
        return pd;
    }

    /** Errores de @Valid: devolvemos un mapa campo -> mensaje para que la app los pinte. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            @NonNull
            HttpHeaders headers,
            @NonNull
            HttpStatusCode status,
            @NonNull
            WebRequest request) {
        Map<String, String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() == null ? "Valor no válido" : fe.getDefaultMessage(),
                        (first, second) -> first));

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(pd);
    }

    // ---------- Tricount ----------

    @ExceptionHandler(InvalidExpenseDataException.class)
    public ProblemDetail handleInvalidExpenseData(InvalidExpenseDataException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos del gasto no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(InvalidSettlementException.class)
    public ProblemDetail handleInvalidSettlement(InvalidSettlementException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos del pago no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(ExpenseNotFoundException.class)
    public ProblemDetail handleExpenseNotFound(ExpenseNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Gasto no encontrado");
        return pd;
    }

    @ExceptionHandler(SettlementNotFoundException.class)
    public ProblemDetail handleSettlementNotFound(SettlementNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Pago no encontrado");
        return pd;
    }

    @ExceptionHandler(ExpenseNotEditableException.class)
    public ProblemDetail handleExpenseNotEditable(ExpenseNotEditableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("No puedes modificar este gasto");
        return pd;
    }

    @ExceptionHandler(SettlementActionNotAllowedException.class)
    public ProblemDetail handleSettlementActionNotAllowed(SettlementActionNotAllowedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Acción no permitida");
        return pd;
    }

    @ExceptionHandler(EventExpensesClosedException.class)
    public ProblemDetail handleEventExpensesClosed(EventExpensesClosedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Gastos cerrados");
        return pd;
    }

    @ExceptionHandler(SettlementNotPendingException.class)
    public ProblemDetail handleSettlementNotPending(SettlementNotPendingException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Pago ya confirmado");
        return pd;
    }

    @ExceptionHandler(ClientRequestIdConflictException.class)
    public ProblemDetail handleClientRequestIdConflict(ClientRequestIdConflictException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Petición duplicada");
        return pd;
    }

    // ----- Álbum -----

    @ExceptionHandler(InvalidPhotoException.class)
    public ProblemDetail handleInvalidPhoto(InvalidPhotoException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Datos de la foto o el vídeo no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(AlbumNotOpenException.class)
    public ProblemDetail handleAlbumNotOpen(AlbumNotOpenException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Álbum cerrado");
        return pd;
    }

    @ExceptionHandler(AlbumLimitExceededException.class)
    public ProblemDetail handleAlbumLimitExceeded(AlbumLimitExceededException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        pd.setTitle("Límite del álbum");
        return pd;
    }

    @ExceptionHandler(PhotoNotFoundException.class)
    public ProblemDetail handlePhotoNotFound(PhotoNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Foto no encontrada");
        return pd;
    }

    @ExceptionHandler(PhotoDeleteNotAllowedException.class)
    public ProblemDetail handlePhotoDeleteNotAllowed(PhotoDeleteNotAllowedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("No puedes borrar esta foto");
        return pd;
    }

    /** 409: la app puede reintentar la confirmación en unos segundos. */
    @ExceptionHandler(PhotoUploadNotCompletedException.class)
    public ProblemDetail handlePhotoUploadNotCompleted(PhotoUploadNotCompletedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Subida sin terminar");
        return pd;
    }

    /** 410: esa subida ya no vale, hay que pedir otra URL. */
    @ExceptionHandler(PhotoUploadExpiredException.class)
    public ProblemDetail handlePhotoUploadExpired(PhotoUploadExpiredException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.GONE, ex.getMessage());
        pd.setTitle("Subida caducada");
        return pd;
    }

    @ExceptionHandler(PhotoRejectedException.class)
    public ProblemDetail handlePhotoRejected(PhotoRejectedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        pd.setTitle("Foto rechazada");
        return pd;
    }

    // ----- Publicaciones -----

    @ExceptionHandler(InvalidPostDataException.class)
    public ProblemDetail handleInvalidPostData(InvalidPostDataException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Datos de la publicación no válidos");
        pd.setTitle("Validación fallida");
        pd.setProperty("errors", Map.of(ex.getField(), ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ProblemDetail handleNotificationNotFound(NotificationNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Notificación no encontrada");
        return pd;
    }

    @ExceptionHandler(ReportTargetNotFoundException.class)
    public ProblemDetail handleReportTargetNotFound(ReportTargetNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(CannotReportOwnContentException.class)
    public ProblemDetail handleCannotReportOwnContent(CannotReportOwnContentException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("Denuncia no válida");
        return pd;
    }

    @ExceptionHandler(NotModeratorException.class)
    public ProblemDetail handleNotModerator(NotModeratorException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin permiso");
        return pd;
    }

    @ExceptionHandler(CannotBanModeratorException.class)
    public ProblemDetail handleCannotBanModerator(CannotBanModeratorException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin permiso");
        return pd;
    }

    @ExceptionHandler(UserNotBannedException.class)
    public ProblemDetail handleUserNotBanned(UserNotBannedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("No encontrado");
        return pd;
    }

    @ExceptionHandler(ReportNotFoundException.class)
    public ProblemDetail handleReportNotFound(ReportNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Denuncia no encontrada");
        return pd;
    }

    @ExceptionHandler(ReportAlreadyResolvedException.class)
    public ProblemDetail handleReportAlreadyResolved(ReportAlreadyResolvedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Denuncia ya resuelta");
        return pd;
    }

    @ExceptionHandler(PostNotFoundException.class)
    public ProblemDetail handlePostNotFound(PostNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Publicación no encontrada");
        return pd;
    }

    @ExceptionHandler(NotPostAuthorException.class)
    public ProblemDetail handleNotPostAuthor(NotPostAuthorException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin permiso");
        return pd;
    }

    @ExceptionHandler(AlbumNotRevealedException.class)
    public ProblemDetail handleAlbumNotRevealed(AlbumNotRevealedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Álbum sin revelar");
        return pd;
    }

    @ExceptionHandler(CommentNotFoundException.class)
    public ProblemDetail handleCommentNotFound(CommentNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Comentario no encontrado");
        return pd;
    }

    @ExceptionHandler(CommentDeleteNotAllowedException.class)
    public ProblemDetail handleCommentDeleteNotAllowed(CommentDeleteNotAllowedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Sin permiso");
        return pd;
    }
}
