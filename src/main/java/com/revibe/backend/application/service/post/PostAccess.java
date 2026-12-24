package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.exception.PrivateProfileException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.Post;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Quién puede ver una publicación, y por tanto darle like, comentarla y leer sus comentarios: su autor siempre; el
 * resto, si el autor está ACTIVE, no hay un bloqueo entre los dos en ningún sentido y la cuenta es pública o la sigue.
 * Seguir una cuenta privada ya implica que aceptó la solicitud.
 */
@Component
@RequiredArgsConstructor
public class PostAccess {

    private final PostRepositoryPort postRepository;
    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final FollowRepositoryPort followRepository;

    /** La publicación si {@code viewerId} puede verla. Si no, 404 igual que si no existiera: no se revela que está. */
    public Post requireVisible(UUID postId, UUID viewerId) {
        Post post = postRepository.findById(postId).orElseThrow(PostNotFoundException::new);
        if (!canView(post.getAuthorId(), viewerId)) {
            throw new PostNotFoundException();
        }
        return post;
    }

    /** Si {@code viewerId} puede ver la publicación, con las mismas reglas que {@link #requireVisible}. */
    boolean canView(Post post, UUID viewerId) {
        return canView(post.getAuthorId(), viewerId);
    }

    /**
     * Comprueba que {@code viewerId} puede ver las publicaciones de {@code authorId}, con las mismas reglas y errores
     * que sus listas de seguidores: 404 si no existe, no está activo o hay un bloqueo, y 403 si es privada y no la
     * sigue (que la cuenta existe ya se ve en su perfil).
     */
    public void requireAuthorVisible(UUID authorId, UUID viewerId) {
        PublicUser author = userQuery.findActive(authorId).orElseThrow(UserNotFoundException::new);
        if (authorId.equals(viewerId)) {
            return;
        }
        if (socialGraph.isBlockedEitherWay(viewerId, authorId)) {
            throw new UserNotFoundException();
        }
        if (author.isPrivate() && !followRepository.exists(viewerId, authorId)) {
            throw new PrivateProfileException();
        }
    }

    private boolean canView(UUID authorId, UUID viewerId) {
        if (authorId.equals(viewerId)) {
            return true;
        }
        PublicUser author = userQuery.findActive(authorId).orElse(null);
        if (author == null || socialGraph.isBlockedEitherWay(viewerId, authorId)) {
            return false;
        }
        return !author.isPrivate() || followRepository.exists(viewerId, authorId);
    }
}
