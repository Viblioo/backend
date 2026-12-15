package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.input.post.UpdatePostCommand;
import com.revibe.backend.application.ports.input.post.UpdatePostUseCase;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.model.Post;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdatePostService implements UpdatePostUseCase {

    private final EventMemberAccess access;
    private final PostPhotos postPhotos;
    private final PostRepositoryPort postRepository;

    @Override
    @Transactional
    public PostView update(UpdatePostCommand command) {
        Post post = postRepository.findById(command.postId()).orElseThrow(PostNotFoundException::new);
        post.checkAuthor(command.userId());

        post.update(command.title(), command.placeName(), command.lat(), command.lon(), command.photoIds(),
                command.coverPhotoId());
        if (command.photoIds() != null) {
            // Elegir fotos del álbum sigue siendo cosa de participantes: si ya no lo es, no puede añadir otras
            access.requireAccepted(post.getEventId(), command.userId());
            postPhotos.requireFromAlbum(post.getEventId(), post.getPhotoIds());
        }

        return postPhotos.toView(postRepository.save(post));
    }
}
