package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.auth.TwoFactorSetup;
import io.swagger.v3.oas.annotations.media.Schema;

public record TwoFactorSetupResponse(

        @Schema(description = "Secreto en Base32, para teclearlo a mano en la app si no se puede escanear el QR", example = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
        String secret,

        @Schema(description = "URI para pintar como código QR", example = "otpauth://totp/Revibe%3Amaria%40example.com?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP&issuer=Revibe&algorithm=SHA1&digits=6&period=30")
        String otpauthUri) {

    public static TwoFactorSetupResponse from(TwoFactorSetup setup) {
        return new TwoFactorSetupResponse(setup.secret(), setup.otpauthUri());
    }

    @Override
    public String toString() {
        return "TwoFactorSetupResponse[]";
    }
}
