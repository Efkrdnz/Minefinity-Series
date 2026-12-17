package net.efkrdnz.minefinityironman.suit.weapon;

public final class HandCannonChargeTracker {
    public static final int CHARGE_TICKS = 20;
    private int chargeTicks;
    private boolean charging;
    private boolean firedThisHold;

    public HandCannonChargeTracker.Step tick(boolean equipped, boolean held, boolean pressed, boolean ready) {
        if (equipped && held) {
            if (pressed && ready && !this.firedThisHold) {
                this.charging = true;
                this.chargeTicks = 0;
            }

            if (!this.charging || this.firedThisHold) {
                return HandCannonChargeTracker.Step.IDLE;
            }

            if (!ready) {
                this.reset();
                return HandCannonChargeTracker.Step.CANCELLED;
            }

            this.chargeTicks = Math.min(20, this.chargeTicks + 1);
            if (this.chargeTicks < 20) {
                return HandCannonChargeTracker.Step.CHARGING;
            }

            this.charging = false;
            this.firedThisHold = true;
            return HandCannonChargeTracker.Step.FIRE;
        } else {
            boolean wasCharging = this.charging && !this.firedThisHold;
            this.reset();
            return wasCharging ? HandCannonChargeTracker.Step.CANCELLED : HandCannonChargeTracker.Step.IDLE;
        }
    }

    public int chargeTicks() {
        return this.chargeTicks;
    }

    public boolean charging() {
        return this.charging;
    }

    public void reset() {
        this.chargeTicks = 0;
        this.charging = false;
        this.firedThisHold = false;
    }

    public enum Step {
        IDLE,
        CHARGING,
        FIRE,
        CANCELLED;
    }
}
