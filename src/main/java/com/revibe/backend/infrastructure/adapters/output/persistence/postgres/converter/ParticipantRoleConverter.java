package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter;

import com.revibe.backend.domain.model.ParticipantRole;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/**
 * ParticipantRole.OWNER en Java <-> 'owner' en la columna event_participant.role.
 */
@Converter
public class ParticipantRoleConverter implements AttributeConverter<ParticipantRole, String> {

    @Override
    public String convertToDatabaseColumn(ParticipantRole role) {
        return role == null ? null : role.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public ParticipantRole convertToEntityAttribute(String value) {
        return value == null ? null : ParticipantRole.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
