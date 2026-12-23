package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MentionsTest {

    @Test
    void findsThemOnceAndInLowerCase() {
        assertThat(Mentions.in("@Ana mira esto, ¿no @luis.g_1? (@eva) @ana."))
                .containsExactly("ana", "luis.g_1", "eva");
    }

    @Test
    void emailsAndShortOrLongNamesAreNotMentions() {
        assertThat(Mentions.in("ana@example.com @an @... @@eva hola@ana @" + "x".repeat(31))).isEmpty();
        assertThat(Mentions.in("")).isEmpty();
    }

    @Test
    void hasALimit() {
        String text = IntStream.range(100, 150).mapToObj(i -> "@user" + i).collect(Collectors.joining(" "));
        assertThat(Mentions.in(text)).hasSize(Mentions.MAX);
    }
}
