package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.TwoFactorEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.TwoFactorJpaRepository;
import com.revibe.backend.infrastructure.adapters.output.security.TwoFactorSecretCipher;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** El secreto se cifra al guardar y se descifra al leer: en la BD nunca está en claro. */
@Component
@RequiredArgsConstructor
public class TwoFactorPersistenceAdapter implements TwoFactorRepositoryPort {

    private final TwoFactorJpaRepository jpaRepository;
    private final TwoFactorSecretCipher cipher;

    @Override
    public Optional<TwoFactor> findByUserId(UUID userId) {
        return jpaRepository.findById(userId)
                .map(e -> new TwoFactor(e.getUserId(), cipher.decrypt(e.getSecretEnc()), e.getEnabledAt()));
    }

    @Override
    public void save(TwoFactor twoFactor) {
        var entity = new TwoFactorEntity();
        entity.setUserId(twoFactor.userId());
        entity.setSecretEnc(cipher.encrypt(twoFactor.secret()));
        entity.setEnabledAt(twoFactor.enabledAt());
        jpaRepository.save(entity); // id asignado: merge, que inserta o actualiza
    }

    @Override
    public void delete(UUID userId) {
        if (jpaRepository.existsById(userId)) {
            jpaRepository.deleteById(userId);
        }
    }
}
