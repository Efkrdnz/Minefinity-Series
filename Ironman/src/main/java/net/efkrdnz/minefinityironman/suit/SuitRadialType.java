package net.efkrdnz.minefinityironman.suit;

public enum SuitRadialType {
    SYSTEM,
    FUNCTION,
    QUICK;

    public static SuitRadialType byOrdinal(int ordinal) {
        SuitRadialType[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }
}
