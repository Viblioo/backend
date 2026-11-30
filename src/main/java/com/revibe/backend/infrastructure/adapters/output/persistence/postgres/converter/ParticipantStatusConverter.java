package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter;

import com.revibe.backend.domain.model.ParticipantStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/** ParticipantStatus.ACCEPTED en Java <-> 'accepted' en event_participant.status. */
@Converter
public class ParticipantStatusConverter implements AttributeConverter<ParticipantStatus, String> {

    @Override
    public String convertToDatabaseColumn(ParticipantStatus status) {
        return status == null ? null : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public ParticipantStatus convertToEntityAttribute(String value) {
        return value == null ? null : ParticipantStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
