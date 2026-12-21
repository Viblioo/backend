package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Mapeo JPA de user_2fa (V1__extensions_and_users.sql). Una fila por usuario, con su id como clave. */
@Entity
@Table(name = "user_2fa")
@Getter
@Setter
@NoArgsConstructor
public class TwoFactorEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** Secreto TOTP cifrado (ver TwoFactorSecretCipher). */
    @Column(name = "secret_enc", nullable = false)
    private byte[] secretEnc;

    /** NULL = setup empezado pero sin confirmar con un código. */
    @Column(name = "enabled_at")
    private Instant enabledAt;
}
