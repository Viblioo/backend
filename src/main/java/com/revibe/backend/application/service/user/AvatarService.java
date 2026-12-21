package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.AvatarUploadTicket;
import com.revibe.backend.application.ports.input.user.AvatarUseCase;
import com.revibe.backend.application.ports.input.user.MyProfileView;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.media.MediaUploads;
import com.revibe.backend.domain.model.MediaKind;
import com.revibe.backend.domain.model.User;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarService implements AvatarUseCase {

    private final MyProfiles myProfiles;
    private final MediaUploads mediaUploads;
    private final UserRepositoryPort userRepository;

    @Override
    @Transactional(readOnly = true)
    public AvatarUploadTicket requestUpload(UUID userId, String contentType, long sizeBytes) {
        myProfiles.require(userId);
        var ticket = mediaUploads.request(MediaKind.AVATAR, userId, contentType, sizeBytes);
        return new AvatarUploadTicket(ticket.key(), ticket.upload());
    }

    @Override
    @Transactional
    public MyProfileView setAvatar(UUID userId, String key) {
        User user = myProfiles.requireForUpdate(userId);
        if (key.equals(user.getAvatarKey())) {
            return myProfiles.view(user); // ya es su avatar: repetir la confirmación no cambia nada
        }
        mediaUploads.verify(MediaKind.AVATAR, userId, key);
        userRepository.updateAvatarKey(userId, key);
        removeOld(user);
        log.info("{} cambia su avatar", userId);
        return myProfiles.view(userId);
    }

    @Override
    @Transactional
    public MyProfileView removeAvatar(UUID userId) {
        User user = myProfiles.requireForUpdate(userId);
        if (user.getAvatarKey() != null) {
            userRepository.updateAvatarKey(userId, null);
            removeOld(user);
            log.info("{} quita su avatar", userId);
        }
        return myProfiles.view(userId);
    }

    /** El fichero viejo se borra tras el commit: si fallara el commit, la BD seguiría apuntando a él. */
    private void removeOld(User user) {
        String old = user.getAvatarKey();
        if (old != null && MediaKind.AVATAR.belongsTo(old, user.getId())) {
            mediaUploads.removeAfterCommit(old);
        }
    }
}
