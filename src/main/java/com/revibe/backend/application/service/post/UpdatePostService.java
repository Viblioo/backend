package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.input.post.UpdatePostCommand;
import com.revibe.backend.application.ports.input.post.UpdatePostUseCase;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.model.Post;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdatePostService implements UpdatePostUseCase {

    private final EventMemberAccess access;
    private final PostPhotos postPhotos;
    private final PostRepositoryPort postRepository;

    @Override
    @Transactional
    public PostView update(UpdatePostCommand command) {
        // Bloqueada hasta el commit: otra edición a la vez espera y no pisa lo que se guarde aquí
        Post post = postRepository.findByIdForUpdate(command.postId()).orElseThrow(PostNotFoundException::new);
        post.checkAuthor(command.userId());

        // Fuera las fotos borradas del álbum antes de editar: la portada que se guarda es la que se enseña y no se
        // puede elegir de portada una foto borrada, aunque no vengan photoIds
        post.retainPhotos(postPhotos.visibleIds(post.getPhotoIds()));

        post.update(command.title(), command.description(), command.placeName(), command.lat(), command.lon(),
                command.photoIds(),
                command.coverPhotoId());
        if (command.photoIds() != null) {
            // Elegir fotos del álbum sigue siendo cosa de participantes: si ya no lo es, no puede añadir otras
            access.requireAccepted(post.getEventId(), command.userId());
            postPhotos.requireFromAlbum(post.getEventId(), post.getPhotoIds());
        }

        Post saved = postRepository.save(post);
        log.info("Publicación {} actualizada por {}", saved.getId(), command.userId());
        return postPhotos.toView(saved, command.userId());
    }
}
