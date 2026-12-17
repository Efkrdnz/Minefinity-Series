package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RealityPhaseController {
    private static final float PHASE_FLYING_SPEED = 0.075F;
    private static final int SAFE_EXIT_RADIUS = 12;
    private static final Map<Player, RealityPhaseController.OriginalState> APPLIED = Collections.synchronizedMap(new WeakHashMap<>());

    private RealityPhaseController() {
    }

    static void start(ServerPlayer player) {
        apply(player);
    }

    static void tickServer(ServerPlayer player) {
        if (isActiveUse(player)) {
            apply(player);
        } else {
            release(player);
        }
    }

    public static void tickClient(Player player) {
        if (isActiveUse(player)) {
            apply(player);
        } else {
            release(player);
        }
    }

    public static void release(Player player) {
        RealityPhaseController.OriginalState original = APPLIED.remove(player);
        if (original != null) {
            player.noPhysics = original.noPhysics();
            player.setNoGravity(original.noGravity());
            Abilities abilities = player.getAbilities();
            abilities.mayfly = original.mayFly();
            abilities.flying = original.flying();
            abilities.setFlyingSpeed(original.flyingSpeed());
            player.resetFallDistance();
            if (player instanceof ServerPlayer serverPlayer) {
                moveToSafeExit(serverPlayer, original);
                serverPlayer.onUpdateAbilities();
            }
        }
    }

    private static void apply(Player player) {
        RealityPhaseController.OriginalState original = APPLIED.get(player);
        if (original == null) {
            Abilities abilities = player.getAbilities();
            original = new RealityPhaseController.OriginalState(
                player.noPhysics,
                player.isNoGravity(),
                abilities.mayfly,
                abilities.flying,
                abilities.getFlyingSpeed(),
                player.level().dimension(),
                player.position()
            );
            APPLIED.put(player, original);
        }

        Abilities abilities = player.getAbilities();
        boolean abilitiesChanged = !abilities.mayfly || !abilities.flying || abilities.getFlyingSpeed() < 0.075F;
        player.noPhysics = true;
        player.setNoGravity(true);
        abilities.mayfly = true;
        abilities.flying = true;
        abilities.setFlyingSpeed(Math.max(original.flyingSpeed(), 0.075F));
        player.resetFallDistance();
        if (abilitiesChanged && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.onUpdateAbilities();
        }
    }

    private static boolean isActiveUse(Player player) {
        if (player != null && player.isUsingItem() && GauntletAccess.isGauntlet(player.getUseItem())) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            return Math.round(variables.SelectedStone) == 2L
                && Math.round(variables.SelectedPower) == 25L
                && GauntletStones.canUseStone(player, player.getUseItem(), 2);
        } else {
            return false;
        }
    }

    private static void moveToSafeExit(ServerPlayer player, RealityPhaseController.OriginalState original) {
        ServerLevel level = player.serverLevel();
        if (!level.noCollision(player, player.getBoundingBox())) {
            Vec3 current = player.position();
            BlockPos center = player.blockPosition();
            Vec3 best = null;
            double bestDistance = Double.MAX_VALUE;

            for (int dy = -12; dy <= 12; dy++) {
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.abs(dz)) <= 12) {
                            BlockPos candidatePos = center.offset(dx, dy, dz);
                            if (level.isInWorldBounds(candidatePos) && level.hasChunkAt(candidatePos)) {
                                Vec3 candidate = new Vec3(candidatePos.getX() + 0.5, candidatePos.getY(), candidatePos.getZ() + 0.5);
                                double distance = candidate.distanceToSqr(current);
                                if (!(distance >= bestDistance)) {
                                    AABB moved = player.getBoundingBox().move(candidate.subtract(current));
                                    if (level.noCollision(player, moved)) {
                                        best = candidate;
                                        bestDistance = distance;
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (best == null && original.dimension().equals(level.dimension())) {
                AABB originalBounds = player.getBoundingBox().move(original.position().subtract(current));
                if (level.hasChunkAt(BlockPos.containing(original.position())) && level.noCollision(player, originalBounds)) {
                    best = original.position();
                }
            }

            if (best != null) {
                player.teleportTo(best.x, best.y, best.z);
            }
        }
    }

    private record OriginalState(
        boolean noPhysics, boolean noGravity, boolean mayFly, boolean flying, float flyingSpeed, ResourceKey<Level> dimension, Vec3 position
    ) {
    }
}
