package com.revibe.backend.application.ports.input.auth;

public record TwoFactorLoginCommand(String challengeToken, String code, String clientIp) {

    @Override
    public String toString() {
        return "TwoFactorLoginCommand[clientIp=%s]".formatted(clientIp);
    }
}
