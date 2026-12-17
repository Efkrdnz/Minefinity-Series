package net.efkrdnz.minefinityspiderman.wall;

public enum WallMoveState {
    NONE(0),
    RUN_UP(1),
    RUN_ALONG(2),
    CLING(3),
    CEILING(4);

    private final int wireId;

    WallMoveState(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return this.wireId;
    }

    public boolean ownsMovement() {
        return this != NONE;
    }

    public boolean sticksLikeLadder() {
        return this == CLING || this == CEILING;
    }

    public boolean isWallRun() {
        return this == RUN_UP || this == RUN_ALONG;
    }

    public boolean isActive() {
        return this != NONE;
    }

    public static WallMoveState byWireId(int wireId) {
        for (WallMoveState state : values()) {
            if (state.wireId == wireId) {
                return state;
            }
        }

        return NONE;
    }
}
