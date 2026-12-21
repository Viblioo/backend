package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.converter;

import com.revibe.backend.domain.model.FollowRequestStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/** FollowRequestStatus.PENDING en Java <-> 'pending' en follow_request.status. */
@Converter
public class FollowRequestStatusConverter implements AttributeConverter<FollowRequestStatus, String> {

    @Override
    public String convertToDatabaseColumn(FollowRequestStatus status) {
        return status == null ? null : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public FollowRequestStatus convertToEntityAttribute(String value) {
        return value == null ? null : FollowRequestStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
