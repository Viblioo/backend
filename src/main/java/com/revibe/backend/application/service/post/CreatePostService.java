package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.CreatePostCommand;
import com.revibe.backend.application.ports.input.post.CreatePostUseCase;
import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.AlbumNotRevealedException;
import com.revibe.backend.domain.model.AlbumPhase;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.Post;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreatePostService implements CreatePostUseCase {

    private final EventMemberAccess access;
    private final PostPhotos postPhotos;
    private final PostRepositoryPort postRepository;
    private final Clock clock;

    @Override
    @Transactional
    public PostView create(CreatePostCommand command) {
        Event event = access.requireAcceptedMember(command.eventId(), command.userId()).event();
        // Hasta endsAt las fotos solo se ven borrosas: publicarlas antes las enseñaría antes de tiempo
        if (!AlbumPhase.of(event, Instant.now(clock)).showsOriginals()) {
            throw new AlbumNotRevealedException();
        }

        Post post = Post.create(command.userId(), event.getId(), command.title(), command.description(),
                command.placeName(), command.lat(),
                command.lon(), command.photoIds(), command.coverPhotoId());
        List<Photo> photos = postPhotos.requireFromAlbum(event.getId(), post.getPhotoIds());

        Post saved = postRepository.save(post);
        log.info("Publicación {} creada por {} en el evento {} ({} fotos)", saved.getId(), command.userId(),
                event.getId(), saved.getPhotoIds().size());
        return postPhotos.toView(saved, photos, command.userId());
    }
}
