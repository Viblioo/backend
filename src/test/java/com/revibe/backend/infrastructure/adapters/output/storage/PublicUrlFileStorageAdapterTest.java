package com.revibe.backend.infrastructure.adapters.output.storage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PublicUrlFileStorageAdapterTest {

    private final PublicUrlFileStorageAdapter storage = new PublicUrlFileStorageAdapter("https://cdn.revibe.test/");

    @Test
    void buildsTheUrlFromTheBaseAndTheKey() {
        assertThat(storage.getUrl("covers/plan.jpg")).isEqualTo("https://cdn.revibe.test/covers/plan.jpg");
    }

    @Test
    void encodesEachSegmentButKeepsTheSlashes() {
        assertThat(storage.getUrl("covers/mi plan?.jpg")).isEqualTo("https://cdn.revibe.test/covers/mi%20plan%3F.jpg");
    }

    @Test
    void noKeyMeansNoUrl() {
        assertThat(storage.getUrl(null)).isNull();
        assertThat(storage.getUrl("  ")).isNull();
    }
}
