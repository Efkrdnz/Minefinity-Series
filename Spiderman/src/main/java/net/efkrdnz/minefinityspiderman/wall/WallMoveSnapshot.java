package net.efkrdnz.minefinityspiderman.wall;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class WallMoveSnapshot {
    private WallMoveState state = WallMoveState.NONE;
    private Direction wallDirection;
    private int ticksInState;
    private int graceTicks;
    private int regrabCooldown;
    private int vaultCooldown;
    private int sprintMemory;
    private boolean sprintHeld;
    private boolean gripHeld;
    private int launchTicks;
    private Vec3 launchVelocity = Vec3.ZERO;
    private boolean pendingVault;

    public WallMoveState state() {
        return this.state;
    }

    public Direction wallDirection() {
        return this.wallDirection;
    }

    public int ticksInState() {
        return this.ticksInState;
    }

    public void setState(WallMoveState state, Direction wallDirection) {
        if (this.state != state) {
            this.state = state;
            this.ticksInState = 0;
        }

        this.wallDirection = wallDirection;
        this.graceTicks = 0;
    }

    public void tickInState() {
        this.ticksInState++;
    }

    public boolean consumeGrace(int maxGrace) {
        return ++this.graceTicks <= maxGrace;
    }

    public void resetGrace() {
        this.graceTicks = 0;
    }

    public int regrabCooldown() {
        return this.regrabCooldown;
    }

    public void setRegrabCooldown(int ticks) {
        this.regrabCooldown = Math.max(this.regrabCooldown, ticks);
    }

    public int vaultCooldown() {
        return this.vaultCooldown;
    }

    public void setVaultCooldown(int ticks) {
        this.vaultCooldown = ticks;
    }

    public void tickCooldowns() {
        if (this.regrabCooldown > 0) {
            this.regrabCooldown--;
        }

        if (this.vaultCooldown > 0) {
            this.vaultCooldown--;
        }

        if (this.sprintMemory > 0) {
            this.sprintMemory--;
        }
    }

    public void markSprinting(int ticks) {
        this.sprintMemory = ticks;
    }

    public void setSprintHeld(boolean held) {
        this.sprintHeld = held;
    }

    public boolean sprintHeld() {
        return this.sprintHeld;
    }

    public void setGripHeld(boolean held) {
        this.gripHeld = held;
    }

    public boolean gripHeld() {
        return this.gripHeld;
    }

    public boolean wasSprinting() {
        return this.sprintMemory > 0;
    }

    public int launchTicks() {
        return this.launchTicks;
    }

    public Vec3 launchVelocity() {
        return this.launchVelocity;
    }

    public void beginLaunch(Vec3 velocity, int ticks) {
        this.launchVelocity = velocity;
        this.launchTicks = ticks;
    }

    public void tickLaunch() {
        if (--this.launchTicks <= 0) {
            this.launchVelocity = Vec3.ZERO;
        }
    }

    public void cancelLaunch() {
        this.launchTicks = 0;
        this.launchVelocity = Vec3.ZERO;
    }

    public void markPendingVault() {
        this.pendingVault = true;
    }

    public boolean consumePendingVault() {
        boolean pending = this.pendingVault;
        this.pendingVault = false;
        return pending;
    }
}
