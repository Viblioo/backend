package com.revibe.backend.application.service.user;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.user.UpdateProfileCommand;
import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserAlreadyExistsException;
import com.revibe.backend.domain.exception.UsernameChangeTooSoonException;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UpdateProfileServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    private static final UUID ID = UUID.randomUUID();

    @Mock
    private UserRepositoryPort users;

    @Mock
    private FileStoragePort fileStorage;

    @Mock
    private ModeratorPort moderators;

    private UpdateProfileService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new UpdateProfileService(new MyProfiles(users, fileStorage, moderators, clock), users, clock);
    }

    private static User user(Instant usernameChangedAt) {
        return new User(ID, "maria", "m@example.com", "h", "María", "López", LocalDate.of(2000, 1, 1),
                UserStatus.ACTIVE, NOW.minusSeconds(999_999), "bio vieja", null, false, usernameChangedAt);
    }

    private void given(User user) {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
    }

    @Test
    void onlyChangesWhatComes() {
        given(user(null));
        when(users.findById(ID)).thenReturn(Optional.of(user(null)));

        service.update(new UpdateProfileCommand(ID, null, "", " bio nueva ", null));

        verify(users).updateProfile(ID, "María", null, "bio nueva");
        verify(users, never()).updateUsername(any(), anyString(), any());
    }

    @Test
    void changesUsername() {
        given(user(null));
        when(users.findById(ID)).thenReturn(Optional.of(user(NOW)));

        service.update(new UpdateProfileCommand(ID, null, null, null, "Maria_2"));

        verify(users).updateUsername(ID, "maria_2", NOW);
    }

    @Test
    void sameUsernameInOtherCaseIsNotAChange() {
        given(user(NOW.minusSeconds(60)));
        when(users.findById(ID)).thenReturn(Optional.of(user(NOW)));

        service.update(new UpdateProfileCommand(ID, null, null, null, "MARIA"));

        verify(users, never()).updateUsername(any(), anyString(), any());
    }

    @Test
    void usernameCannotChangeTwiceInFourteenDays() {
        given(user(NOW.minusSeconds(86_400)));

        assertThatThrownBy(() -> service.update(new UpdateProfileCommand(ID, null, null, null, "otro")))
                .isInstanceOf(UsernameChangeTooSoonException.class);
        verify(users, never()).updateProfile(any(), anyString(), any(), any());
    }

    @Test
    void takenUsernameIsConflict() {
        given(user(null));
        when(users.existsByUsername("pepe")).thenReturn(true);

        assertThatThrownBy(() -> service.update(new UpdateProfileCommand(ID, null, null, null, "pepe")))
                .isInstanceOf(UserAlreadyExistsException.class);
    }

    @Test
    void invalidFieldChangesNothing() {
        given(user(null));

        assertThatThrownBy(() -> service.update(new UpdateProfileCommand(ID, "Ana", null, "x".repeat(161), "nuevo")))
                .isInstanceOf(InvalidUserDataException.class);
        verify(users, never()).updateUsername(any(), anyString(), any());
        verify(users, never()).updateProfile(any(), anyString(), any(), any());
    }
}
