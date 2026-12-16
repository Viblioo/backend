package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidPostDataException;
import com.revibe.backend.domain.exception.NotPostAuthorException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PostTest {

    private static final BigDecimal LAT = new BigDecimal("40.416775");
    private static final BigDecimal LON = new BigDecimal("-3.703790");

    private final UUID author = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    void createStripsTextAndKeepsPhotoOrder() {
        Post post = Post.create(author, eventId, "  Cena  ", " Madrid ", LAT, LON, List.of(b, a), a);

        assertThat(post.getTitle()).isEqualTo("Cena");
        assertThat(post.getPlaceName()).isEqualTo("Madrid");
        assertThat(post.getPhotoIds()).containsExactly(b, a);
        assertThat(post.getCoverPhotoId()).isEqualTo(a);
    }

    @Test
    void coverMustBeOneOfThePhotos() {
        assertThatThrownBy(() -> Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a), b))
                .isInstanceOf(InvalidPostDataException.class)
                .extracting("field")
                .isEqualTo("coverPhotoId");
    }

    @Test
    void rejectsEmptyRepeatedOrTooManyPhotos() {
        assertPhotosRejected(List.of());
        assertPhotosRejected(List.of(a, a));
        assertPhotosRejected(new ArrayList<>(Collections.nCopies(1, (UUID) null)));
        assertPhotosRejected(IntStream.range(0, Post.MAX_PHOTOS + 1).mapToObj(i -> UUID.randomUUID()).toList());
    }

    @Test
    void rejectsBlankTitleAndHalfALocation() {
        assertThatThrownBy(() -> Post.create(author, eventId, "   ", "Madrid", LAT, LON, List.of(a), a))
                .extracting("field")
                .isEqualTo("title");
        assertThatThrownBy(() -> Post.create(author, eventId, "Cena", "Madrid", LAT, null, List.of(a), a))
                .extracting("field")
                .isEqualTo("lat");
    }

    @Test
    void updateChangesOnlyWhatComes() {
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a, b), a);

        post.update("Cena de Navidad", null, null, null, null, b);

        assertThat(post.getTitle()).isEqualTo("Cena de Navidad");
        assertThat(post.getPlaceName()).isEqualTo("Madrid");
        assertThat(post.getPhotoIds()).containsExactly(a, b);
        assertThat(post.getCoverPhotoId()).isEqualTo(b);
    }

    @Test
    void newPhotosWithoutTheOldCoverNeedANewCover() {
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a, b), a);

        assertThatThrownBy(() -> post.update(null, null, null, null, List.of(b), null))
                .extracting("field")
                .isEqualTo("coverPhotoId");

        post.update(null, null, null, null, List.of(b), b);
        assertThat(post.getPhotoIds()).containsExactly(b);
    }

    @Test
    void deletedCoverIsReplacedByTheFirstRemainingPhoto() {
        UUID c = UUID.randomUUID();
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a, b, c), a);

        post.retainPhotos(Set.of(b, c));
        post.update(null, null, null, null, List.of(b, c), null);

        assertThat(post.getPhotoIds()).containsExactly(b, c);
        assertThat(post.getCoverPhotoId()).isEqualTo(b);
    }

    @Test
    void deletedPhotoCannotBeChosenAsCover() {
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a, b), a);

        post.retainPhotos(Set.of(a));

        assertThatThrownBy(() -> post.update(null, null, null, null, null, b))
                .extracting("field")
                .isEqualTo("coverPhotoId");
    }

    @Test
    void withAllPhotosDeletedNewPhotosAreRequired() {
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a), a);

        post.retainPhotos(Set.of());

        assertThatThrownBy(() -> post.update("Otra", null, null, null, null, null))
                .extracting("field")
                .isEqualTo("photoIds");
    }

    @Test
    void onlyTheAuthorCanChangeIt() {
        Post post = Post.create(author, eventId, "Cena", "Madrid", LAT, LON, List.of(a), a);

        post.checkAuthor(author);
        assertThatThrownBy(() -> post.checkAuthor(UUID.randomUUID())).isInstanceOf(NotPostAuthorException.class);
    }

    private void assertPhotosRejected(List<UUID> photoIds) {
        UUID cover = photoIds.isEmpty() ? a : photoIds.getFirst();
        assertThatThrownBy(() -> Post.create(author, eventId, "Cena", "Madrid", LAT, LON, photoIds, cover))
                .isInstanceOf(InvalidPostDataException.class)
                .extracting("field")
                .isEqualTo("photoIds");
    }
}
