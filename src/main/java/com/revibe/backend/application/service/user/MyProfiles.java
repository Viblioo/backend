package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.MyProfileView;
import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.ProfileRules;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Carga el usuario de la sesión y monta su MyProfileView. Lo comparten los servicios del perfil propio. */
@Component
@RequiredArgsConstructor
public class MyProfiles {

    private final UserRepositoryPort userRepository;
    private final FileStoragePort fileStorage;
    private final ModeratorPort moderators;
    private final Clock clock;

    /** El usuario si existe y no está borrado; si no, UserNotFoundException. */
    public User require(UUID userId) {
        return alive(userRepository.findById(userId));
    }

    /** Igual que {@link #require} pero bloqueando su fila hasta el commit. */
    public User requireForUpdate(UUID userId) {
        return alive(userRepository.findByIdForUpdate(userId));
    }

    public MyProfileView view(UUID userId) {
        return view(require(userId));
    }

    public MyProfileView view(User user) {
        Instant next = ProfileRules.nextUsernameChange(user.getUsernameChangedAt(), Instant.now(clock));
        return new MyProfileView(user, fileStorage.getUrl(user.getAvatarKey()), next,
                moderators.isModerator(user.getId()));
    }

    private static User alive(Optional<User> user) {
        return user.filter(u -> u.getStatus() != UserStatus.DELETED).orElseThrow(UserNotFoundException::new);
    }
}
