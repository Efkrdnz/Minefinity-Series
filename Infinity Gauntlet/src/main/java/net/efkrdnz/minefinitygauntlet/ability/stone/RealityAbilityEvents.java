package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.mixins.BlockDisplayAccessor;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display.BlockDisplay;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class RealityAbilityEvents {
    private static final String PROXY_TAG = "MinefinityPolymorphProxy";
    private static final String PROXY_OWNER = "MinefinityPolymorphOwner";
    private static final String PROXY_EXPIRES = "MinefinityPolymorphExpires";
    private static final String INTANGIBLE_TAG = "MinefinityIntangibleBlock";
    private static final String INTANGIBLE_OWNER = "MinefinityIntangibleOwner";
    private static final String INTANGIBLE_EXPIRES = "MinefinityIntangibleExpires";
    private static final String INTANGIBLE_POSITION = "MinefinityIntangiblePos";
    private static final String INTANGIBLE_STATE = "MinefinityIntangibleState";
    private static final String SCAFFOLD_EXPIRES = "ExpiresAt";
    private static final String SCAFFOLD_BLOCKS = "Blocks";
    private static final String SCAFFOLD_POSITION = "Pos";
    private static final String SCAFFOLD_STATE = "State";
    private static final int MAX_SCAFFOLD_BATCHES = 64;
    private static final int MAX_SCAFFOLD_BLOCKS = 25;
    private static final BlockState TEMPORARY_SCAFFOLD = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final Map<ServerLevel, Set<UUID>> ACTIVE_PROXIES = new WeakHashMap<>();
    private static final Map<ServerLevel, Set<UUID>> ACTIVE_INTANGIBLE = new WeakHashMap<>();

    private RealityAbilityEvents() {
    }

    public static void registerProxy(Entity proxy) {
        if (proxy.level() instanceof ServerLevel level && proxy.getPersistentData().getBoolean("MinefinityPolymorphProxy")) {
            ACTIVE_PROXIES.computeIfAbsent(level, ignored -> new HashSet<>()).add(proxy.getUUID());
        }
    }

    public static boolean makeIntangible(ServerLevel level, ServerPlayer owner, BlockPos pos, long expiry) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir() && !state.hasBlockEntity() && level.isInWorldBounds(pos) && level.hasChunkAt(pos)) {
            BlockDisplay projection = EntityType.BLOCK_DISPLAY.create(level);
            if (projection == null) {
                return false;
            } else {
                ((BlockDisplayAccessor)projection).minefinityGauntlet$setBlockState(state);
                projection.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0.0F, 0.0F);
                projection.setInvulnerable(true);
                CompoundTag data = projection.getPersistentData();
                data.putBoolean("MinefinityIntangibleBlock", true);
                data.putUUID("MinefinityIntangibleOwner", owner.getUUID());
                data.putLong("MinefinityIntangibleExpires", Math.max(level.getGameTime() + 1L, expiry));
                data.putLong("MinefinityIntangiblePos", pos.asLong());
                data.put("MinefinityIntangibleState", NbtUtils.writeBlockState(state));
                if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) {
                    return false;
                } else if (!level.addFreshEntity(projection)) {
                    level.setBlock(pos, state, 3);
                    return false;
                } else {
                    registerIntangible(projection);
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    public static int createTemporaryScaffold(ServerLevel level, Collection<BlockPos> requested, long expiry) {
        List<RealityAbilityEvents.ScaffoldCell> cells = new ArrayList<>(25);
        Set<Long> seen = new HashSet<>();

        for (BlockPos rawPos : requested) {
            BlockPos pos = rawPos.immutable();
            if (cells.size() < 25 && seen.add(pos.asLong()) && level.isInWorldBounds(pos) && level.hasChunkAt(pos)) {
                BlockState state = level.getBlockState(pos);
                if (!state.hasBlockEntity() && state.canBeReplaced()) {
                    cells.add(new RealityAbilityEvents.ScaffoldCell(pos, state));
                }
            }
        }

        if (cells.isEmpty()) {
            return 0;
        }

        MinefinityGauntletModVariables.WorldVariables data = MinefinityGauntletModVariables.WorldVariables.get(level);
        if (!makeScaffoldRoom(level, data)) {
            return -1;
        }

        ListTag blocks = new ListTag();

        for (RealityAbilityEvents.ScaffoldCell cell : cells) {
            if (level.setBlock(cell.pos(), TEMPORARY_SCAFFOLD, 3)) {
                CompoundTag entry = new CompoundTag();
                entry.putLong("Pos", cell.pos().asLong());
                entry.put("State", NbtUtils.writeBlockState(cell.state()));
                blocks.add(entry);
            }
        }

        if (blocks.isEmpty()) {
            return 0;
        }

        CompoundTag batch = new CompoundTag();
        batch.putLong("ExpiresAt", Math.max(level.getGameTime() + 1L, expiry));
        batch.put("Blocks", blocks);
        data.reality_scaffolds.add(batch);
        data.setDirty();
        return blocks.size();
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel) {
            if (event.getEntity().getPersistentData().getBoolean("MinefinityPolymorphProxy")) {
                registerProxy(event.getEntity());
            }

            if (event.getEntity().getPersistentData().getBoolean("MinefinityIntangibleBlock")) {
                registerIntangible(event.getEntity());
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(Post event) {
        int serverTick = event.getServer().getTickCount();
        if (serverTick % 2 == 0) {
            tickProxies(event);
            tickIntangible(event);
        }

        if (serverTick % 20 == 0) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                restoreExpiredScaffolds(level);
            }
        }
    }

    private static void registerIntangible(Entity projection) {
        if (projection.level() instanceof ServerLevel level && projection.getPersistentData().getBoolean("MinefinityIntangibleBlock")) {
            ACTIVE_INTANGIBLE.computeIfAbsent(level, ignored -> new HashSet<>()).add(projection.getUUID());
        }
    }

    private static void tickIntangible(Post event) {
        Iterator<Entry<ServerLevel, Set<UUID>>> levels = ACTIVE_INTANGIBLE.entrySet().iterator();

        while (levels.hasNext()) {
            Entry<ServerLevel, Set<UUID>> tracked = levels.next();
            ServerLevel level = tracked.getKey();
            if (level.getServer() != event.getServer()) {
                levels.remove();
            } else {
                Iterator<UUID> projections = tracked.getValue().iterator();

                while (projections.hasNext()) {
                    Entity projection = level.getEntity(projections.next());
                    if (projection != null && !projection.isRemoved()) {
                        CompoundTag data = projection.getPersistentData();
                        if (!data.getBoolean("MinefinityIntangibleBlock")) {
                            projections.remove();
                        } else if (level.getGameTime() >= data.getLong("MinefinityIntangibleExpires")) {
                            restoreIntangible(level, projection, data);
                            projections.remove();
                        }
                    } else {
                        projections.remove();
                    }
                }

                if (tracked.getValue().isEmpty()) {
                    levels.remove();
                }
            }
        }
    }

    private static void restoreIntangible(ServerLevel level, Entity projection, CompoundTag data) {
        if (data.contains("MinefinityIntangiblePos", 4) && data.contains("MinefinityIntangibleState", 10)) {
            BlockPos pos = BlockPos.of(data.getLong("MinefinityIntangiblePos"));
            if (level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.getBlockState(pos).isAir()) {
                BlockState state = NbtUtils.readBlockState(
                    level.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), data.getCompound("MinefinityIntangibleState")
                );
                if (!state.isAir()) {
                    level.setBlock(pos, state, 3);
                }
            }
        }

        projection.discard();
    }

    private static void tickProxies(Post event) {
        Iterator<Entry<ServerLevel, Set<UUID>>> levels = ACTIVE_PROXIES.entrySet().iterator();

        while (levels.hasNext()) {
            Entry<ServerLevel, Set<UUID>> tracked = levels.next();
            ServerLevel level = tracked.getKey();
            if (level.getServer() != event.getServer()) {
                levels.remove();
            } else {
                Iterator<UUID> proxies = tracked.getValue().iterator();

                while (proxies.hasNext()) {
                    Entity proxy = level.getEntity(proxies.next());
                    if (proxy != null && !proxy.isRemoved() && proxy.getPersistentData().getBoolean("MinefinityPolymorphProxy")) {
                        CompoundTag proxyData = proxy.getPersistentData();
                        Entity owner = proxyData.hasUUID("MinefinityPolymorphOwner") ? level.getEntity(proxyData.getUUID("MinefinityPolymorphOwner")) : null;
                        if (owner != null && owner.isAlive() && level.getGameTime() < proxyData.getLong("MinefinityPolymorphExpires")) {
                            proxy.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
                        } else {
                            proxy.discard();
                            proxies.remove();
                        }
                    } else {
                        proxies.remove();
                    }
                }

                if (tracked.getValue().isEmpty()) {
                    levels.remove();
                }
            }
        }
    }

    private static void restoreExpiredScaffolds(ServerLevel level) {
        MinefinityGauntletModVariables.WorldVariables data = MinefinityGauntletModVariables.WorldVariables.get(level);
        ListTag batches = data.reality_scaffolds;
        boolean changed = false;

        for (int index = batches.size() - 1; index >= 0; index--) {
            CompoundTag batch = batches.getCompound(index);
            if (batch.getLong("ExpiresAt") <= level.getGameTime()) {
                RealityAbilityEvents.RestoreProgress progress = restoreLoadedCells(level, batch);
                changed |= progress.changed();
                if (progress.complete()) {
                    batches.remove(index);
                    changed = true;
                }
            }
        }

        if (changed) {
            data.setDirty();
        }
    }

    private static boolean makeScaffoldRoom(ServerLevel level, MinefinityGauntletModVariables.WorldVariables data) {
        ListTag batches = data.reality_scaffolds;

        boolean changed;
        for (changed = false; batches.size() >= 64; changed = true) {
            int oldestIndex = oldestBatch(batches);
            CompoundTag oldest = batches.getCompound(oldestIndex);
            RealityAbilityEvents.RestoreProgress progress = restoreLoadedCells(level, oldest);
            changed |= progress.changed();
            if (!progress.complete()) {
                if (changed) {
                    data.setDirty();
                }

                return false;
            }

            batches.remove(oldestIndex);
        }

        if (changed) {
            data.setDirty();
        }

        return true;
    }

    private static int oldestBatch(ListTag batches) {
        int oldestIndex = 0;
        long oldestExpiry = Long.MAX_VALUE;

        for (int index = 0; index < batches.size(); index++) {
            long expiry = batches.getCompound(index).getLong("ExpiresAt");
            if (expiry < oldestExpiry) {
                oldestExpiry = expiry;
                oldestIndex = index;
            }
        }

        return oldestIndex;
    }

    private static RealityAbilityEvents.RestoreProgress restoreLoadedCells(ServerLevel level, CompoundTag batch) {
        ListTag blocks = batch.getList("Blocks", 10);
        boolean changed = false;

        for (int index = blocks.size() - 1; index >= 0; index--) {
            CompoundTag entry = blocks.getCompound(index);
            if (entry.contains("Pos", 4) && entry.contains("State", 10)) {
                BlockPos pos = BlockPos.of(entry.getLong("Pos"));
                if (!level.isInWorldBounds(pos)) {
                    blocks.remove(index);
                    changed = true;
                } else if (level.hasChunkAt(pos)) {
                    if (!level.getBlockState(pos).is(Blocks.LIGHT_BLUE_STAINED_GLASS)) {
                        blocks.remove(index);
                        changed = true;
                    } else {
                        BlockState previous = NbtUtils.readBlockState(
                            level.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State")
                        );
                        if (level.setBlock(pos, previous, 3)) {
                            blocks.remove(index);
                            changed = true;
                        }
                    }
                }
            } else {
                blocks.remove(index);
                changed = true;
            }
        }

        return new RealityAbilityEvents.RestoreProgress(changed, blocks.isEmpty());
    }

    private record RestoreProgress(boolean changed, boolean complete) {
    }

    private record ScaffoldCell(BlockPos pos, BlockState state) {
    }
}
