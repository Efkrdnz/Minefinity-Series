package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec3;

final class StoneFlightController {
    private static final String ANTI_GRAVITY_ACTIVE = "SpaceAntiGravityActive";
    private static final String ANTI_GRAVITY_APPLIED = "SpaceAntiGravityApplied";
    private static final String ANTI_GRAVITY_PREVIOUS = "SpaceAntiGravityPreviousNoGravity";
    private static final String CREATIVE_FLIGHT_ACTIVE = "SoulCreativeFlightActive";
    private static final String CREATIVE_FLIGHT_GRANTED = "SoulCreativeFlightGranted";
    private static final String CREATIVE_FLIGHT_PREVIOUS_MAYFLY = "SoulCreativeFlightPreviousMayfly";
    private static final String CREATIVE_FLIGHT_PREVIOUS_FLYING = "SoulCreativeFlightPreviousFlying";
    private static final String CREATIVE_FLIGHT_PREVIOUS_NATURAL = "SoulCreativeFlightPreviousNatural";

    private StoneFlightController() {
    }

    static boolean toggleAntiGravity(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        boolean active = !root.getBoolean("SpaceAntiGravityActive");
        root.putBoolean("SpaceAntiGravityActive", active);
        refresh(player);
        return active;
    }

    static boolean toggleCreativeFlight(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        boolean active = !root.getBoolean("SoulCreativeFlightActive");
        root.putBoolean("SoulCreativeFlightActive", active);
        refresh(player);
        return active;
    }

    static boolean antiGravityActive(ServerPlayer player) {
        return AbilityState.data(player).getBoolean("SpaceAntiGravityActive");
    }

    static boolean creativeFlightActive(ServerPlayer player) {
        return AbilityState.data(player).getBoolean("SoulCreativeFlightActive");
    }

    static void refresh(ServerPlayer player) {
        tick(player);
    }

    static void tick(ServerPlayer player) {
        if (!GauntletAccess.hasGauntlet(player)) {
            suspend(player);
        } else {
            CompoundTag root = AbilityState.data(player);
            boolean soulInstalled = GauntletStones.hasCarriedStone(player, 4);
            boolean spaceInstalled = GauntletStones.hasCarriedStone(player, 0);
            if (soulInstalled && root.getBoolean("SoulCreativeFlightActive")) {
                releaseAntiGravity(player, root);
                grantCreativeFlight(player, root);
                player.resetFallDistance();
                if (player.tickCount % 20 == 0) {
                    int profile = player.getAbilities().flying ? 5 : 12;
                    AbilityFx.trail(player, 4, profile, 1.5F, 1.05F, 28, player.serverLevel().getGameTime() ^ player.getUUID().getMostSignificantBits());
                }
            } else {
                revokeCreativeFlight(player, root);
                if (spaceInstalled && root.getBoolean("SpaceAntiGravityActive")) {
                    applyAntiGravity(player, root);
                } else {
                    releaseAntiGravity(player, root);
                }
            }
        }
    }

    static void cleanup(ServerPlayer player) {
        suspend(player);
    }

    static void suspend(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        releaseAntiGravity(player, root);
        revokeCreativeFlight(player, root);
    }

    private static void grantCreativeFlight(ServerPlayer player, CompoundTag root) {
        Abilities abilities = player.getAbilities();
        boolean changed = false;
        if (!root.getBoolean("SoulCreativeFlightGranted")) {
            root.putBoolean("SoulCreativeFlightPreviousMayfly", abilities.mayfly);
            root.putBoolean("SoulCreativeFlightPreviousFlying", abilities.flying);
            root.putBoolean("SoulCreativeFlightPreviousNatural", hasNaturalFlight(player));
            root.putBoolean("SoulCreativeFlightGranted", true);
            abilities.mayfly = true;
            abilities.flying = true;
            changed = true;
        } else if (!abilities.mayfly) {
            abilities.mayfly = true;
            abilities.flying = true;
            changed = true;
        }

        if (changed) {
            player.onUpdateAbilities();
        }
    }

