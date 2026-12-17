package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Locale;

public enum LawEntityMatcherType {
    PLAYER_UUID,
    PLAYER_NAME,
    ENTITY_UUID,
    ENTITY_TYPE,
    ENTITY_TAG,
    CUSTOM_NAME,
    TEAM,
    OWNER,
    UNKNOWN;

    public String serializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static LawEntityMatcherType fromSerializedName(String value) {
        if (value != null && !value.isBlank()) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return UNKNOWN;
            }
        } else {
            return UNKNOWN;
        }
    }
}
