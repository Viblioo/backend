package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.DeletePostCommand;
import com.revibe.backend.application.ports.input.post.DeletePostUseCase;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.model.Post;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeletePostService implements DeletePostUseCase {

    private final PostRepositoryPort postRepository;

    @Override
    @Transactional
    public void delete(DeletePostCommand command) {
        Post post = postRepository.findById(command.postId()).orElseThrow(PostNotFoundException::new);
        post.checkAuthor(command.userId());
        // Las fotos son del álbum, no de la publicación: se quedan donde están
        postRepository.delete(post.getId());
        log.info("Publicación {} borrada por {}", post.getId(), command.userId());
    }
}
