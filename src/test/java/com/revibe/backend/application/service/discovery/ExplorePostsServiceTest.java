package com.revibe.backend.application.service.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.discovery.PostDiscoveryQueryPort;
import com.revibe.backend.application.service.post.PostPhotos;
import com.revibe.backend.domain.model.Post;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExplorePostsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    private final UUID me = UUID.randomUUID();

    @Mock
    private PostDiscoveryQueryPort discovery;
    @Mock
    private PostPhotos postPhotos;
    @Mock
    private Post first;
    @Mock
    private Post second;

    private ExplorePostsService service;

    @BeforeEach
    void setUp() {
        service = new ExplorePostsService(discovery, postPhotos, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void saysWhereTheNextPageStarts() {
        when(discovery.findExplore(any(), any(), any(), anyInt(), anyInt())).thenReturn(List.of(first, second));

        assertThat(service.explore(me, 10, 1).nextOffset()).isEqualTo(11);
        verify(postPhotos).toViews(List.of(first), me); // la de más no se enseña
        assertThat(service.explore(me, 10, 2).nextOffset()).isNull();
        assertThat(service.explore(me, 1000, 1).nextOffset()).isNull(); // el tope
    }

    @Test
    void usesDefaultsAndLimits() {
        service.explore(me, null, null);
        verify(discovery).findExplore(me, NOW.minus(Duration.ofDays(30)), NOW, 0, 21);

        service.explore(me, -5, 500);
        verify(discovery).findExplore(me, NOW.minus(Duration.ofDays(30)), NOW, 0, 51);
    }
}
