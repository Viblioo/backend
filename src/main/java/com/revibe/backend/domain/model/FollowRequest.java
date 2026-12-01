package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.SocialRelationConflictException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** senderId pide seguir a receiverId, que tiene la cuenta privada y tiene que aceptarlo. */
@Getter
@AllArgsConstructor
public class FollowRequest {
    private UUID id;
    private UUID senderId;
    private UUID receiverId;
    private FollowRequestStatus status;
    private Instant createdAt;
    private Instant respondedAt;

    /** Solicitud nueva: id y createdAt los pone la base de datos / Hibernate al guardarla. */
    public static FollowRequest pending(UUID senderId, UUID receiverId) {
        return new FollowRequest(null, senderId, receiverId, FollowRequestStatus.PENDING, null, null);
    }

    public boolean isPending() {
        return status == FollowRequestStatus.PENDING;
    }

    /** Solo el receptor. */
    public void accept(Instant now) {
        close(FollowRequestStatus.ACCEPTED, now);
    }

    /** Solo el receptor. */
    public void reject(Instant now) {
        close(FollowRequestStatus.REJECTED, now);
    }

    /** Solo el emisor (o el sistema, p. ej. al bloquear). */
    public void cancel(Instant now) {
        close(FollowRequestStatus.CANCELLED, now);
    }

    private void close(FollowRequestStatus newStatus, Instant now) {
        if (!isPending()) {
            throw SocialRelationConflictException.requestNotPending();
        }
        this.status = newStatus;
        this.respondedAt = now;
    }
}
