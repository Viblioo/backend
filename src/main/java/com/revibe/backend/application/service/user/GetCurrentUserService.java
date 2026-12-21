package com.revibe.backend.application.service.user;

import com.revibe.backend.application.ports.input.user.GetCurrentUserUseCase;
import com.revibe.backend.application.ports.input.user.MyProfileView;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetCurrentUserService implements GetCurrentUserUseCase {

    private final MyProfiles myProfiles;

    @Override
    @Transactional(readOnly = true)
    public MyProfileView getCurrentUser(UUID userId) {
        return myProfiles.view(userId);
    }
}
