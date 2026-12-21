package com.revibe.backend.application.ports.output.user;

import com.revibe.backend.domain.model.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface UserRepositoryPort {

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Optional<User> findById(UUID id);

    /** Búsqueda sin distinguir mayúsculas (la columna es citext). */
    Optional<User> findByUsername(String username);

    /** Búsqueda sin distinguir mayúsculas (la columna es citext). */
    Optional<User> findByEmail(String email);

    /**
     * Guarda el usuario y devuelve el resultado con id y createdAt. Si la BD rechaza el insert por username/email
     * duplicado lanza UserAlreadyExistsException.
     */
    User save(User user);

    /**
     * Pasa el usuario de PENDING a ACTIVE y marca el email como verificado. Devuelve false si no estaba PENDING.
     */
    boolean activate(UUID userId, Instant verifiedAt);

    /** Borra las cuentas PENDING creadas antes de {@code cutoff} y devuelve cuántas. */
    int deletePendingCreatedBefore(Instant cutoff);

    void updatePasswordHash(UUID userId, String passwordHash);

    /**
     * Ids de usuarios ACTIVE con id mayor que {@code afterId}, ordenados por id (paginación por clave). Para recorrer
     * todos, empezar con el UUID 00000000-... y pasar el último id de cada página.
     */
    List<UUID> findActiveIdsAfter(UUID afterId, int limit);

    boolean updateIsPrivate(UUID userId, boolean isPrivate);

    /** true si la cuenta es privada. false también si el usuario no existe. */
    boolean isPrivate(UUID userId);

    /** Nombre, apellidos y bio (null = vacío). */
    void updateProfile(UUID userId, String firstName, @Nullable
    String lastName, @Nullable
    String bio);

    /**
     * Cambia el username y guarda cuándo. Si ya es de otro lanza UserAlreadyExistsException (USERNAME).
     */
    void updateUsername(UUID userId, String username, Instant changedAt);

    /** Cambia la key del avatar (null = sin avatar). */
    void updateAvatarKey(UUID userId, @Nullable
    String avatarKey);

    /** El usuario bloqueando su fila hasta el commit: para cambios que leen y luego escriben. */
    Optional<User> findByIdForUpdate(UUID id);

    /** Cambia el email (ya verificado). Si ya es de otro lanza UserAlreadyExistsException (EMAIL). */
    void updateEmail(UUID userId, String email, Instant verifiedAt);
}
