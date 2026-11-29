package com.revibe.backend.infrastructure.adapters.output.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifra los secretos TOTP antes de guardarlos en user_2fa.secret_enc. A diferencia de una contraseña no se puede
 * guardar un hash: para comprobar un código hace falta el secreto en claro. Así, una copia de la BD sin la clave no
 * sirve para generar códigos.
 * <p>
 * AES-256-GCM (cifra y además detecta si alguien ha tocado el dato). Formato: IV de 12 bytes + texto cifrado con el
 * tag.
 */
@Component
public class TwoFactorSecretCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKey key;

    /**
     * @param base64Key
     *            32 bytes aleatorios en Base64. Generar con {@code openssl rand -base64 32}. Si se pierde o se cambia,
     *            los secretos guardados dejan de poder leerse y esos usuarios tendrán que volver a configurar la 2FA.
     */
    public TwoFactorSecretCipher(@Value("${revibe.two-factor.encryption-key}")
    String base64Key) {
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(base64Key.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("revibe.two-factor.encryption-key no es Base64 válido", e);
        }
        if (raw.length != KEY_BYTES) {
            throw new IllegalStateException(
                    "revibe.two-factor.encryption-key debe tener %d bytes (tiene %d)".formatted(KEY_BYTES, raw.length));
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    public byte[] encrypt(String plaintext) {
        try {
            var iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv); // nunca repetir IV con la misma clave en GCM
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(IV_BYTES + encrypted.length).put(iv).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar el secreto 2FA", e);
        }
    }

    public String decrypt(byte[] stored) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, stored, 0, IV_BYTES));
            byte[] plain = cipher.doFinal(stored, IV_BYTES, stored.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo descifrar el secreto 2FA (¿ha cambiado la clave?)", e);
        }
    }
}
