package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Locale;

public enum LawScope {
    PERSONAL,
    DIMENSION,
    WORLD,
    UNKNOWN;

    public String serializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static LawScope fromSerializedName(String value) {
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
