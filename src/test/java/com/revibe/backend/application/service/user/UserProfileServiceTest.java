package com.revibe.backend.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.Relationship;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    UserQueryPort userQuery;
    @Mock
    SocialGraphPort socialGraph;
    @Mock
    FollowRepositoryPort follows;
    @Mock
    FileStoragePort storage;

    UserProfileService service;
    final UUID me = UUID.randomUUID();
    final UUID other = UUID.randomUUID();
    final PublicUser otherUser = new PublicUser(other, "ana", "Ana", null, "avatars/ana.png", "hola", true);

    @BeforeEach
    void setUp() {
        service = new UserProfileService(userQuery, socialGraph, follows, storage);
    }

    @Test
    void profileHasCountersAvatarAndRelationship() {
        var relationship = new Relationship(true, true, false, false, false, false);
        when(userQuery.findActive(other)).thenReturn(Optional.of(otherUser));
        when(socialGraph.relationship(me, other)).thenReturn(relationship);
        when(storage.getUrl("avatars/ana.png")).thenReturn("https://cdn/ana.png");
        when(follows.countFollowers(other)).thenReturn(3L);
        when(follows.countFollowing(other)).thenReturn(5L);

        var view = service.getProfile(me, other);

        assertThat(view.user()).isEqualTo(otherUser);
        assertThat(view.avatarUrl()).isEqualTo("https://cdn/ana.png");
        assertThat(view.followers()).isEqualTo(3);
        assertThat(view.following()).isEqualTo(5);
        assertThat(view.relationship()).isEqualTo(relationship);
        assertThat(view.relationship().friends()).isTrue();
    }

    @Test
    void ownProfileHasNoRelationship() {
        when(userQuery.findActive(me)).thenReturn(Optional.of(new PublicUser(me, "me", "Me", null, null, null, false)));

        assertThat(service.getProfile(me, me).relationship()).isNull();
        verify(socialGraph, never()).relationship(any(), any());
    }

    @Test
    void whoBlockedYouDoesNotExist() {
        when(userQuery.findActive(other)).thenReturn(Optional.of(otherUser));
        when(socialGraph.relationship(me, other)).thenReturn(new Relationship(false, false, false, false, false, true));

        assertThatThrownBy(() -> service.getProfile(me, other)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void whoYouBlockedIsVisibleSoYouCanUnblock() {
        when(userQuery.findActive(other)).thenReturn(Optional.of(otherUser));
        when(socialGraph.relationship(me, other)).thenReturn(new Relationship(false, false, false, false, true, false));

        assertThat(service.getProfile(me, other).relationship().blocking()).isTrue();
    }

    @Test
    void missingOrInactiveUserIs404() {
        when(userQuery.findActive(other)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile(me, other)).isInstanceOf(UserNotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "a", "  a  "})
    void searchNeedsTwoCharacters(String query) {
        assertThatThrownBy(() -> service.search(me, query, null)).isInstanceOf(InvalidUserDataException.class);
        assertThatThrownBy(() -> service.search(me, null, null)).isInstanceOf(InvalidUserDataException.class);
    }

    @Test
    void searchTrimsAndClampsTheLimit() {
        when(userQuery.search(eq(me), eq("an"), anyInt())).thenReturn(List.of(otherUser));
        when(storage.getUrl("avatars/ana.png")).thenReturn("https://cdn/ana.png");

        assertThat(service.search(me, "  an ", null)).singleElement()
                .satisfies(card -> assertThat(card.avatarUrl()).isEqualTo("https://cdn/ana.png"));
        service.search(me, "an", 500);
        service.search(me, "an", 0);

        verify(userQuery).search(me, "an", 20);
        verify(userQuery).search(me, "an", 50);
        verify(userQuery).search(me, "an", 1);
    }
}
