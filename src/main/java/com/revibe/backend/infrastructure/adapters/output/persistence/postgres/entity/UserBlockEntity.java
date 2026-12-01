package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/** Mapeo JPA de user_block (V2__social.sql). */
@Entity
@Table(name = "user_block")
@Getter
@Setter
@NoArgsConstructor
public class UserBlockEntity {

    @EmbeddedId
    private UserBlockId id;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
