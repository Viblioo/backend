package com.revibe.backend.application.ports.output.security;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Tabla user_2fa_backup_code. Solo entran y salen hashes, nunca los códigos. */
public interface BackupCodeRepositoryPort {

    /** Borra los códigos que tuviera y guarda estos. */
    void replace(UUID userId, List<String> codeHashes, Instant createdAt);

    /** Marca el código como usado si existía sin usar. Atómico: dos logins a la vez no gastan el mismo dos veces. */
    boolean consume(UUID userId, String codeHash, Instant usedAt);

    int countUnused(UUID userId);

    void deleteAll(UUID userId);
}
