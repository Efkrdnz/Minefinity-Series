package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class WorldSunderActivationProcedure {
    private static final int MAX_ACTIVE_SPREADS = 12;
    private static final int MAX_SPREADS_PER_CASTER = 4;
    private static final int AGGREGATE_BLOCKS_PER_LEVEL_TICK = 800;
    private static final int MAX_BLOCKS_PER_SPREAD_TICK = 400;
    private static final List<WorldSunderActivationProcedure.SpreadState> ACTIVE_SPREADS = new ArrayList<>();
    private static final Map<ServerLevel, Long> LAST_LEVEL_TICK = new WeakHashMap<>();

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null && world instanceof ServerLevel level) {
            BlockPos startPos = BlockPos.containing(x, y, z);
            BlockPos surfacePos = findNearestSunderCell(level, startPos);
            if (surfacePos != null) {
                if (!(entity instanceof ServerPlayer player && !AbilitySupport.canEdit(player, surfacePos, Direction.UP))) {
                    ACTIVE_SPREADS.removeIf(spread -> spread.isComplete() || spread.level.getServer() != level.getServer());
                    UUID casterId = entity.getUUID();

                    while (ACTIVE_SPREADS.stream().filter(spread -> spread.casterId.equals(casterId)).count() >= 4L) {
                        removeOldestSpread(casterId);
                    }

                    while (ACTIVE_SPREADS.size() >= 12) {
                        ACTIVE_SPREADS.remove(0);
                    }

                    createImpactEffect(level, surfacePos);
                    ACTIVE_SPREADS.add(new WorldSunderActivationProcedure.SpreadState(level, surfacePos, entity));
                }
            }
        }
    }

    public static void tickSpread(LevelAccessor world) {
        if (world instanceof ServerLevel level) {
            long gameTime = level.getGameTime();
            Long previousTick = LAST_LEVEL_TICK.put(level, gameTime);
            if (previousTick == null || previousTick != gameTime) {
                ACTIVE_SPREADS.removeIf(spreadx -> spreadx.isComplete() || spreadx.level.getServer() != level.getServer());
                List<WorldSunderActivationProcedure.SpreadState> levelSpreads = ACTIVE_SPREADS.stream().filter(spreadx -> spreadx.level == level).toList();
                int budget = 800;
                int remaining = levelSpreads.size();

                for (WorldSunderActivationProcedure.SpreadState spread : levelSpreads) {
                    if (budget <= 0) {
                        break;
                    }

                    int allowance = Math.min(400, Math.max(1, budget / Math.max(1, remaining)));
                    int processed = spread.tick(allowance);
                    budget -= processed;
                    remaining--;
                }

                ACTIVE_SPREADS.removeIf(WorldSunderActivationProcedure.SpreadState::isComplete);
            }
        }
    }

    private static void removeOldestSpread(UUID casterId) {
        for (int index = 0; index < ACTIVE_SPREADS.size(); index++) {
            if (ACTIVE_SPREADS.get(index).casterId.equals(casterId)) {
                ACTIVE_SPREADS.remove(index);
                return;
            }
        }
    }

    private static BlockPos findNearestSunderCell(ServerLevel level, BlockPos start) {
        if (safeLoadedPosition(level, start) && isSunderableCell(level, start)) {
            return start;
        }

        for (int radius = 1; radius <= 10; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) == radius || Math.abs(dy) == radius || Math.abs(dz) == radius) {
                            BlockPos checkPos = start.offset(dx, dy, dz);
                            if (safeLoadedPosition(level, checkPos) && isSunderableCell(level, checkPos)) {
                                return checkPos;
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    private static void createImpactEffect(ServerLevel level, BlockPos pos) {
        PowerFxNetwork.sendAt(level, PowerFxNetwork.FxType.SUNDER_IMPACT, Vec3.atCenterOf(pos), 1.6F);
        level.playSound((Player)null, pos, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 3.0F, 0.5F);
        level.playSound((Player)null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 2.0F, 0.7F);
    }

    private static List<BlockPos> getAllAdjacentSunderCells(ServerLevel level, BlockPos pos) {
        List<BlockPos> adjacent = new ArrayList<>();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        BlockPos checkPos = pos.offset(dx, dy, dz);
                        if (safeLoadedPosition(level, checkPos)) {
                            if (containsFluid(level, checkPos)) {
                                adjacent.add(checkPos);
                            } else if (isSunderableCell(level, checkPos) && isExposedToAir(level, checkPos)) {
                                adjacent.add(checkPos);
                            } else if (!isSunderableCell(level, checkPos)) {
                                for (int stretch = 1; stretch <= 2; stretch++) {
                                    BlockPos stretchPos = pos.offset(dx * stretch, dy * stretch, dz * stretch);
                                    if (safeLoadedPosition(level, stretchPos)
                                        && (containsFluid(level, stretchPos) || isSunderableCell(level, stretchPos) && isExposedToAir(level, stretchPos))) {
                                        adjacent.add(stretchPos);
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return adjacent;
    }

    private static boolean isSunderableCell(ServerLevel level, BlockPos pos) {
        return !level.isEmptyBlock(pos) || containsFluid(level, pos);
    }

    private static boolean containsFluid(ServerLevel level, BlockPos pos) {
        return !level.getFluidState(pos).isEmpty();
    }

    private static void eraseCell(ServerLevel level, BlockPos pos) {
        if (isSunderableCell(level, pos)) {
            if (containsFluid(level, pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            } else {
                level.removeBlock(pos, false);
            }
        }
    }

    private static boolean isExposedToAir(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos adjacentPos = pos.relative(dir);
            if (safeLoadedPosition(level, adjacentPos) && level.isEmptyBlock(adjacentPos)) {
                return true;
            }
        }

        return false;
    }

    private static boolean safeLoadedPosition(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos);
    }

    private static void obliterateNearbyEntities(ServerLevel level, BlockPos pos, Entity caster, ServerPlayer casterPlayer) {
        AABB area = new AABB(pos).inflate(1.5);

        for (Entity target : level.getEntitiesOfClass(Entity.class, area)) {
            if (target != caster && target.isAlive() && (casterPlayer == null || AbilitySupport.canEdit(casterPlayer, target.blockPosition(), Direction.UP))) {
                PowerFxNetwork.sendAt(level, PowerFxNetwork.FxType.DISINTEGRATE, target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), 1.0F);
                if (target instanceof ServerPlayer player) {
                    player.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                } else {
                    DespawnAttackCredit.removeKilled(casterPlayer, target);
                }
            }
        }
    }

    private static class SpreadState {
        private final ServerLevel level;
        private final Set<BlockPos> visited;
        private final Queue<BlockPos> queue;
        private final BlockPos origin;
        private final Entity caster;
        private final UUID casterId;
        private final boolean playerCast;
        private final int maxSpread;
        private final int maxBlocks;
        private int totalProcessed;
        private boolean complete;

        SpreadState(ServerLevel level, BlockPos origin, Entity caster) {
            this.level = level;
            this.visited = new HashSet<>();
            this.queue = new LinkedList<>();
            this.origin = origin;
            this.caster = caster;
            this.casterId = caster.getUUID();
            this.playerCast = caster instanceof ServerPlayer;
            this.maxSpread = 150;
            this.maxBlocks = 20000;
            this.totalProcessed = 0;
            this.complete = false;
            this.queue.add(origin);
            this.visited.add(origin);
        }

        int tick(int allowance) {
            if (this.complete) {
                return 0;
            }

            ServerPlayer casterPlayer = this.playerCast ? this.level.getServer().getPlayerList().getPlayer(this.casterId) : null;
            if (!this.playerCast || casterPlayer != null && casterPlayer.serverLevel() == this.level) {
                int processedThisTick = 0;

                while (processedThisTick < allowance && this.totalProcessed < this.maxBlocks) {
                    BlockPos current = this.queue.poll();
                    if (current == null) {
                        this.complete = true;
                        break;
                    }

                    processedThisTick++;
                    this.totalProcessed++;
                    if (WorldSunderActivationProcedure.safeLoadedPosition(this.level, current)
                        && (casterPlayer == null || AbilitySupport.canEdit(casterPlayer, current, Direction.UP))) {
                        double distFromOrigin = Math.sqrt(current.distSqr(this.origin));
                        if (!(distFromOrigin > this.maxSpread)) {
                            float intensity = Math.max(0.3F, 1.0F - (float)(distFromOrigin / this.maxSpread));
                            WorldSunderActivationProcedure.eraseCell(this.level, current);
                            if ((this.totalProcessed & 7) == 0) {
                                PowerFxNetwork.sendAt(this.level, PowerFxNetwork.FxType.SUNDER_IMPACT, Vec3.atCenterOf(current), intensity);
                            }

                            if ((this.totalProcessed & 31) == 0) {
                                AbilityFx.burst(
                                    this.level, Vec3.atCenterOf(current), 1, 2, 5.0F, 1.2F + intensity, 36, current.asLong() ^ this.level.getGameTime()
                                );
                            }

                            if (this.totalProcessed % 3 == 0) {
                                WorldSunderActivationProcedure.obliterateNearbyEntities(this.level, current, this.caster, casterPlayer);
                            }

                            for (BlockPos neighbor : WorldSunderActivationProcedure.getAllAdjacentSunderCells(this.level, current)) {
                                if (!this.visited.contains(neighbor)) {
                                    this.visited.add(neighbor);
                                    this.queue.add(neighbor);
                                }
                            }
                        }
                    }
                }

                if (this.queue.isEmpty() || this.totalProcessed >= this.maxBlocks) {
                    this.complete = true;
                }

                return processedThisTick;
            } else {
                this.complete = true;
                return 0;
            }
        }

        boolean isComplete() {
            return this.complete;
        }
    }
}
