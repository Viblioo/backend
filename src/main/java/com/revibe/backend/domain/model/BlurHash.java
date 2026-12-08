package com.revibe.backend.domain.model;

/**
 * Comprueba el formato de un BlurHash (https://blurha.sh): la versión borrosa de la foto que la galería enseña hasta
 * endsAt. Lo calcula la app al subir, así el servidor nunca entrega la foto real antes de tiempo. El primer carácter
 * dice cuántas componentes tiene y de ahí sale la longitud exacta.
 */
public final class BlurHash {

    private static final String BASE83 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz#$%*+,-.:;=?@[]^_{|}~";

    /** 9x9 componentes, el máximo del formato: 4 + 2·81. */
    public static final int MAX_LENGTH = 166;

    private BlurHash() {
    }

    public static boolean isValid(String hash) {
        if (hash == null || hash.length() < 6 || hash.length() > MAX_LENGTH) {
            return false;
        }
        for (int i = 0; i < hash.length(); i++) {
            if (BASE83.indexOf(hash.charAt(i)) < 0) {
                return false;
            }
        }
        int sizeFlag = BASE83.indexOf(hash.charAt(0));
        int componentsX = sizeFlag % 9 + 1;
        int componentsY = sizeFlag / 9 + 1;
        return hash.length() == 4 + 2 * componentsX * componentsY;
    }
}
