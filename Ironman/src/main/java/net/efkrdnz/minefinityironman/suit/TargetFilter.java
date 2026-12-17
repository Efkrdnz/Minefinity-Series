package net.efkrdnz.minefinityironman.suit;

public enum TargetFilter {
    HOSTILES("Hostiles"),
    FLYING("Flying"),
    GROUND("Ground"),
    BOSSES("Bosses"),
    PLAYERS("Players"),
    ALL_VALID("All Valid");

    private final String displayName;

    TargetFilter(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return this.displayName;
    }

    public TargetFilter next() {
        TargetFilter[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static TargetFilter byOrdinal(int ordinal) {
        TargetFilter[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }
}
