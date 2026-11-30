package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity;

import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter.ParticipantRoleConverter;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter.ParticipantStatusConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Mapeo JPA de event_participant (V3__events.sql). */
@Entity
@Table(name = "event_participant")
@Getter
@Setter
@NoArgsConstructor
public class EventParticipantEntity {

    @EmbeddedId
    private EventParticipantId id;

    @Convert(converter = ParticipantRoleConverter.class)
    @Column(nullable = false, length = 10)
    private ParticipantRole role;

    @Convert(converter = ParticipantStatusConverter.class)
    @Column(nullable = false, length = 10)
    private ParticipantStatus status;

    @Column(name = "invited_by")
    private UUID invitedBy;

    @Column(name = "last_read_message_id")
    private UUID lastReadMessageId;

    @Column(name = "chat_muted_until")
    private Instant chatMutedUntil;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
