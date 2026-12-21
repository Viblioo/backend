package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Mapeo JPA de user_settings (V1__extensions_and_users.sql). Una fila por usuario, con su id como clave. */
@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
public class UserSettingsEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** JSON en texto ({"tipo": true|false}); Hibernate lo escribe como jsonb. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "notif_prefs", nullable = false, columnDefinition = "jsonb")
    private String notifPrefs;

    @Column(nullable = false, length = 5)
    private String language;
}
