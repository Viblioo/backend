package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Códigos de respaldo en claro. Solo aparecen en esta respuesta. */
public record BackupCodesResponse(
        @Schema(description = "10 códigos de un solo uso, formato xxxxx-xxxxx")
        List<String> backupCodes) {

    @Override
    public String toString() {
        return "BackupCodesResponse[]";
    }
}
