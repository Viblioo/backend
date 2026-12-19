package com.revibe.backend.application.ports.input.auth;

/** Para la pantalla de Seguridad: si la 2FA está activa y cuántos códigos de respaldo le quedan. */
public record TwoFactorStatus(boolean enabled, int backupCodesRemaining) {
}
