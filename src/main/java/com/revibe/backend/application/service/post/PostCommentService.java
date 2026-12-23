package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.CommentPage;
import com.revibe.backend.application.ports.input.post.CommentView;
import com.revibe.backend.application.ports.input.post.PostCommentUseCase;
import com.revibe.backend.application.ports.input.post.PostLikeView;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.post.CommentStats;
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
    private final CommentNotifier notifier;
    private final int pageSizeDefault;
    private final int pageSizeMax;

    public PostCommentService(PostAccess access, PostRepositoryPort postRepository,
            PostCommentRepositoryPort commentRepository, UserQueryPort userQuery, PostPhotos postPhotos,
            CommentNotifier notifier,
            @Value("${revibe.post-comments.page-size-default:20}")
            int pageSizeDefault,
            @Value("${revibe.post-comments.page-size-max:50}")
            int pageSizeMax) {
        this.access = access;
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.userQuery = userQuery;
        this.postPhotos = postPhotos;
        this.notifier = notifier;
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
    }

    @Override
    @Transactional
    public CommentView add(UUID postId, UUID userId, String body, @Nullable
    UUID replyToId) {
        Post post = access.requireVisible(postId, userId);
        PostComment repliedTo = replyToId == null ? null : requireVisibleComment(postId, replyToId, userId);
        PostComment comment = commentRepository.save(repliedTo == null
                ? PostComment.create(post.getId(), userId, body)
                : repliedTo.reply(userId, body));
        notifier.commented(post, comment, repliedTo);
        PublicUser author = userQuery.findActive(userId).orElseThrow(UserNotFoundException::new);
        log.info("Comentario {} de {} en la publicación {}", comment.getId(), userId, postId);
        return toView(comment, postPhotos.toCard(author), CommentStats.NONE, userId, post.getAuthorId());
    }

    @Override
    @Transactional(readOnly = true)
    public CommentPage list(UUID postId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit) {
        Post post = access.requireVisible(postId, userId);
        int size = resolvePageSize(limit);
        // Uno de más para saber si hay otra página sin hacer un COUNT
        return toPage(commentRepository.findPage(postId, userId, after, size + 1), size, post, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public CommentPage listReplies(UUID postId, UUID commentId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit) {
        Post post = access.requireVisible(postId, userId);
        requireVisibleComment(postId, commentId, userId);
        int size = resolvePageSize(limit);
        return toPage(commentRepository.findReplies(commentId, userId, after, size + 1), size, post, userId);
    }

    @Override
    @Transactional
    public PostLikeView like(UUID postId, UUID commentId, UUID userId) {
        access.requireVisible(postId, userId);
        requireVisibleComment(postId, commentId, userId);
        commentRepository.like(commentId, userId);
        log.debug("{} da like al comentario {}", userId, commentId);
        return likes(commentId, userId);
    }

    @Override
    @Transactional
    public PostLikeView unlike(UUID postId, UUID commentId, UUID userId) {
        access.requireVisible(postId, userId);
        requireVisibleComment(postId, commentId, userId);
        commentRepository.unlike(commentId, userId);
        log.debug("{} quita el like al comentario {}", userId, commentId);
        return likes(commentId, userId);
    }

    private PostLikeView likes(UUID commentId, UUID userId) {
        CommentStats stats = commentRepository.findStats(List.of(commentId), userId)
                .getOrDefault(commentId, CommentStats.NONE);
        return new PostLikeView(stats.likeCount(), stats.likedByMe());
    }

    /** El comentario, si es de esa publicación y puede verlo. Una respuesta solo se ve si se ve el que abre su hilo. */
    private PostComment requireVisibleComment(UUID postId, UUID commentId, UUID userId) {
        PostComment comment = commentRepository.findVisible(commentId, userId)
                .filter(found -> found.getPostId().equals(postId))
                .orElseThrow(CommentNotFoundException::new);
        if (comment.isReply() && commentRepository.findVisible(comment.threadId(), userId).isEmpty()) {
            throw new CommentNotFoundException();
        }
        return comment;
    }

    private CommentPage toPage(List<PostComment> rows, int size, Post post, UUID userId) {
        boolean hasMore = rows.size() > size;
        List<PostComment> page = hasMore ? rows.subList(0, size) : rows;

        Set<UUID> authorIds = page.stream().map(PostComment::getAuthorId).collect(Collectors.toSet());
        Map<UUID, UserCardView> authors = userQuery.findActiveByIds(authorIds)
                .stream()
                .collect(Collectors.toMap(PublicUser::id, postPhotos::toCard));
        Map<UUID, CommentStats> stats = commentRepository.findStats(page.stream().map(PostComment::getId).toList(),
                userId);
        List<CommentView> comments = page.stream()
                .filter(comment -> authors.containsKey(comment.getAuthorId()))
                .map(comment -> toView(comment, authors.get(comment.getAuthorId()),
                        stats.getOrDefault(comment.getId(), CommentStats.NONE), userId, post.getAuthorId()))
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

    private static CommentView toView(PostComment comment, UserCardView author, CommentStats stats, UUID viewerId,
            UUID postAuthorId) {
        return new CommentView(comment.getId(), comment.getParentId(), author, comment.getBody(),
                comment.getCreatedAt(), stats.likeCount(), stats.likedByMe(), stats.replyCount(),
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