    private static void revokeCreativeFlight(ServerPlayer player, CompoundTag root) {
        if (root.getBoolean("SoulCreativeFlightGranted")) {
            Abilities abilities = player.getAbilities();
            boolean naturalFlight = hasNaturalFlight(player);
            boolean previousNaturalFlight = root.getBoolean("SoulCreativeFlightPreviousNatural");
            boolean restoreMayfly = root.getBoolean("SoulCreativeFlightPreviousMayfly") && !previousNaturalFlight;
            boolean previousFlying = root.getBoolean("SoulCreativeFlightPreviousFlying");
            boolean restoreFlying = restoreMayfly && previousFlying;
            if (naturalFlight) {
                abilities.mayfly = true;
                if (previousNaturalFlight && player.isCreative() && !player.isSpectator()) {
                    abilities.flying = previousFlying;
                }
            } else {
                abilities.mayfly = restoreMayfly;
                abilities.flying = restoreFlying;
            }

            root.remove("SoulCreativeFlightGranted");
            root.remove("SoulCreativeFlightPreviousMayfly");
            root.remove("SoulCreativeFlightPreviousFlying");
            root.remove("SoulCreativeFlightPreviousNatural");
            player.resetFallDistance();
            player.onUpdateAbilities();
        }
    }

    private static void applyAntiGravity(ServerPlayer player, CompoundTag root) {
        if (shouldSuspendAntiGravity(player)) {
            releaseAntiGravity(player, root);
        } else {
            if (!root.getBoolean("SpaceAntiGravityApplied")) {
                root.putBoolean("SpaceAntiGravityPreviousNoGravity", player.isNoGravity());
                root.putBoolean("SpaceAntiGravityApplied", true);
            }

            if (!player.isNoGravity()) {
                player.setNoGravity(true);
            }

            Vec3 motion = player.getDeltaMovement();
            boolean moving = motion.horizontalDistanceSqr() > 0.0025 || player.isSprinting();
            double targetVertical;
            if (player.isShiftKeyDown()) {
                targetVertical = -0.14;
            } else if (moving) {
                targetVertical = Mth.clamp(player.getLookAngle().y * 0.14, -0.09, 0.13);
                if (Math.abs(player.getLookAngle().y) < 0.12) {
                    targetVertical = 0.0;
                }
            } else {
                targetVertical = 0.0;
            }

            if (!player.isShiftKeyDown() && motion.y > 0.18) {
                targetVertical = Math.max(targetVertical, 0.16);
            }

            double vertical = Mth.clamp(Mth.lerp(0.38, motion.y, targetVertical), -0.16, 0.16);
            if (player.onGround() && !player.isShiftKeyDown()) {
                vertical = Math.max(0.0, vertical);
            }

            player.setDeltaMovement(motion.x * 0.997, vertical, motion.z * 0.997);
            player.hasImpulse = true;
            player.resetFallDistance();
            if (player.tickCount % 20 == 0) {
                AbilityFx.trail(player, 0, 1, 1.4F, 0.9F, 28, player.serverLevel().getGameTime() ^ player.getUUID().getLeastSignificantBits());
            }
        }
    }

    private static void releaseAntiGravity(ServerPlayer player, CompoundTag root) {
        if (root.getBoolean("SpaceAntiGravityApplied")) {
            player.setNoGravity(root.getBoolean("SpaceAntiGravityPreviousNoGravity"));
            root.remove("SpaceAntiGravityApplied");
            root.remove("SpaceAntiGravityPreviousNoGravity");
            player.resetFallDistance();
        }
    }

    private static boolean shouldSuspendAntiGravity(ServerPlayer player) {
        return player.isPassenger() || player.isFallFlying() || player.isInWaterOrBubble() || player.isInLava() || player.getAbilities().flying;
    }

    private static boolean hasNaturalFlight(ServerPlayer player) {
        return player.isCreative() || player.isSpectator();
    }
}
