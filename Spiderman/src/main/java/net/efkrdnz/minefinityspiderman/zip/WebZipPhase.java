package net.efkrdnz.minefinityspiderman.zip;

public enum WebZipPhase {
    NONE(0),
    TRAVEL(1),
    LATCH(2),
    LAUNCH(3);

    private final int wireId;

    WebZipPhase(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return this.wireId;
    }

    public boolean isActive() {
        return this != NONE;
    }

    public static WebZipPhase byWireId(int wireId) {
        for (WebZipPhase phase : values()) {
            if (phase.wireId == wireId) {
                return phase;
            }
        }

        return NONE;
    }
}
