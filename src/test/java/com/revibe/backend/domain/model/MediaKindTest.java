package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidPhotoException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MediaKindTest {

    private static final UUID OWNER = UUID.fromString("0196f7a0-0000-7000-8000-000000000001");
    private static final UUID FILE = UUID.fromString("0196f7a0-0000-7000-8000-0000000000ff");

    @Test
    void keyLivesInTheOwnersFolder() {
        String key = MediaKind.AVATAR.newKey(OWNER, FILE, "image/JPEG; charset=x");
        assertThat(key).isEqualTo("avatars/" + OWNER + "/" + FILE + ".jpg");
        assertThat(MediaKind.AVATAR.belongsTo(key, OWNER)).isTrue();
        assertThat(MediaKind.AVATAR.belongsTo(key, UUID.randomUUID())).isFalse();
    }

    @Test
    void rejectsKeysThatEscapeTheFolder() {
        String folder = "avatars/" + OWNER + "/";
        assertThat(MediaKind.AVATAR.belongsTo(folder, OWNER)).isFalse();
        assertThat(MediaKind.AVATAR.belongsTo(folder + "../x.jpg", OWNER)).isFalse();
        assertThat(MediaKind.AVATAR.belongsTo(folder + "a/b.jpg", OWNER)).isFalse();
        assertThat(MediaKind.AVATAR.belongsTo("events/" + OWNER + "/a.jpg", OWNER)).isFalse();
        assertThat(MediaKind.AVATAR.belongsTo(null, OWNER)).isFalse();
    }

    @Test
    void validatesTypeAndSize() {
        assertThat(MediaKind.AVATAR.validate("image/webp", 10)).isEqualTo("image/webp");
        assertThatThrownBy(() -> MediaKind.AVATAR.validate("image/gif", 10)).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> MediaKind.AVATAR.validate("image/png", 0)).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> MediaKind.AVATAR.validate("image/png", MediaKind.AVATAR.maxBytes() + 1))
                .isInstanceOf(InvalidPhotoException.class);
    }
}
