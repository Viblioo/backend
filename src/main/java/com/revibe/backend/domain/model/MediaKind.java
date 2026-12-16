package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidPhotoException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Imágenes que sube un usuario fuera del álbum (avatar...). La key la genera siempre el servidor dentro de la carpeta
 * del usuario ({prefijo}/{userId}/...), así nadie puede usar como suya una foto de otro ni una del álbum secreto.
 */
public enum MediaKind {

    AVATAR("avatars", 5L * 1024 * 1024);

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private final String prefix;
    private final long maxBytes;

    MediaKind(String prefix, long maxBytes) {
        this.prefix = prefix;
        this.maxBytes = maxBytes;
    }

    public long maxBytes() {
        return maxBytes;
    }

    /** Devuelve el tipo normalizado o lanza InvalidPhotoException. */
    public String validate(@Nullable
    String contentType, long sizeBytes) {
        String type = normalize(contentType);
        if (type == null || !EXTENSIONS.containsKey(type)) {
            throw new InvalidPhotoException("contentType", "Solo se admiten imágenes JPEG, PNG o WebP");
        }
        if (sizeBytes < 1) {
            throw new InvalidPhotoException("sizeBytes", "La imagen está vacía");
        }
        if (sizeBytes > maxBytes) {
            throw new InvalidPhotoException("sizeBytes", "La imagen ocupa más de " + maxBytes / (1024 * 1024) + " MB");
        }
        return type;
    }

    /** Key nueva para un fichero de este tipo del usuario. */
    public String newKey(UUID ownerId, UUID fileId, String contentType) {
        return prefix + "/" + ownerId + "/" + fileId + "." + EXTENSIONS.get(normalize(contentType));
    }

    /** true si la key es de este tipo, del usuario, y la ha podido generar el servidor (sin rutas raras). */
    public boolean belongsTo(@Nullable
    String key, UUID ownerId) {
        if (key == null) {
            return false;
        }
        String folder = prefix + "/" + ownerId + "/";
        if (!key.startsWith(folder)) {
            return false;
        }
        String file = key.substring(folder.length());
        return !file.isEmpty() && !file.contains("/") && !file.contains("..") && !file.contains("\\");
    }

    public static @Nullable String normalize(@Nullable
    String contentType) {
        if (contentType == null) {
            return null;
        }
        int semicolon = contentType.indexOf(';');
        String type = semicolon >= 0 ? contentType.substring(0, semicolon) : contentType;
        return type.strip().toLowerCase(Locale.ROOT);
    }
}
