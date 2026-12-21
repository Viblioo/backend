package com.revibe.backend.infrastructure.adapters.input.rest.dto;

public record TwoFactorStatusResponse(boolean enabled, int backupCodesRemaining) {
}
