package net.efkrdnz.minefinityironman.suit.navigation;

final class AutopilotManualOverrideLatch {
    static final int HELD_INPUT_GRACE_SNAPSHOTS = 5;
    private boolean armed;
    private int nonNeutralSnapshots;

    AutopilotManualOverrideLatch.Decision accept(byte forward, byte strafe, byte vertical, boolean boost) {
        boolean neutral = forward == 0 && strafe == 0 && vertical == 0 && !boost;
        if (neutral) {
            this.armed = true;
            this.nonNeutralSnapshots = 0;
            return AutopilotManualOverrideLatch.Decision.CONTINUE;
        }

        if (this.armed) {
            return AutopilotManualOverrideLatch.Decision.CANCEL;
        }

        this.nonNeutralSnapshots++;
        return this.nonNeutralSnapshots >= 5 ? AutopilotManualOverrideLatch.Decision.CANCEL : AutopilotManualOverrideLatch.Decision.CONTINUE;
    }

    boolean armed() {
        return this.armed;
    }

    int nonNeutralSnapshots() {
        return this.nonNeutralSnapshots;
    }

    enum Decision {
        CONTINUE,
        CANCEL;
    }
}
