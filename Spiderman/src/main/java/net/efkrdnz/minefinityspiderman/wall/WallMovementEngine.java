package net.efkrdnz.minefinityspiderman.wall;

import net.efkrdnz.minefinityspiderman.animation.SpidermanSwingAnimator;
import net.efkrdnz.minefinityspiderman.animation.SwingFlip;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.registry.SpidermanSuits;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class WallMovementEngine {
    private static final int CLIMB_MIN_HEIGHT = 3;
    private static final int SPRINT_MEMORY_TICKS = 6;
    private static final double WALL_RUN_SPEED = 0.46;
    private static final double LOOK_STABLE = 0.32;
    private static final double WALL_CRAWL_SPEED = 0.16;
    private static final double WALL_CREEP_SPEED = 0.075;
    private static final double WALL_STICK_SPEED = 0.16;
    private static final double VAULT_UP_SPEED = 0.62;
    private static final double VAULT_FORWARD_SPEED = 0.42;
    private static final int VAULT_COOLDOWN_TICKS = 14;
    private static final double RUN_UP_START_SPEED = 0.46;
    private static final int RUN_UP_MAX_TICKS = 26;
    private static final double RUN_ALONG_MIN_SPEED = 0.14;
    private static final double RUN_ALONG_ENTER_SPEED = 0.24;
    private static final int RUN_ALONG_MAX_TICKS = 70;
    private static final double WALL_JUMP_SPEED = 0.85;
    private static final double WALL_JUMP_LIFT = 0.32;
    private static final double WEB_VAULT_SPEED = 1.55;
    private static final double WEB_VAULT_LIFT = 0.38;
    private static final int WEB_VAULT_LINEAR_TICKS = 9;
    private static final double MANTLE_UP_SPEED = 0.42;
    private static final int DETACH_REGRAB_TICKS = 8;
    private static final int SURFACE_GRACE_TICKS = 3;

    private WallMovementEngine() {
    }

    public static WallMoveSnapshot snapshot(Player player) {
        return player.getData(SpidermanAttachments.WALL_MOVE.get());
    }

    public static void tick(Player player, boolean swingActive) {
        WallMoveSnapshot snapshot = snapshot(player);
        snapshot.tickCooldowns();
        if (player.isSprinting()) {
            snapshot.markSprinting(6);
        }

        if (!canWallMove(player)) {
            snapshot.cancelLaunch();
            detach(snapshot, 0);
        } else {
            if (snapshot.launchTicks() > 0) {
                if (!player.horizontalCollision && !player.verticalCollision) {
                    player.setDeltaMovement(snapshot.launchVelocity());
                    player.fallDistance = 0.0F;
                    snapshot.tickLaunch();
                    return;
                }

                snapshot.cancelLaunch();
            }

            if (swingActive && snapshot.state().isActive()) {
                detach(snapshot, 0);
            } else {
                snapshot.tickInState();
                switch (snapshot.state()) {
                    case NONE:
                        tickDetached(player, snapshot, swingActive);
                        break;
                    case RUN_UP:
                        tickRunUp(player, snapshot);
                        break;
                    case RUN_ALONG:
                        tickRunAlong(player, snapshot);
                        break;
                    case CLING:
                        tickCling(player, snapshot, swingActive);
                        break;
                    case CEILING:
                        tickCeiling(player, snapshot);
                }

                if (snapshot.state().isActive()) {
                    player.fallDistance = 0.0F;
                }
            }
        }
    }

    private static boolean canWallMove(Player player) {
        return snapshot(player).gripHeld()
            && SpidermanSuitAccess.isActive(player, SpidermanSuits.WALL_CRAWL)
            && player.isAlive()
            && !player.isSpectator()
            && !player.getAbilities().flying
            && !player.isFallFlying()
            && !player.isPassenger()
            && !player.isInWaterOrBubble()
            && !player.isInLava();
    }

    private static void tickDetached(Player player, WallMoveSnapshot snapshot, boolean swingActive) {
        if (snapshot.regrabCooldown() <= 0) {
            Vec3 velocity = player.getDeltaMovement();
            double horizontalSpeed = velocity.horizontalDistance();
            if (player.onGround() && snapshot.wasSprinting() && player.horizontalCollision && snapshot.vaultCooldown() <= 0) {
                Direction wall = WallSense.findWall(player);
                if (wall != null) {
                    int height = WallSense.wallHeightAboveFeet(player, wall);
                    if (height == 2 && WallSense.isClearAboveWall(player, wall, height)) {
                        applyVault(player, snapshot, wall);
                        snapshot.markPendingVault();
                        return;
                    }

                    if (height >= 3) {
                        snapshot.setState(WallMoveState.RUN_UP, wall);
                        player.setDeltaMovement(velocity.x * 0.4, Math.max(velocity.y, 0.46), velocity.z * 0.4);
                        return;
                    }
                }
            }

            if (!swingActive && !player.onGround() && velocity.y > -0.5 && horizontalSpeed >= 0.24) {
                Direction side = findSideWall(player, velocity);
                if (side != null) {
                    snapshot.setState(WallMoveState.RUN_ALONG, side);
                    return;
                }
            }

            if (!swingActive && !player.isShiftKeyDown()) {
                if (!player.onGround() && velocity.y >= -0.06 && WallSense.isCeilingAbove(player)) {
                    snapshot.setState(WallMoveState.CEILING, null);
                    return;
                }

                if (player.horizontalCollision) {
                    Direction wall = WallSense.findWall(player);
                    if (wall != null && WallSense.wallHeightAboveFeet(player, wall) >= 3) {
                        snapshot.setState(WallMoveState.CLING, wall);
                        return;
                    }
                }
            }
        }
    }

    public static boolean travelOnWall(Player player, Vec3 travelVector) {
        WallMoveSnapshot snapshot = snapshot(player);
        if (snapshot.state().ownsMovement() && !player.getAbilities().flying) {
            Vec3 normal = surfaceNormal(snapshot);
            if (normal == null) {
                return false;
            }

            Vec3 planeUp = new Vec3(0.0, 1.0, 0.0);
            planeUp = planeUp.subtract(normal.scale(planeUp.dot(normal)));
            if (planeUp.lengthSqr() < 1.0E-4) {
                Vec3 facing = Vec3.directionFromRotation(0.0F, player.getYRot());
                planeUp = facing.subtract(normal.scale(facing.dot(normal)));
            }

            planeUp = planeUp.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : planeUp.normalize();
            Vec3 look = player.getLookAngle();
            Vec3 flattened = look.subtract(normal.scale(look.dot(normal)));
            double strength = flattened.length();
            Vec3 forward = strength < 0.32
                ? planeUp.scale(1.0 - strength / 0.32).add(flattened.scale(1.0 / Math.max(strength, 1.0E-4)).scale(strength / 0.32))
                : flattened.scale(1.0 / strength);
            forward = forward.lengthSqr() < 1.0E-4 ? planeUp : forward.normalize();
            Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
            Vec3 flatOnPlane = flatLook.subtract(normal.scale(flatLook.dot(normal)));
            Vec3 left = flatOnPlane.lengthSqr() < 1.0E-4 ? planeUp.cross(normal).normalize() : normal.cross(flatOnPlane.normalize()).normalize();
            Vec3 wish = forward.scale(player.zza).add(left.scale(player.xxa));
            if (wish.lengthSqr() > 1.0) {
                wish = wish.normalize();
            }

            double speed = player.isShiftKeyDown() ? 0.075 : (snapshot.sprintHeld() ? 0.46 : 0.16);
            Vec3 across = wish.scale(speed);
            player.move(MoverType.SELF, across.subtract(normal.scale(0.16)));
            player.fallDistance = 0.0F;
            player.setDeltaMovement(across);
            return true;
        } else {
            return false;
        }
    }

    private static Vec3 surfaceNormal(WallMoveSnapshot snapshot) {
        if (snapshot.state() == WallMoveState.CEILING) {
            return new Vec3(0.0, -1.0, 0.0);
        }

        Direction wall = snapshot.wallDirection();
        return wall == null ? null : new Vec3(-wall.getStepX(), 0.0, -wall.getStepZ());
    }

    private static Direction findSideWall(Player player, Vec3 velocity) {
        double horizontal = velocity.horizontalDistance();
        if (horizontal < 1.0E-4) {
            return null;
        }

        Vec3 travel = new Vec3(velocity.x / horizontal, 0.0, velocity.z / horizontal);

        for (Direction direction : Plane.HORIZONTAL) {
            if (WallSense.isWallToward(player, direction)) {
                double along = travel.x * direction.getStepX() + travel.z * direction.getStepZ();
                if (Math.abs(along) < 0.55) {
                    return direction;
                }
            }
        }

        return null;
    }

    private static void tickRunUp(Player player, WallMoveSnapshot snapshot) {
        Direction wall = snapshot.wallDirection();
        if (wall == null) {
            detach(snapshot, 0);
        } else if (player.getDeltaMovement().y > 0.02 && WallSense.wallHeightAboveFeet(player, wall) == 0) {
            mantle(player, snapshot, wall);
        } else if (surfaceStillThere(player, snapshot, wall)) {
            if (player.getDeltaMovement().y < 0.06 || snapshot.ticksInState() > 26) {
                snapshot.setState(WallMoveState.CLING, wall);
            }
        }
    }

    private static void tickRunAlong(Player player, WallMoveSnapshot snapshot) {
        Direction wall = snapshot.wallDirection();
        if (wall == null || player.onGround() || player.isShiftKeyDown()) {
            detach(snapshot, player.isShiftKeyDown() ? 8 : 0);
        } else if (surfaceStillThere(player, snapshot, wall)) {
            double speed = player.getDeltaMovement().horizontalDistance();
            if (speed < 0.11900000000000001 || snapshot.ticksInState() > 70) {
                if (WallSense.wallHeightAboveFeet(player, wall) >= 1) {
                    snapshot.setState(WallMoveState.CLING, wall);
                } else {
                    detach(snapshot, 8);
                }
            }
        }
    }

    private static void tickCling(Player player, WallMoveSnapshot snapshot, boolean swingActive) {
        if (swingActive) {
            detach(snapshot, 0);
        } else {
            Direction remembered = snapshot.wallDirection();
            if (remembered != null && player.getDeltaMovement().y > 0.02 && WallSense.wallHeightAboveFeet(player, remembered) == 0) {
                mantle(player, snapshot, remembered);
            } else {
                Direction wall = snapshot.wallDirection() != null && WallSense.isWallToward(player, snapshot.wallDirection())
                    ? snapshot.wallDirection()
                    : WallSense.findWall(player);
                if (wall == null) {
                    if (!snapshot.consumeGrace(3)) {
                        detach(snapshot, 0);
                    }
                } else {
                    snapshot.resetGrace();
                    snapshot.setState(WallMoveState.CLING, wall);
                    Vec3 velocity = player.getDeltaMovement();
                    if (velocity.y > 0.02 && !player.horizontalCollision && WallSense.isCeilingAbove(player)) {
                        snapshot.setState(WallMoveState.CEILING, wall);
                    } else {
                        if (player.onGround() && !player.horizontalCollision && velocity.horizontalDistance() > 0.08) {
                            detach(snapshot, 0);
                        }
                    }
                }
            }
        }
    }

    private static void tickCeiling(Player player, WallMoveSnapshot snapshot) {
        if (player.isShiftKeyDown()) {
            detach(snapshot, 8);
        } else if (!WallSense.isCeilingAbove(player)) {
            if (!snapshot.consumeGrace(3)) {
                detach(snapshot, 0);
            }
        } else {
            snapshot.resetGrace();
            if (player.horizontalCollision) {
                Direction wall = WallSense.findWall(player);
                if (wall != null) {
                    snapshot.setState(WallMoveState.CLING, wall);
                }
            }
        }
    }

    private static boolean surfaceStillThere(Player player, WallMoveSnapshot snapshot, Direction wall) {
        if (WallSense.isWallToward(player, wall)) {
            snapshot.resetGrace();
            return true;
        }

        if (!snapshot.consumeGrace(3)) {
            detach(snapshot, 0);
        }

        return false;
    }

    public static void applyVault(Player player, WallMoveSnapshot snapshot, Direction wall) {
        player.setDeltaMovement(wall.getStepX() * 0.42, 0.62, wall.getStepZ() * 0.42);
        player.hasImpulse = true;
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        snapshot.setVaultCooldown(14);
        if (player instanceof ServerPlayer serverPlayer) {
            SpidermanSwingAnimator.playLaunchSpin(serverPlayer, WebShooterArm.RIGHT, SwingFlip.FRONT);
        }
    }

    private static void mantle(Player player, WallMoveSnapshot snapshot, Direction wall) {
        Vec3 velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x + wall.getStepX() * 0.22, Math.max(velocity.y, 0.42), velocity.z + wall.getStepZ() * 0.22);
        player.hasImpulse = true;
        player.hurtMarked = true;
        detach(snapshot, 4);
    }

    public static boolean wallJump(Player player) {
        WallMoveSnapshot snapshot = snapshot(player);
        if (!snapshot.state().isActive()) {
            return false;
        }

        Vec3 look = player.getLookAngle();
        Vec3 away = snapshot.wallDirection() == null ? Vec3.ZERO : new Vec3(-snapshot.wallDirection().getStepX(), 0.0, -snapshot.wallDirection().getStepZ());
        Vec3 launch = look.scale(0.85).add(away.scale(0.25)).add(0.0, 0.32, 0.0);
        if (snapshot.state() == WallMoveState.CEILING) {
            launch = new Vec3(look.x * 0.5, Math.min(launch.y, -0.1), look.z * 0.5);
        }

        player.setDeltaMovement(launch);
        player.hasImpulse = true;
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        detach(snapshot, 8);
        return true;
    }

    public static boolean webVault(Player player) {
        WallMoveSnapshot snapshot = snapshot(player);
        if (!snapshot.state().isWallRun()) {
            return false;
        }

        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, Math.max(look.y, 0.0) * 0.4, look.z);
        if (flat.lengthSqr() < 1.0E-4) {
            flat = Vec3.directionFromRotation(0.0F, player.getYRot());
        }

        Vec3 launch = flat.normalize().scale(1.55).add(0.0, 0.38, 0.0);
        player.setDeltaMovement(launch);
        player.hasImpulse = true;
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        detach(snapshot, 8);
        snapshot.beginLaunch(launch, 9);
        if (player instanceof ServerPlayer serverPlayer) {
            SpidermanSwingAnimator.playLaunchSpin(serverPlayer, WebShooterArm.RIGHT, SwingFlip.BULLET);
        }

        return true;
    }

    private static void detach(WallMoveSnapshot snapshot, int regrabTicks) {
        snapshot.setState(WallMoveState.NONE, null);
        if (regrabTicks > 0) {
            snapshot.setRegrabCooldown(regrabTicks);
        }
    }
}
