package com.revibe.backend.domain.model;

import java.util.Locale;

public enum DevicePlatform {
    ANDROID, IOS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static DevicePlatform fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
