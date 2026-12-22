package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.user.GetCurrentUserService;
import com.revibe.backend.application.service.user.MyProfiles;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetCurrentUserServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @Mock
    private UserRepositoryPort users;

    @Mock
    private FileStoragePort fileStorage;

    @Mock
    private ModeratorPort moderators;

    private GetCurrentUserService service;

    @BeforeEach
    void setUp() {
        service = new GetCurrentUserService(
                new MyProfiles(users, fileStorage, moderators, Clock.fixed(NOW, ZoneOffset.UTC)));
    }

    @Test
    void returnsTheUserWithAvatarUrl() {
        var base = TestUsers.user(UserStatus.ACTIVE);
        var user = new User(base.getId(), base.getUsername(), base.getEmail(), base.getPasswordHash(),
                base.getFirstName(), null, base.getBirthDate(), UserStatus.ACTIVE, base.getCreatedAt(), "hola",
                "avatars/x/y.jpg", true, NOW.minusSeconds(3600));
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(fileStorage.getUrl("avatars/x/y.jpg")).thenReturn("https://cdn/y.jpg");

        var view = service.getCurrentUser(user.getId());

        assertThat(view.user()).isSameAs(user);
        assertThat(view.avatarUrl()).isEqualTo("https://cdn/y.jpg");
        // Cambió el username hace una hora: hasta dentro de 14 días no puede otra vez
        assertThat(view.nextUsernameChangeAt()).isEqualTo(NOW.minusSeconds(3600).plusSeconds(14 * 24 * 3600));
    }

    @Test
    void saysWhetherTheUserIsAModerator() {
        var moderator = TestUsers.user(UserStatus.ACTIVE);
        var other = TestUsers.user(UserStatus.ACTIVE);
        when(users.findById(moderator.getId())).thenReturn(Optional.of(moderator));
        when(users.findById(other.getId())).thenReturn(Optional.of(other));
        when(moderators.isModerator(moderator.getId())).thenReturn(true);
        when(moderators.isModerator(other.getId())).thenReturn(false);

        assertThat(service.getCurrentUser(moderator.getId()).isModerator()).isTrue();
        assertThat(service.getCurrentUser(other.getId()).isModerator()).isFalse();
    }

    @Test
    void deletedUserIsNotFound() {
        var user = TestUsers.user(UserStatus.DELETED);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.getCurrentUser(user.getId())).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void missingUserIsNotFound() {
        var id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCurrentUser(id)).isInstanceOf(UserNotFoundException.class);
    }
}
