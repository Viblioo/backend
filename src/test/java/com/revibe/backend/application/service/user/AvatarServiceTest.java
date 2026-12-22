package com.revibe.backend.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.moderation.ModeratorPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.application.service.media.MediaUploads;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AvatarServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    private static final UUID ID = UUID.randomUUID();
    private static final String OLD = "avatars/" + ID + "/old.jpg";
    private static final String NEW = "avatars/" + ID + "/new.jpg";

    @Mock
    private UserRepositoryPort users;

    @Mock
    private FileStoragePort fileStorage;

    @Mock
    private ModeratorPort moderators;

    @Mock
    private StoredFileRemover remover;

    private AvatarService service;

    @BeforeEach
    void setUp() {
        var profiles = new MyProfiles(users, fileStorage, moderators, Clock.fixed(NOW, ZoneOffset.UTC));
        service = new AvatarService(profiles, new MediaUploads(fileStorage, remover), users);
    }

    private static User user(String avatarKey) {
        return new User(ID, "maria", "m@example.com", "h", "María", null, LocalDate.of(2000, 1, 1),
                UserStatus.ACTIVE, NOW, null, avatarKey, false, null);
    }

    @Test
    void uploadKeyIsGeneratedInTheUsersFolder() {
        when(users.findById(ID)).thenReturn(Optional.of(user(null)));
        when(fileStorage.createUploadUrl(anyString(), eq("image/jpeg"), eq(1000L)))
                .thenReturn(new PresignedUpload("https://s3/put", "PUT", Map.of(), NOW.plusSeconds(600)));

        var ticket = service.requestUpload(ID, "image/jpeg", 1000);

        assertThat(ticket.key()).startsWith("avatars/" + ID + "/").endsWith(".jpg");
        assertThat(ticket.upload().url()).isEqualTo("https://s3/put");
    }

    @Test
    void setsNewAvatarAndRemovesOldAfterCommit() {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user(OLD)));
        when(users.findById(ID)).thenReturn(Optional.of(user(NEW)));
        when(fileStorage.stat(NEW)).thenReturn(Optional.of(new StoredObject(1000, "image/jpeg")));

        service.setAvatar(ID, NEW);

        verify(users).updateAvatarKey(ID, NEW);
        verify(remover).removeAfterCommit(OLD);
    }

    @Test
    void someoneElsesKeyIsRejected() {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user(null)));

        assertThatThrownBy(() -> service.setAvatar(ID, "avatars/" + UUID.randomUUID() + "/x.jpg"))
                .isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> service.setAvatar(ID, "events/e/photo.jpg"))
                .isInstanceOf(InvalidPhotoException.class);
        verify(users, never()).updateAvatarKey(any(), any());
    }

    @Test
    void notUploadedYetIsConflict() {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user(null)));
        when(fileStorage.stat(NEW)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setAvatar(ID, NEW)).isInstanceOf(PhotoUploadNotCompletedException.class);
    }

    @Test
    void wrongFileIsRejectedAndDeleted() {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user(null)));
        when(fileStorage.stat(NEW)).thenReturn(Optional.of(new StoredObject(50L * 1024 * 1024, "image/jpeg")));

        assertThatThrownBy(() -> service.setAvatar(ID, NEW)).isInstanceOf(PhotoRejectedException.class);
        verify(remover).removeNow(NEW);
        verify(users, never()).updateAvatarKey(any(), any());
    }

    @Test
    void removeClearsAndDeletesFile() {
        when(users.findByIdForUpdate(ID)).thenReturn(Optional.of(user(OLD)));
        when(users.findById(ID)).thenReturn(Optional.of(user(null)));

        var view = service.removeAvatar(ID);

        verify(users).updateAvatarKey(ID, null);
        verify(remover).removeAfterCommit(OLD);
        assertThat(view.avatarUrl()).isNull();
    }
}
