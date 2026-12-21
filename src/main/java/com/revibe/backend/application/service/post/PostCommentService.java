package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.CommentPage;
import com.revibe.backend.application.ports.input.post.CommentView;
import com.revibe.backend.application.ports.input.post.PostCommentUseCase;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.CommentNotFoundException;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.Post;
import com.revibe.backend.domain.model.PostComment;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class PostCommentService implements PostCommentUseCase {

    private final PostAccess access;
    private final PostRepositoryPort postRepository;
    private final PostCommentRepositoryPort commentRepository;
    private final UserQueryPort userQuery;
    private final PostPhotos postPhotos;
    private final int pageSizeDefault;
    private final int pageSizeMax;

    public PostCommentService(PostAccess access, PostRepositoryPort postRepository,
            PostCommentRepositoryPort commentRepository, UserQueryPort userQuery, PostPhotos postPhotos,
            @Value("${revibe.post-comments.page-size-default:20}")
            int pageSizeDefault,
            @Value("${revibe.post-comments.page-size-max:50}")
            int pageSizeMax) {
        this.access = access;
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.userQuery = userQuery;
        this.postPhotos = postPhotos;
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
    }

    @Override
    @Transactional
    public CommentView add(UUID postId, UUID userId, String body) {
        Post post = access.requireVisible(postId, userId);
        PostComment comment = commentRepository.save(PostComment.create(post.getId(), userId, body));
        PublicUser author = userQuery.findActive(userId).orElseThrow(UserNotFoundException::new);
        log.info("Comentario {} de {} en la publicación {}", comment.getId(), userId, postId);
        return toView(comment, postPhotos.toCard(author), userId, post.getAuthorId());
    }

    @Override
    @Transactional(readOnly = true)
    public CommentPage list(UUID postId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit) {
        Post post = access.requireVisible(postId, userId);
        int size = resolvePageSize(limit);
        // Uno de más para saber si hay otra página sin hacer un COUNT
        List<PostComment> rows = commentRepository.findPage(postId, userId, after, size + 1);
        boolean hasMore = rows.size() > size;
        List<PostComment> page = hasMore ? rows.subList(0, size) : rows;

        Set<UUID> authorIds = page.stream().map(PostComment::getAuthorId).collect(Collectors.toSet());
        Map<UUID, UserCardView> authors = userQuery.findActiveByIds(authorIds)
                .stream()
                .collect(Collectors.toMap(PublicUser::id, postPhotos::toCard));
        List<CommentView> comments = page.stream()
                .filter(comment -> authors.containsKey(comment.getAuthorId()))
                .map(comment -> toView(comment, authors.get(comment.getAuthorId()), userId, post.getAuthorId()))
                .toList();

        // Igual que en la feed: el cursor sale de la última fila leída, no de la última que se enseña
        PostCursor next = null;
        if (hasMore) {
            PostComment last = page.getLast();
            next = new PostCursor(last.getCreatedAt(), last.getId());
        }
        return new CommentPage(comments, next);
    }

    @Override
    @Transactional
    public void delete(UUID postId, UUID commentId, UUID userId) {
        PostComment comment = commentRepository.findById(commentId)
                .filter(found -> found.getPostId().equals(postId))
                .orElseThrow(CommentNotFoundException::new);
        // Sin exigir que pueda ver la publicación: quien escribió un comentario puede quitarlo aunque luego el autor le
        // haya bloqueado. No revela nada que no supiera ya.
        Post post = postRepository.findById(postId).orElseThrow(PostNotFoundException::new);
        comment.checkCanDelete(userId, post.getAuthorId());
        commentRepository.delete(comment.getId());
        log.info("Comentario {} de la publicación {} borrado por {}", comment.getId(), postId, userId);
    }

    private static CommentView toView(PostComment comment, UserCardView author, UUID viewerId, UUID postAuthorId) {
        return new CommentView(comment.getId(), author, comment.getBody(), comment.getCreatedAt(),
                comment.canBeDeletedBy(viewerId, postAuthorId));
    }

    private int resolvePageSize(@Nullable
    Integer requested) {
        if (requested == null || requested < 1) {
            return pageSizeDefault;
        }
        return Math.min(requested, pageSizeMax);
    }
}
