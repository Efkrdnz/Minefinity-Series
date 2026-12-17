package net.efkrdnz.minefinityironman.suit;

import java.util.Arrays;
import java.util.List;

public enum SuitSystem {
    FLIGHT("Flight"),
    MOBILITY("Mobility"),
    DEFENSE("Defense"),
    SENSORS("Sensors"),
    UTILITY("Rescue & Utility"),
    CONTROLS("Suit Control"),
    WEAPONS("Weapons");

    private final String displayName;

    SuitSystem(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return this.displayName;
    }

    public List<SuitFunction> functions() {
        return Arrays.stream(SuitFunction.values()).filter(function -> function.system() == this).toList();
    }

    public SuitSystem next() {
        SuitSystem[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static SuitSystem byOrdinal(int ordinal) {
        SuitSystem[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }
}
