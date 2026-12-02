package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity;

import com.revibe.backend.domain.model.ChatMessageType;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter.ChatMessageTypeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Mapeo JPA de event_message (V11__event_chats.sql). Los inserts van por una consulta nativa con ON CONFLICT (ver
 * ChatMessageJpaRepository.insertIfAbsent); la entidad se usa para leer.
 */
@Entity
@Table(name = "event_message")
@Getter
@Setter
@NoArgsConstructor
public class ChatMessageEntity {

    /** UUIDv7 generado en la app: sin @GeneratedValue. */
    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    /** Null en los mensajes system. */
    @Column(name = "sender_id")
    private UUID senderId;

    @Convert(converter = ChatMessageTypeConverter.class)
    @Column(nullable = false, length = 12)
    private ChatMessageType type;

    @Column(columnDefinition = "text")
    private String body;

    /** JSON en texto; Hibernate lo lee de la columna jsonb. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String payload;

    @Column(name = "client_message_id")
    private UUID clientMessageId;

    /** Lo pone el dominio con el Clock, no la base de datos. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "edited_at")
    private Instant editedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
