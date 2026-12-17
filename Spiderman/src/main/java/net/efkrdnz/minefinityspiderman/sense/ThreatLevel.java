package net.efkrdnz.minefinityspiderman.sense;

public enum ThreatLevel {
    AMBIENT(0, 16760904),
    HUNTING(1, 16744480),
    IMMINENT(2, 16722474);

    private final int rank;
    private final int color;

    ThreatLevel(int rank, int color) {
        this.rank = rank;
        this.color = color;
    }

    public int rank() {
        return this.rank;
    }

    public int color() {
        return this.color;
    }

    public ThreatLevel or(ThreatLevel other) {
        return other != null && other.rank > this.rank ? other : this;
    }

    public static ThreatLevel byRank(int rank) {
        for (ThreatLevel level : values()) {
            if (level.rank == rank) {
                return level;
            }
        }

        return AMBIENT;
    }
}
