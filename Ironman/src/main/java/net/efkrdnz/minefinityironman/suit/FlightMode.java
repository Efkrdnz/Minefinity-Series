package net.efkrdnz.minefinityironman.suit;

public enum FlightMode {
    HOVER("Hover"),
    CRUISE("Cruise"),
    PRECISION("Precision");

    private final String displayName;

    FlightMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return this.displayName;
    }

    public static FlightMode byOrdinal(int ordinal) {
        FlightMode[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }
}
