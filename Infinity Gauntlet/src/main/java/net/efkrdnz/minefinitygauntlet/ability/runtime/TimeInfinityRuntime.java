package net.efkrdnz.minefinitygauntlet.ability.runtime;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class TimeInfinityRuntime {
    private static final int PLAYER_HISTORY_TICKS = 240;
    private static final int ENTITY_HISTORY_TICKS = 240;
    private static final int ENTITY_CAPTURE_INTERVAL = 4;
    private static final int MAX_ENTITY_CAPTURES_PER_LEVEL = 512;
    private static final double ENTITY_CAPTURE_RADIUS_SQUARED = 4096.0;
    private static final int MAX_ENTITY_HISTORIES = 768;
    private static final Map<UUID, ArrayDeque<TimeInfinityRuntime.TemporalSnapshot>> PLAYER_HISTORY = new HashMap<>();
    private static final Map<UUID, ArrayDeque<TimeInfinityRuntime.TemporalSnapshot>> ENTITY_HISTORY = new LinkedHashMap<>();
    private static final Map<UUID, Long> ENTITY_LAST_SEEN = new HashMap<>();
    private static final Map<UUID, TimeInfinityRuntime.TemporalAnchor> ANCHORS = new HashMap<>();
    private static final Map<UUID, List<TimeInfinityRuntime.RackedProjectile>> PROJECTILE_RACKS = new HashMap<>();
    private static final Set<UUID> TRAILS = new HashSet<>();
    private static final Map<TimeInfinityRuntime.MachineKey, TimeInfinityRuntime.AcceleratedMachine> ACCELERATED_MACHINES = new HashMap<>();
    private static final Map<TimeInfinityRuntime.MachineKey, Long> PAUSED_MACHINES = new HashMap<>();
    private static final Map<ResourceKey<Level>, TimeInfinityRuntime.DayShift> DAY_SHIFTS = new HashMap<>();

    private TimeInfinityRuntime() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (GauntletStones.hasCarriedStone(player, 3)) {
                long now = player.serverLevel().getGameTime();
                if ((player.tickCount & 1) == 0) {
                    append(PLAYER_HISTORY.computeIfAbsent(player.getUUID(), ignored -> new ArrayDeque<>()), snapshot(player, now), 122);
                }

                updateProjectileRack(player);
                if (TRAILS.contains(player.getUUID()) && player.tickCount % 4 == 0) {
                    AbilityFx.trail(player, 3, 4, 1.1F, 0.72F, 9, player.getUUID().getLeastSignificantBits());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 4 == 0) {
            captureEntityHistories(server);
            trimEntityHistories(server.overworld().getGameTime());
        }

        tickMachines(server);
        tickDayShifts(server);
        long overworldTime = server.overworld().getGameTime();
        ANCHORS.entrySet().removeIf(entry -> entry.getValue().expiresAt < overworldTime - 600L);
    }

    public static Optional<TimeInfinityRuntime.TemporalSnapshot> playerSnapshot(ServerPlayer player, int ticksAgo) {
        return select(PLAYER_HISTORY.get(player.getUUID()), player.serverLevel().getGameTime() - Math.max(0, ticksAgo));
    }

    public static Optional<TimeInfinityRuntime.TemporalSnapshot> entitySnapshot(LivingEntity entity, int ticksAgo) {
        return select(ENTITY_HISTORY.get(entity.getUUID()), entity.level().getGameTime() - Math.max(0, ticksAgo));
    }

    public static List<TimeInfinityRuntime.TemporalSnapshot> playerTrail(ServerPlayer player, int ticks, int stride) {
        ArrayDeque<TimeInfinityRuntime.TemporalSnapshot> history = PLAYER_HISTORY.get(player.getUUID());
        if (history == null) {
            return List.of();
        }

        long minimum = player.serverLevel().getGameTime() - ticks;
        List<TimeInfinityRuntime.TemporalSnapshot> result = new ArrayList<>();
        int index = 0;

        for (TimeInfinityRuntime.TemporalSnapshot snapshot : history) {
            if (snapshot.gameTime >= minimum && index++ % Math.max(1, stride) == 0) {
                result.add(snapshot);
            }
        }

        return result;
    }

    public static boolean restorePlayer(ServerPlayer player, TimeInfinityRuntime.TemporalSnapshot snapshot, boolean restoreVitals) {
        ServerLevel destination = player.getServer().getLevel(snapshot.dimension);
        if (destination != null && destination.hasChunkAt(BlockPos.containing(snapshot.position))) {
            if (player.serverLevel() != destination) {
                player.changeDimension(
                    new DimensionTransition(
                        destination, snapshot.position, snapshot.velocity, snapshot.yaw, snapshot.pitch, DimensionTransition.PLAY_PORTAL_SOUND
                    )
                );
            } else {
                player.teleportTo(snapshot.position.x, snapshot.position.y, snapshot.position.z);
                player.setYRot(snapshot.yaw);
                player.setXRot(snapshot.pitch);
                player.setDeltaMovement(snapshot.velocity);
            }

            player.fallDistance = 0.0F;
            if (restoreVitals) {
                player.setHealth(Math.max(1.0F, Math.min(player.getMaxHealth(), snapshot.health)));
                player.setAirSupply(snapshot.air);
                player.setRemainingFireTicks(snapshot.fireTicks);
            }

            return true;
        } else {
            return false;
        }
    }

    public static boolean restoreEntity(LivingEntity entity, TimeInfinityRuntime.TemporalSnapshot snapshot, boolean restoreHealth) {
        if (entity.level().dimension().equals(snapshot.dimension) && entity.level().hasChunkAt(BlockPos.containing(snapshot.position))) {
            entity.teleportTo(snapshot.position.x, snapshot.position.y, snapshot.position.z);
            entity.setYRot(snapshot.yaw);
            entity.setXRot(snapshot.pitch);
            entity.setDeltaMovement(snapshot.velocity);
            entity.fallDistance = 0.0F;
            if (restoreHealth) {
                entity.setHealth(Math.max(1.0F, Math.min(entity.getMaxHealth(), snapshot.health)));
            }

            entity.setAirSupply(snapshot.air);
            entity.setRemainingFireTicks(snapshot.fireTicks);
            return true;
        } else {
            return false;
        }
    }

    public static void setAnchor(ServerPlayer player, int lifetimeTicks) {
        ANCHORS.put(
            player.getUUID(),
            new TimeInfinityRuntime.TemporalAnchor(snapshot(player, player.serverLevel().getGameTime()), player.serverLevel().getGameTime() + lifetimeTicks)
        );
    }

    public static Optional<TimeInfinityRuntime.TemporalAnchor> anchor(ServerPlayer player) {
        TimeInfinityRuntime.TemporalAnchor anchor = ANCHORS.get(player.getUUID());
        if (anchor != null && anchor.expiresAt >= player.serverLevel().getGameTime()) {
            return Optional.of(anchor);
        }

        ANCHORS.remove(player.getUUID());
        return Optional.empty();
    }

    public static void clearAnchor(ServerPlayer player) {
        ANCHORS.remove(player.getUUID());
    }

    public static int rackProjectiles(ServerPlayer player, double radius) {
        if (PROJECTILE_RACKS.containsKey(player.getUUID())) {
            return -1;
        }

        Set<UUID> alreadyRacked = new HashSet<>();
        PROJECTILE_RACKS.values().forEach(list -> list.forEach(entry -> alreadyRacked.add(entry.entityId)));
        List<TimeInfinityRuntime.RackedProjectile> rack = new ArrayList<>();

        for (Projectile projectile : player.serverLevel()
            .getEntitiesOfClass(
                Projectile.class, player.getBoundingBox().inflate(radius), entity -> entity.isAlive() && !alreadyRacked.contains(entity.getUUID())
            )) {
            rack.add(
                new TimeInfinityRuntime.RackedProjectile(
                    player.serverLevel().dimension(), projectile.getUUID(), projectile.getDeltaMovement(), projectile.isNoGravity(), projectile.noPhysics
                )
            );
            projectile.setNoGravity(true);
            projectile.noPhysics = true;
            projectile.setDeltaMovement(Vec3.ZERO);
            if (rack.size() >= 16) {
                break;
            }
        }

        if (!rack.isEmpty()) {
            PROJECTILE_RACKS.put(player.getUUID(), rack);
        }

        return rack.size();
    }

    public static int releaseProjectiles(ServerPlayer player) {
        List<TimeInfinityRuntime.RackedProjectile> rack = PROJECTILE_RACKS.remove(player.getUUID());
        if (rack == null) {
            return 0;
        }

        Vec3 look = player.getLookAngle().normalize();
        int released = 0;

        for (int index = 0; index < rack.size(); index++) {
            TimeInfinityRuntime.RackedProjectile held = rack.get(index);
            ServerLevel origin = player.getServer().getLevel(held.dimension);
            if ((origin == null ? null : origin.getEntity(held.entityId)) instanceof Projectile projectile) {
                double speed = Math.max(0.7, Math.min(3.5, held.velocity.length()));
                double spread = (index - (rack.size() - 1) * 0.5) * 0.018;
                projectile.noPhysics = held.noPhysics;
                projectile.setNoGravity(held.noGravity);
                projectile.setDeltaMovement(look.add(spread, 0.0, -spread).normalize().scale(speed));
                projectile.hasImpulse = true;
                released++;
            }
        }

        return released;
    }

    public static int restoreProjectiles(ServerPlayer player) {
        List<TimeInfinityRuntime.RackedProjectile> rack = PROJECTILE_RACKS.remove(player.getUUID());
        if (rack == null) {
            return 0;
        }

        int restored = 0;

        for (TimeInfinityRuntime.RackedProjectile held : rack) {
            ServerLevel origin = player.getServer().getLevel(held.dimension);
            if ((origin == null ? null : origin.getEntity(held.entityId)) instanceof Projectile projectile) {
                restoreProjectile(projectile, held);
                restored++;
            }
        }

        return restored;
    }

    public static boolean hasProjectileRack(ServerPlayer player) {
        return PROJECTILE_RACKS.containsKey(player.getUUID());
    }

    public static boolean setTrail(ServerPlayer player, boolean enabled) {
        if (enabled) {
            TRAILS.add(player.getUUID());
        } else {
            TRAILS.remove(player.getUUID());
        }

        return enabled;
    }

    public static boolean trailEnabled(ServerPlayer player) {
        return TRAILS.contains(player.getUUID());
    }

    public static void clearPlayer(ServerPlayer player) {
        restoreProjectiles(player);
        UUID id = player.getUUID();
        PLAYER_HISTORY.remove(id);
        ENTITY_HISTORY.remove(id);
        ENTITY_LAST_SEEN.remove(id);
        ANCHORS.remove(id);
        TRAILS.remove(id);
    }

    public static void suspendPlayer(ServerPlayer player) {
        restoreProjectiles(player);
    }

    public static boolean supportsAcceleration(BlockEntity blockEntity) {
        return blockEntity instanceof AbstractFurnaceBlockEntity
            || blockEntity instanceof BrewingStandBlockEntity
            || blockEntity instanceof CampfireBlockEntity
            || blockEntity instanceof HopperBlockEntity
            || blockEntity instanceof CrafterBlockEntity;
    }

    public static void accelerateMachine(ServerLevel level, BlockPos pos, UUID owner, int durationTicks) {
        ACCELERATED_MACHINES.put(
            new TimeInfinityRuntime.MachineKey(level.dimension(), pos.immutable()),
            new TimeInfinityRuntime.AcceleratedMachine(owner, level.getGameTime() + durationTicks)
        );
    }

    public static boolean toggleMachinePause(ServerLevel level, BlockPos pos, int maximumTicks) {
        TimeInfinityRuntime.MachineKey key = new TimeInfinityRuntime.MachineKey(level.dimension(), pos.immutable());
        if (PAUSED_MACHINES.remove(key) != null) {
            return false;
        }

        PAUSED_MACHINES.put(key, level.getGameTime() + maximumTicks);
        return true;
    }

    public static boolean isMachinePaused(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return false;
        }

        Long expiry = PAUSED_MACHINES.get(new TimeInfinityRuntime.MachineKey(level.dimension(), pos));
        return expiry != null && expiry >= level.getGameTime();
    }

    public static void startDayShift(ServerLevel level, long targetDayTime, int durationTicks) {
        DAY_SHIFTS.put(level.dimension(), new TimeInfinityRuntime.DayShift(Math.floorMod(targetDayTime, 24000L), Math.max(1, durationTicks)));
    }

    public static int rewindNearby(ServerPlayer source, Vec3 center, double radius, int ticksAgo) {
        int rewound = 0;

        for (LivingEntity living : source.serverLevel()
            .getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(Math.min(128.0, radius)), Entity::isAlive)
            .stream()
            .limit(512L)
            .toList()) {
            if (!(living instanceof ServerPlayer other && !AbilitySupport.allied(source, other))) {
                Optional<TimeInfinityRuntime.TemporalSnapshot> snapshot = living == source
                    ? playerSnapshot(source, ticksAgo)
                    : entitySnapshot(living, ticksAgo);
                if (snapshot.isPresent() && (living == source ? restorePlayer(source, snapshot.get(), true) : restoreEntity(living, snapshot.get(), true))) {
                    rewound++;
                }
            }
        }

        return rewound;
    }

    private static void updateProjectileRack(ServerPlayer player) {
        List<TimeInfinityRuntime.RackedProjectile> rack = PROJECTILE_RACKS.get(player.getUUID());
        if (rack != null) {
            Iterator<TimeInfinityRuntime.RackedProjectile> iterator = rack.iterator();
            int index = 0;

            while (iterator.hasNext()) {
                TimeInfinityRuntime.RackedProjectile held = iterator.next();
                ServerLevel origin = player.getServer().getLevel(held.dimension);
                if (!((origin == null ? null : origin.getEntity(held.entityId)) instanceof Projectile projectile && projectile.isAlive())) {
                    iterator.remove();
                } else if (origin != player.serverLevel()) {
                    restoreProjectile(projectile, held);
                    iterator.remove();
                } else {
                    double angle = player.tickCount * 0.09 + index * Math.PI * 2.0 / Math.max(1, rack.size());
                    Vec3 orbit = player.position().add(Math.cos(angle) * 2.1, 1.15 + Math.sin(angle * 2.0) * 0.35, Math.sin(angle) * 2.1);
                    projectile.setPos(orbit.x, orbit.y, orbit.z);
                    projectile.setDeltaMovement(Vec3.ZERO);
                    projectile.setNoGravity(true);
                    projectile.noPhysics = true;
                    index++;
                }
            }

            if (rack.isEmpty()) {
                PROJECTILE_RACKS.remove(player.getUUID());
            }
        }
    }

    private static void restoreProjectile(Projectile projectile, TimeInfinityRuntime.RackedProjectile held) {
        projectile.noPhysics = held.noPhysics;
        projectile.setNoGravity(held.noGravity);
        projectile.setDeltaMovement(held.velocity);
        projectile.hasImpulse = true;
    }

    private static void tickMachines(MinecraftServer server) {
        Iterator<Entry<TimeInfinityRuntime.MachineKey, TimeInfinityRuntime.AcceleratedMachine>> accelerated = ACCELERATED_MACHINES.entrySet().iterator();

        while (accelerated.hasNext()) {
            Entry<TimeInfinityRuntime.MachineKey, TimeInfinityRuntime.AcceleratedMachine> entry = accelerated.next();
            ServerLevel level = server.getLevel(entry.getKey().dimension);
            if (level != null && entry.getValue().expiresAt >= level.getGameTime()) {
                BlockPos pos = entry.getKey().pos;
                if (level.hasChunkAt(pos)) {
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (!supportsAcceleration(blockEntity)) {
                        accelerated.remove();
                    } else {
                        BlockState state = level.getBlockState(pos);

                        for (int extra = 0; extra < 2; extra++) {
                            extraMachineTick(level, pos, state, blockEntity);
                        }

                        if (level.getGameTime() % 10L == 0L) {
                            AbilityFx.marker(level, Vec3.atCenterOf(pos), 3, 4, 1.2F, 0.55F, 12, pos.asLong());
                        }
                    }
                }
            } else {
                accelerated.remove();
            }
        }

        PAUSED_MACHINES.entrySet().removeIf(entryx -> {
            ServerLevel levelx = server.getLevel(((TimeInfinityRuntime.MachineKey)entryx.getKey()).dimension);
            return levelx == null || (Long)entryx.getValue() < levelx.getGameTime();
        });
    }

    private static void extraMachineTick(ServerLevel level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (blockEntity instanceof AbstractFurnaceBlockEntity furnace) {
            AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
        } else if (blockEntity instanceof BrewingStandBlockEntity brewingStand) {
            BrewingStandBlockEntity.serverTick(level, pos, state, brewingStand);
        } else if (blockEntity instanceof CampfireBlockEntity campfire) {
            CampfireBlockEntity.cookTick(level, pos, state, campfire);
        } else if (blockEntity instanceof HopperBlockEntity hopper) {
            HopperBlockEntity.pushItemsTick(level, pos, state, hopper);
        } else if (blockEntity instanceof CrafterBlockEntity crafter) {
            CrafterBlockEntity.serverTick(level, pos, state, crafter);
        }
    }

    private static void tickDayShifts(MinecraftServer server) {
        Iterator<Entry<ResourceKey<Level>, TimeInfinityRuntime.DayShift>> iterator = DAY_SHIFTS.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<ResourceKey<Level>, TimeInfinityRuntime.DayShift> entry = iterator.next();
            ServerLevel level = server.getLevel(entry.getKey());
            if (level == null) {
                iterator.remove();
            } else {
                TimeInfinityRuntime.DayShift shift = entry.getValue();
                long current = Math.floorMod(level.getDayTime(), 24000L);
                long distance = Math.floorMod(shift.target - current, 24000L);
                if (distance != 0L && shift.remainingTicks > 0) {
                    long step = Math.max(1L, (long)Math.ceil((double)distance / shift.remainingTicks));
                    level.setDayTime(level.getDayTime() + Math.min(distance, step));
                    shift.remainingTicks--;
                } else {
                    iterator.remove();
                }
            }
        }
    }

    private static TimeInfinityRuntime.TemporalSnapshot snapshot(LivingEntity entity, long now) {
        return new TimeInfinityRuntime.TemporalSnapshot(
            entity.level().dimension(),
            entity.position(),
            entity.getDeltaMovement(),
            entity.getYRot(),
            entity.getXRot(),
            entity.getHealth(),
            entity.getAirSupply(),
            entity.getRemainingFireTicks(),
            now
        );
    }

    private static void append(ArrayDeque<TimeInfinityRuntime.TemporalSnapshot> history, TimeInfinityRuntime.TemporalSnapshot snapshot, int maximum) {
        history.addLast(snapshot);

        while (history.size() > maximum) {
            history.removeFirst();
        }
    }

    private static Optional<TimeInfinityRuntime.TemporalSnapshot> select(ArrayDeque<TimeInfinityRuntime.TemporalSnapshot> history, long targetTime) {
        if (history != null && !history.isEmpty()) {
            TimeInfinityRuntime.TemporalSnapshot selected = history.getFirst();
            if (selected.gameTime > targetTime) {
                return Optional.empty();
            }

            for (TimeInfinityRuntime.TemporalSnapshot snapshot : history) {
                if (snapshot.gameTime > targetTime) {
                    break;
                }

                selected = snapshot;
            }

            return Optional.of(selected);
        } else {
            return Optional.empty();
        }
    }

    private static void captureEntityHistories(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            List<ServerPlayer> observers = level.players().stream().filter(GauntletAccess::hasGauntlet).toList();
            if (!observers.isEmpty()) {
                long now = level.getGameTime();
                Set<UUID> captured = new HashSet<>();

                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof LivingEntity living && living.isAlive() && nearAnotherPlayer(living, observers) && captured.add(living.getUUID())) {
                        append(ENTITY_HISTORY.computeIfAbsent(living.getUUID(), ignored -> new ArrayDeque<>()), snapshot(living, now), 62);
                        ENTITY_LAST_SEEN.put(living.getUUID(), now);
                        if (captured.size() >= 512) {
                            break;
                        }
                    }
                }
            }
        }
    }

    private static boolean nearAnotherPlayer(LivingEntity living, List<ServerPlayer> observers) {
        for (ServerPlayer observer : observers) {
            if (living != observer && living.distanceToSqr(observer) <= 4096.0) {
                return true;
            }
        }

        return false;
    }

    private static void trimEntityHistories(long now) {
        ENTITY_LAST_SEEN.entrySet().removeIf(entry -> {
            if (now - entry.getValue() <= 480L) {
                return false;
            }

            ENTITY_HISTORY.remove(entry.getKey());
            return true;
        });

        while (ENTITY_HISTORY.size() > 768) {
            UUID first = ENTITY_HISTORY.keySet().iterator().next();
            ENTITY_HISTORY.remove(first);
            ENTITY_LAST_SEEN.remove(first);
        }
    }

    private record AcceleratedMachine(UUID owner, long expiresAt) {
    }

    private static final class DayShift {
        private final long target;
        private int remainingTicks;

        private DayShift(long target, int remainingTicks) {
            this.target = target;
            this.remainingTicks = remainingTicks;
        }
    }

    private record MachineKey(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private record RackedProjectile(ResourceKey<Level> dimension, UUID entityId, Vec3 velocity, boolean noGravity, boolean noPhysics) {
    }

    public record TemporalAnchor(TimeInfinityRuntime.TemporalSnapshot snapshot, long expiresAt) {
    }

    public record TemporalSnapshot(
        ResourceKey<Level> dimension, Vec3 position, Vec3 velocity, float yaw, float pitch, float health, int air, int fireTicks, long gameTime
    ) {
    }
}
