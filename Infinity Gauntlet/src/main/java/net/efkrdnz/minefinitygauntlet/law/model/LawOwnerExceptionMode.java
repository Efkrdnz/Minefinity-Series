package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Locale;

public enum LawOwnerExceptionMode {
    NONE,
    WHILE_HOLDING_FULL_GAUNTLET,
    WHILE_CARRYING_FULL_GAUNTLET;

    public String serializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static LawOwnerExceptionMode fromSerializedName(String value) {
        return value != null && !value.isBlank() ? valueOf(value.trim().toUpperCase(Locale.ROOT)) : NONE;
    }
}
