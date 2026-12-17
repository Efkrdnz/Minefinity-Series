package net.efkrdnz.minefinitygauntlet.law.runtime.cataclysm;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class LawCataclysmService {
    public static final int MAX_ACTIVE_JOBS = 16;
    public static final int MAX_BLOCK_VISITS_PER_TICK = 8192;
    public static final int MAX_JOB_VISITS_PER_TICK = 1024;
    public static final int MAX_HORIZONTAL_EXTENT = 512;
    public static final int MAX_VERTICAL_EXTENT = 512;
    public static final int MAX_CONNECTED_POSITIONS = 65536;
    public static final long MAX_CHANGED_BLOCKS_PER_JOB = 1000000L;
    public static final float MAX_VANILLA_EXPLOSION_POWER = 32.0F;
    public static final float MAX_REQUESTED_EXPLOSION_POWER = 256.0F;
    public static final double MAX_EXPLOSION_ENTITY_SCALE = 1024.0;
    private static final int MIN_HORIZONTAL_COORDINATE = -29999984;
    private static final int MAX_HORIZONTAL_COORDINATE = 29999984;
    private static final Map<MinecraftServer, LawCataclysmService.RuntimeState> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile LawCataclysmService.BlockMutationGuard mutationGuard = (level, ownerUuid, lawUuid, pos, state) -> true;

    private LawCataclysmService() {
    }

    public static LawCataclysmService.EnqueueResult enqueue(ServerLevel level, UUID ownerUuid, UUID lawUuid, CompoundTag parameters, Vec3 center) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(ownerUuid, "ownerUuid");
        Objects.requireNonNull(lawUuid, "lawUuid");
        CompoundTag safe = parameters == null ? new CompoundTag() : parameters.copy();
        if (!finite(center)) {
            return LawCataclysmService.EnqueueResult.rejected("Cataclysm center must contain finite coordinates");
        }

        LawCataclysmService.BlockJob job;
        try {
            job = LawCataclysmService.BlockJob.create(level, ownerUuid, lawUuid, safe, center);
        } catch (IllegalArgumentException exception) {
            return LawCataclysmService.EnqueueResult.rejected(exception.getMessage());
        }

        MinecraftServer server = level.getServer();
        synchronized (STATES) {
            LawCataclysmService.RuntimeState state = STATES.computeIfAbsent(server, ignored -> new LawCataclysmService.RuntimeState());
            if (state.jobs.size() >= 16) {
                return LawCataclysmService.EnqueueResult.rejected("The server already has the maximum number of active cataclysm jobs");
            }

            state.jobs.addLast(job);
        }

        return new LawCataclysmService.EnqueueResult(
            true,
            job.jobId,
            job.boundingVolume,
            "Queued " + job.operation.serializedName + " " + job.shape.serializedName + " job across " + job.boundingVolume + " candidate blocks"
        );
    }

    public static LawCataclysmService.TickResult tick(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        LawCataclysmService.RuntimeState state;
        synchronized (STATES) {
            state = STATES.get(server);
            if (state == null || state.jobs.isEmpty()) {
                return LawCataclysmService.TickResult.EMPTY;
            }
        }

        int visits = 0;
        int changed = 0;
        int completed = 0;
        int jobsAtStart;
        synchronized (STATES) {
            jobsAtStart = state.jobs.size();
        }

        for (int jobIndex = 0; jobIndex < jobsAtStart && visits < 8192; jobIndex++) {
            LawCataclysmService.BlockJob job;
            synchronized (STATES) {
                job = state.jobs.pollFirst();
            }

            if (job == null) {
                break;
            }

            ServerLevel level = server.getLevel(job.dimension);
            if (level == null) {
                completed++;
            } else {
                int quantum = Math.min(job.visitsPerTick, 8192 - visits);

                for (int local = 0; local < quantum && job.hasNext(); local++) {
                    BlockPos pos = job.next();
                    visits++;
                    job.visited++;
                    if (job.contains(pos)) {
                        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                            job.skippedBounds++;
                        } else if (!level.hasChunkAt(pos)) {
                            job.skippedUnloaded++;
                        } else {
                            if (job.shape == LawCataclysmService.Shape.CONNECTED) {
                                BlockState stateAtPosition = level.getBlockState(pos);
                                if (!job.filter.matches(stateAtPosition)) {
                                    continue;
                                }

                                job.expandConnected(pos);
                            }

                            if (mutate(level, job, pos)) {
                                job.changed++;
                                changed++;
                            }
                        }
                    }
                }

                if (job.hasNext()) {
                    synchronized (STATES) {
                        state.jobs.addLast(job);
                    }
                } else {
                    completed++;
                    synchronized (STATES) {
                        state.completed.addLast(job.snapshot());

                        while (state.completed.size() > 32) {
                            state.completed.removeFirst();
                        }
                    }
                }
            }
        }

        int remaining;
        synchronized (STATES) {
            remaining = state.jobs.size();
            if (remaining == 0 && state.completed.isEmpty()) {
                STATES.remove(server);
            }
        }

        return new LawCataclysmService.TickResult(visits, changed, completed, remaining);
    }

    public static void clear(MinecraftServer server) {
        if (server != null) {
            synchronized (STATES) {
                STATES.remove(server);
            }
        }
    }

    public static boolean cancel(MinecraftServer server, UUID jobId) {
        if (server != null && jobId != null) {
            synchronized (STATES) {
                LawCataclysmService.RuntimeState state = STATES.get(server);
                return state != null && state.jobs.removeIf(job -> job.jobId.equals(jobId));
            }
        } else {
            return false;
        }
    }

    public static int cancelLaw(MinecraftServer server, UUID lawUuid) {
        if (server != null && lawUuid != null) {
            synchronized (STATES) {
                LawCataclysmService.RuntimeState state = STATES.get(server);
                if (state == null) {
                    return 0;
                }

                int before = state.jobs.size();
                state.jobs.removeIf(job -> job.lawUuid.equals(lawUuid));
                return before - state.jobs.size();
            }
        } else {
            return 0;
        }
    }

    public static List<LawCataclysmService.JobSnapshot> jobs(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }

        synchronized (STATES) {
            LawCataclysmService.RuntimeState state = STATES.get(server);
            if (state == null) {
                return List.of();
            }

            ArrayList<LawCataclysmService.JobSnapshot> snapshots = new ArrayList<>(state.jobs.size());

            for (LawCataclysmService.BlockJob job : state.jobs) {
                snapshots.add(job.snapshot());
            }

            return List.copyOf(snapshots);
        }
    }

    public static List<LawCataclysmService.JobSnapshot> recentlyCompleted(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }

        synchronized (STATES) {
            LawCataclysmService.RuntimeState state = STATES.get(server);
            return state == null ? List.of() : List.copyOf(state.completed);
        }
    }

    public static LawCataclysmService.ExplosionResult explode(ServerLevel level, UUID ownerUuid, UUID lawUuid, CompoundTag parameters, Vec3 center) {
        return explode(level, ownerUuid, lawUuid, parameters, center, entity -> false);
    }

    public static LawCataclysmService.ExplosionResult explode(
        ServerLevel level, UUID ownerUuid, UUID lawUuid, CompoundTag parameters, Vec3 center, Predicate<Entity> exempt
    ) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(ownerUuid, "ownerUuid");
        Objects.requireNonNull(lawUuid, "lawUuid");
        final Predicate<Entity> exemption = exempt == null ? entity -> false : exempt;
        CompoundTag safe = parameters == null ? new CompoundTag() : parameters.copy();
        if (!finite(center)) {
            return LawCataclysmService.ExplosionResult.rejected("Explosion center must contain finite coordinates");
        }

        BlockPos centerPos = BlockPos.containing(center);
        if (level.isInWorldBounds(centerPos) && level.getWorldBorder().isWithinBounds(centerPos) && level.hasChunkAt(centerPos)) {
            float requestedPower = (float)clamp(finiteNumber(safe, 8.0, "power", "strength"), 0.1, 256.0);
            float vanillaPower = Math.min(requestedPower, 32.0F);
            boolean fire = safe.getBoolean("fire");
            ExplosionInteraction requested = explosionInteraction(text(safe, "none", "interaction", "block_interaction", "block_mode"));
            boolean staged = requested == ExplosionInteraction.BLOCK && requestedPower > 32.0F;
            boolean downgraded = requested != ExplosionInteraction.NONE && !staged && !footprintLoaded(level, centerPos, Mth.ceil(vanillaPower) + 2);
            ExplosionInteraction actual = !staged && !downgraded ? requested : ExplosionInteraction.NONE;
            final double damageScale = clamp(finiteNumber(safe, 1.0, "entity_damage_scale"), 0.0, 1024.0);
            final double knockbackScale = clamp(finiteNumber(safe, 1.0, "knockback_scale"), 0.0, 1024.0);
            final boolean includePlayers = safe.getBoolean("include_players");
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUuid);
            Entity source = owner != null && owner.serverLevel() == level ? owner : null;
            ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
                @Override
                public boolean shouldDamageEntity(Explosion explosion, Entity target) {
                    return !exemption.test(target)
                        && (includePlayers || !(target instanceof Player))
                        && (damageScale > 0.0 || knockbackScale > 0.0)
                        && super.shouldDamageEntity(explosion, target);
                }

                @Override
                public float getEntityDamageAmount(Explosion explosion, Entity target) {
                    double scaled = super.getEntityDamageAmount(explosion, target) * damageScale;
                    return (float)Math.min(1000000.0, Math.max(0.0, scaled));
                }

                @Override
                public float getKnockbackMultiplier(Entity target) {
                    double scaled = super.getKnockbackMultiplier(target) * knockbackScale;
                    return (float)Math.min(1024.0, Math.max(0.0, scaled));
                }
            };
            LawCataclysmService.EnqueueResult stagedJob = staged ? enqueueExplosionDestruction(level, ownerUuid, lawUuid, safe, center, requestedPower) : null;
            if (stagedJob != null && !stagedJob.accepted()) {
                return LawCataclysmService.ExplosionResult.rejected(
                    "Explosion was not started because its staged block job could not be reserved: " + stagedJob.message()
                );
            }

            level.explode(source, level.damageSources().explosion(source, source), calculator, center, vanillaPower, fire, actual);
            boolean stagedAccepted = stagedJob != null && stagedJob.accepted();
            String message = downgraded
                ? "Explosion ran without block interaction because its full footprint was not loaded"
                : (
                    staged && stagedAccepted
                        ? "Explosion executed at the vanilla-safe power cap; requested block devastation was queued for staged processing"
                        : "Explosion executed"
                );
            return new LawCataclysmService.ExplosionResult(
                true,
                requestedPower,
                vanillaPower,
                requested.getSerializedName(),
                actual.getSerializedName(),
                downgraded,
                damageScale,
                knockbackScale,
                stagedAccepted,
                stagedAccepted ? stagedJob.jobId() : null,
                message
            );
        } else {
            return LawCataclysmService.ExplosionResult.rejected("Explosion center is outside loaded world bounds");
        }
    }

    private static LawCataclysmService.EnqueueResult enqueueExplosionDestruction(
        ServerLevel level, UUID ownerUuid, UUID lawUuid, CompoundTag sourceParameters, Vec3 center, float requestedPower
    ) {
        CompoundTag staged = new CompoundTag();
        staged.putString("operation", "destroy");
        staged.putString("shape", "sphere");
        staged.putDouble("radius", requestedPower);
        staged.putLong("max_blocks", 1000000L);
        staged.putInt("blocks_per_tick", 1024);
        String blockMode = text(sourceParameters, "destroy", "block_mode", "interaction", "block_interaction");
        staged.putBoolean("drops", blockMode.equals("break"));
        staged.putBoolean("include_block_entities", blockMode.equals("destroy") || blockMode.equals("erase"));
        staged.putBoolean("include_unbreakable", blockMode.equals("erase"));
        staged.putBoolean("update_neighbors", true);
        staged.putBoolean("_respect_explosion_blocks", true);
        if (sourceParameters.contains("_law_revision", 99)) {
            staged.putInt("_law_revision", sourceParameters.getInt("_law_revision"));
        }

        return enqueue(level, ownerUuid, lawUuid, staged, center);
    }

    public static LawCataclysmService.ErasureResult erase(Entity entity, UUID ownerUuid, UUID lawUuid, CompoundTag parameters) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(ownerUuid, "ownerUuid");
        Objects.requireNonNull(lawUuid, "lawUuid");
        if (entity.level() instanceof ServerLevel level) {
            if (entity instanceof ServerPlayer) {
                return LawCataclysmService.ErasureResult.rejected("Players cannot be timeline-erased by this backend");
            }

            if (entity.isRemoved()) {
                return LawCataclysmService.ErasureResult.rejected("Entity is already removed");
            }

            CompoundTag safe = parameters == null ? new CompoundTag() : parameters.copy();
            boolean persistent = !safe.contains("persistent", 1) || safe.getBoolean("persistent");
            TimelineTombstoneSavedData.Tombstone tombstone = null;
            if (persistent) {
                String note = safe.contains("note", 8) ? safe.getString("note") : "Erased by Universal Law";
                tombstone = TimelineTombstoneSavedData.get(level.getServer()).recordErasure(entity, ownerUuid, lawUuid, note);
            }

            UUID entityUuid = entity.getUUID();
            ResourceLocation entityType = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUuid);
            DespawnAttackCredit.discard(owner, entity);
            return new LawCataclysmService.ErasureResult(
                true, entityUuid, entityType, persistent, Optional.ofNullable(tombstone), "Entity erased from the active timeline"
            );
        } else {
            return LawCataclysmService.ErasureResult.rejected("Timeline erasure is server-only");
        }
    }

    public static LawCataclysmService.ErasureResult erase(Entity entity, UUID ownerUuid, UUID lawUuid) {
        return erase(entity, ownerUuid, lawUuid, new CompoundTag());
    }

    public static boolean isErased(MinecraftServer server, UUID entityUuid) {
        return TimelineTombstoneSavedData.get(server).contains(entityUuid);
    }

    public static boolean enforceTombstone(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level && !(entity instanceof ServerPlayer))) {
            return false;
        } else {
            if (!TimelineTombstoneSavedData.get(level.getServer()).contains(entity.getUUID())) {
                return false;
            }

            entity.discard();
            return true;
        }
    }

    public static void setMutationGuard(@Nullable LawCataclysmService.BlockMutationGuard guard) {
        mutationGuard = guard == null ? (level, ownerUuid, lawUuid, pos, state) -> true : guard;
    }

    private static boolean mutate(ServerLevel level, LawCataclysmService.BlockJob job, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (job.respectExplosionBlockRule && !LawWorldRuleService.allowsExplosionBlocks(level)) {
            job.skippedProtected++;
            return false;
        }

        if (!job.filter.matches(state)) {
            return false;
        }

        if (state.isAir() && job.operation == LawCataclysmService.Operation.DESTROY) {
            return false;
        }

        if (!job.includeBlockEntities && state.hasBlockEntity()) {
            job.skippedProtected++;
            return false;
        }

        if (job.includeUnbreakable || !state.is(BlockTags.WITHER_IMMUNE) && !(state.getDestroySpeed(level, pos) < 0.0F)) {
            if (!mutationGuard.mayMutate(level, job.ownerUuid, job.lawUuid, pos, state)) {
                job.skippedProtected++;
                return false;
            }

            if (job.operation != LawCataclysmService.Operation.REPLACE) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(job.ownerUuid);
                Entity source = owner != null && owner.serverLevel() == level ? owner : null;
                return level.destroyBlock(pos, job.drops, source, 512);
            }

            if (state.equals(job.replacement)) {
                return false;
            }

            if (job.drops && !state.isAir()) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(job.ownerUuid);
                Entity source = owner != null && owner.serverLevel() == level ? owner : null;
                level.destroyBlock(pos, true, source, 512);
            }

            return level.setBlock(pos, job.replacement, job.updateFlags);
        } else {
            job.skippedProtected++;
            return false;
        }
    }

    private static boolean footprintLoaded(ServerLevel level, BlockPos center, int radius) {
        int minChunkX = center.getX() - radius >> 4;
        int maxChunkX = center.getX() + radius >> 4;
        int minChunkZ = center.getZ() - radius >> 4;
        int maxChunkZ = center.getZ() + radius >> 4;
        int y = Mth.clamp(center.getY(), level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunkAt(new BlockPos(chunkX << 4, y, chunkZ << 4))) {
                    return false;
                }
            }
        }

        return true;
    }

    private static ExplosionInteraction explosionInteraction(String value) {
        return switch (value) {
            case "block", "blocks", "break", "destroy", "erase" -> ExplosionInteraction.BLOCK;
            case "mob" -> ExplosionInteraction.MOB;
            case "tnt" -> ExplosionInteraction.TNT;
            case "trigger" -> ExplosionInteraction.TRIGGER;
            case "keep" -> ExplosionInteraction.NONE;
            default -> ExplosionInteraction.NONE;
        };
    }

    private static boolean finite(@Nullable Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private static double finiteNumber(CompoundTag tag, double fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 99)) {
                double value = tag.getDouble(key);
                return Double.isFinite(value) ? value : fallback;
            }
        }

        return fallback;
    }

    private static int integer(CompoundTag tag, int fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 99)) {
                return tag.getInt(key);
            }
        }

        return fallback;
    }

    private static int halfExtent(CompoundTag tag, int fallback, int maximum, String directKey, String halfKey, String sizeKey) {
        if (tag.contains(directKey, 99)) {
            return (int)clamp(finiteNumber(tag, fallback, directKey), 0.0, maximum);
        } else if (tag.contains(halfKey, 99)) {
            return (int)clamp(finiteNumber(tag, fallback, halfKey), 0.0, maximum);
        } else if (tag.contains(sizeKey, 99)) {
            double size = clamp(finiteNumber(tag, fallback * 2.0 + 1.0, sizeKey), 1.0, maximum * 2.0);
            return (int)Math.ceil((size - 1.0) / 2.0);
        } else {
            return Mth.clamp(fallback, 0, maximum);
        }
    }

    private static int explicitSize(CompoundTag tag, String key, int maximum) {
        return !tag.contains(key, 99) ? -1 : Mth.clamp((int)Math.floor(finiteNumber(tag, 1.0, key)), 1, maximum);
    }

    private static String text(CompoundTag tag, String fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 8)) {
                String value = tag.getString(key).trim().toLowerCase(Locale.ROOT);
                return value.isEmpty() ? fallback : value;
            }
        }

        return fallback;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int clampCoordinate(long value) {
        return (int)Math.max(-29999984L, Math.min(29999984L, value));
    }

    @FunctionalInterface
    private interface BlockFilter {
        LawCataclysmService.BlockFilter ANY = state -> true;

        boolean matches(BlockState var1);

        private static LawCataclysmService.BlockFilter parse(String raw) {
            if (raw != null && !raw.isBlank() && !raw.trim().equals("*")) {
                String[] tokens = raw.split("[,;|]");
                if (tokens.length > 32) {
                    throw new IllegalArgumentException("Block filter contains more than 32 entries");
                }

                ArrayList<LawCataclysmService.BlockFilter> filters = new ArrayList<>(tokens.length);

                for (String rawToken : tokens) {
                    String token = rawToken.trim();
                    if (!token.isEmpty()) {
                        if (token.equals("*")) {
                            return ANY;
                        }

                        if (token.startsWith("#")) {
                            ResourceLocation id = ResourceLocation.tryParse(token.substring(1));
                            if (id == null) {
                                throw new IllegalArgumentException("Invalid block tag in filter: " + token);
                            }

                            TagKey<Block> tag = TagKey.create(Registries.BLOCK, id);
                            filters.add(state -> state.is(tag));
                        } else {
                            ResourceLocation id = ResourceLocation.tryParse(token);
                            if (id == null) {
                                throw new IllegalArgumentException("Invalid block ID in filter: " + token);
                            }

                            Block block = BuiltInRegistries.BLOCK
                                .getOptional(id)
                                .orElseThrow(() -> new IllegalArgumentException("Unknown block in filter: " + id));
                            filters.add(state -> state.is(block));
                        }
                    }
                }

                return filters.isEmpty() ? ANY : state -> filters.stream().anyMatch(filter -> filter.matches(state));
            } else {
                return ANY;
            }
        }
    }

    private static final class BlockJob {
        private final UUID jobId = UUID.randomUUID();
        private final UUID ownerUuid;
        private final UUID lawUuid;
        private final int lawRevision;
        private final ResourceKey<Level> dimension;
        private final Vec3 center;
        private final LawCataclysmService.Shape shape;
        private final LawCataclysmService.Operation operation;
        private final int radiusX;
        private final int radiusY;
        private final int radiusZ;
        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;
        private final int minZ;
        private final int maxZ;
        private final long boundingVolume;
        private final long maxBlocks;
        private final int visitsPerTick;
        private final boolean drops;
        private final boolean includeBlockEntities;
        private final boolean includeUnbreakable;
        private final boolean respectExplosionBlockRule;
        private final int updateFlags;
        private final LawCataclysmService.BlockFilter filter;
        private final BlockState replacement;
        private int x;
        private int y;
        private int z;
        private final int lineSteps;
        private int lineStep;
        private final ArrayDeque<Long> connectedFrontier;
        private final Set<Long> connectedSeen;
        private boolean finished;
        private long visited;
        private long changed;
        private long skippedUnloaded;
        private long skippedProtected;
        private long skippedBounds;

        private BlockJob(
            UUID ownerUuid,
            UUID lawUuid,
            int lawRevision,
            ResourceKey<Level> dimension,
            Vec3 center,
            LawCataclysmService.Shape shape,
            LawCataclysmService.Operation operation,
            int radiusX,
            int radiusY,
            int radiusZ,
            int minX,
            int maxX,
            int minY,
            int maxY,
            int minZ,
            int maxZ,
            long maxBlocks,
            int visitsPerTick,
            boolean drops,
            boolean includeBlockEntities,
            boolean includeUnbreakable,
            boolean respectExplosionBlockRule,
            int updateFlags,
            LawCataclysmService.BlockFilter filter,
            BlockState replacement
        ) {
            this.ownerUuid = ownerUuid;
            this.lawUuid = lawUuid;
            this.lawRevision = lawRevision;
            this.dimension = dimension;
            this.center = center;
            this.shape = shape;
            this.operation = operation;
            this.radiusX = radiusX;
            this.radiusY = radiusY;
            this.radiusZ = radiusZ;
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
            long boxVolume = (long)(maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            this.lineSteps = Math.max(1, Math.max(radiusX * 2, Math.max(radiusY * 2, radiusZ * 2)));
            this.boundingVolume = shape == LawCataclysmService.Shape.LINE ? this.lineSteps + 1L : boxVolume;
            this.maxBlocks = maxBlocks;
            this.visitsPerTick = visitsPerTick;
            this.drops = drops;
            this.includeBlockEntities = includeBlockEntities;
            this.includeUnbreakable = includeUnbreakable;
            this.respectExplosionBlockRule = respectExplosionBlockRule;
            this.updateFlags = updateFlags;
            this.filter = filter;
            this.replacement = replacement;
            this.x = minX;
            this.y = minY;
            this.z = minZ;
            if (shape == LawCataclysmService.Shape.CONNECTED) {
                this.connectedFrontier = new ArrayDeque<>();
                this.connectedSeen = new HashSet<>();
                long packedCenter = BlockPos.containing(center).asLong();
                this.connectedFrontier.addLast(packedCenter);
                this.connectedSeen.add(packedCenter);
            } else {
                this.connectedFrontier = null;
                this.connectedSeen = null;
            }
        }

        private static LawCataclysmService.BlockJob create(ServerLevel level, UUID ownerUuid, UUID lawUuid, CompoundTag parameters, Vec3 center) {
            LawCataclysmService.Shape shape = LawCataclysmService.Shape.parse(LawCataclysmService.text(parameters, "sphere", "shape"));
            String defaultOperation = parameters.contains("replacement", 8) ? "replace" : "destroy";
            LawCataclysmService.Operation operation = LawCataclysmService.Operation.parse(
                LawCataclysmService.text(parameters, defaultOperation, "operation", "mode")
            );
            int radius = (int)LawCataclysmService.clamp(LawCataclysmService.finiteNumber(parameters, 16.0, "radius"), 0.0, 512.0);
            int radiusX = LawCataclysmService.halfExtent(parameters, radius, 512, "radius_x", "half_x", "size_x");
            int radiusZ = LawCataclysmService.halfExtent(parameters, radius, 512, "radius_z", "half_z", "size_z");
            int radiusY;
            if (parameters.contains("height", 99)) {
                radiusY = (int)LawCataclysmService.clamp(
                    Math.ceil(LawCataclysmService.finiteNumber(parameters, radius * 2.0 + 1.0, "height") / 2.0), 0.0, 512.0
                );
            } else {
                radiusY = LawCataclysmService.halfExtent(parameters, radius, 512, "radius_y", "half_y", "size_y");
            }

            Block replacementBlock = Blocks.AIR;
            if (operation == LawCataclysmService.Operation.REPLACE) {
                ResourceLocation replacementId = ResourceLocation.tryParse(parameters.getString("replacement"));
                if (replacementId == null) {
                    throw new IllegalArgumentException("Replace jobs require a valid replacement block ID");
                }

                replacementBlock = BuiltInRegistries.BLOCK
                    .getOptional(replacementId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown replacement block: " + replacementId));
            }

            String filterText = parameters.contains("block_filter", 8) ? parameters.getString("block_filter") : parameters.getString("match");
            LawCataclysmService.BlockFilter filter;
            if (shape != LawCataclysmService.Shape.CONNECTED || filterText != null && !filterText.isBlank() && !filterText.trim().equals("*")) {
                filter = LawCataclysmService.BlockFilter.parse(filterText);
            } else {
                Block seedBlock = level.getBlockState(BlockPos.containing(center)).getBlock();
                filter = state -> state.is(seedBlock);
            }

            int baseX = Mth.floor(center.x);
            int baseY = Mth.floor(center.y);
            int baseZ = Mth.floor(center.z);
            int sizeX = LawCataclysmService.explicitSize(parameters, "size_x", 1025);
            int sizeY = LawCataclysmService.explicitSize(parameters, "size_y", 1025);
            int sizeZ = LawCataclysmService.explicitSize(parameters, "size_z", 1025);
            int minX = LawCataclysmService.clampCoordinate(sizeX > 0 ? baseX - (sizeX - 1L) / 2L : (long)baseX - radiusX);
            int maxX = LawCataclysmService.clampCoordinate(sizeX > 0 ? (long)minX + sizeX - 1L : (long)baseX + radiusX);
            int minZ = LawCataclysmService.clampCoordinate(sizeZ > 0 ? baseZ - (sizeZ - 1L) / 2L : (long)baseZ - radiusZ);
            int maxZ = LawCataclysmService.clampCoordinate(sizeZ > 0 ? (long)minZ + sizeZ - 1L : (long)baseZ + radiusZ);
            int rawMinY = sizeY > 0 ? baseY - (sizeY - 1) / 2 : baseY - radiusY;
            int rawMaxY = sizeY > 0 ? rawMinY + sizeY - 1 : baseY + radiusY;
            int minY = Math.max(level.getMinBuildHeight(), rawMinY);
            int maxY = Math.min(level.getMaxBuildHeight() - 1, rawMaxY);
            if (minY > maxY) {
                throw new IllegalArgumentException("Cataclysm volume is outside the dimension build height");
            }

            long maxBlocks = (long)LawCataclysmService.clamp(LawCataclysmService.finiteNumber(parameters, 65536.0, "max_blocks"), 1.0, 1000000.0);
            int visitsPerTick = Mth.clamp(LawCataclysmService.integer(parameters, 1024, "blocks_per_tick", "work_per_tick"), 1, 1024);
            boolean drops = parameters.getBoolean("drops");
            boolean includeBlockEntities = parameters.getBoolean("include_block_entities");
            boolean includeUnbreakable = parameters.getBoolean("include_unbreakable");
            boolean respectExplosionBlockRule = parameters.getBoolean("_respect_explosion_blocks");
            int lawRevision = parameters.contains("_law_revision", 99) ? parameters.getInt("_law_revision") : -1;
            boolean updateNeighbors = parameters.contains("update_neighbors", 1)
                ? parameters.getBoolean("update_neighbors")
                : !parameters.contains("notify_neighbors", 1) || parameters.getBoolean("notify_neighbors");
            int updateFlags = updateNeighbors ? 3 : 2;
            return new LawCataclysmService.BlockJob(
                ownerUuid,
                lawUuid,
                lawRevision,
                level.dimension(),
                center,
                shape,
                operation,
                radiusX,
                radiusY,
                radiusZ,
                minX,
                maxX,
                minY,
                maxY,
                minZ,
                maxZ,
                maxBlocks,
                visitsPerTick,
                drops,
                includeBlockEntities,
                includeUnbreakable,
                respectExplosionBlockRule,
                updateFlags,
                filter,
                replacementBlock.defaultBlockState()
            );
        }

        private boolean hasNext() {
            if (this.changed >= this.maxBlocks) {
                return false;
            } else if (this.shape == LawCataclysmService.Shape.LINE) {
                return this.lineStep <= this.lineSteps;
            } else {
                return this.shape != LawCataclysmService.Shape.CONNECTED ? !this.finished : this.connectedFrontier != null && !this.connectedFrontier.isEmpty();
            }
        }

        private BlockPos next() {
            if (this.shape == LawCataclysmService.Shape.LINE) {
                double progress = this.lineSteps == 0 ? 0.0 : (double)(this.lineStep++) / this.lineSteps;
                return BlockPos.containing(
                    this.center.x - this.radiusX + this.radiusX * 2.0 * progress,
                    this.center.y - this.radiusY + this.radiusY * 2.0 * progress,
                    this.center.z - this.radiusZ + this.radiusZ * 2.0 * progress
                );
            }

            if (this.shape == LawCataclysmService.Shape.CONNECTED) {
                return BlockPos.of(this.connectedFrontier.removeFirst());
            }

            BlockPos result = new BlockPos(this.x, this.y, this.z);
            if (++this.x > this.maxX) {
                this.x = this.minX;
                if (++this.z > this.maxZ) {
                    this.z = this.minZ;
                    if (++this.y > this.maxY) {
                        this.finished = true;
                    }
                }
            }

            return result;
        }

        private boolean contains(BlockPos pos) {
            if (this.shape != LawCataclysmService.Shape.BOX
                && this.shape != LawCataclysmService.Shape.LINE
                && this.shape != LawCataclysmService.Shape.CONNECTED) {
                double dx = (pos.getX() + 0.5 - this.center.x) / Math.max(0.5, this.radiusX + 0.5);
                double dz = (pos.getZ() + 0.5 - this.center.z) / Math.max(0.5, this.radiusZ + 0.5);
                if (this.shape == LawCataclysmService.Shape.CYLINDER) {
                    return dx * dx + dz * dz <= 1.0;
                }

                double dy = (pos.getY() + 0.5 - this.center.y) / Math.max(0.5, this.radiusY + 0.5);
                return dx * dx + dy * dy + dz * dz <= 1.0;
            } else {
                return true;
            }
        }

        private void expandConnected(BlockPos pos) {
            if (this.connectedFrontier != null && this.connectedSeen != null && this.connectedSeen.size() < 65536) {
                for (Direction direction : Direction.values()) {
                    BlockPos neighbor = pos.relative(direction);
                    if (neighbor.getX() >= this.minX
                        && neighbor.getX() <= this.maxX
                        && neighbor.getY() >= this.minY
                        && neighbor.getY() <= this.maxY
                        && neighbor.getZ() >= this.minZ
                        && neighbor.getZ() <= this.maxZ) {
                        long packed = neighbor.asLong();
                        if (this.connectedSeen.add(packed)) {
                            this.connectedFrontier.addLast(packed);
                        }

                        if (this.connectedSeen.size() >= 65536) {
                            break;
                        }
                    }
                }
            }
        }

        private LawCataclysmService.JobSnapshot snapshot() {
            return new LawCataclysmService.JobSnapshot(
                this.jobId,
                this.ownerUuid,
                this.lawUuid,
                this.lawRevision,
                this.dimension.location(),
                this.shape.serializedName,
                this.operation.serializedName,
                this.boundingVolume,
                this.maxBlocks,
                this.visited,
                this.changed,
                this.skippedUnloaded,
                this.skippedProtected,
                this.skippedBounds,
                !this.hasNext()
            );
        }
    }

    @FunctionalInterface
    public interface BlockMutationGuard {
        boolean mayMutate(ServerLevel var1, UUID var2, UUID var3, BlockPos var4, BlockState var5);
    }

    public record EnqueueResult(boolean accepted, @Nullable UUID jobId, long candidateBlocks, String message) {
        private static LawCataclysmService.EnqueueResult rejected(String message) {
            return new LawCataclysmService.EnqueueResult(false, null, 0L, message == null ? "Job rejected" : message);
        }
    }

    public record ErasureResult(
        boolean erased,
        @Nullable UUID entityUuid,
        @Nullable ResourceLocation entityType,
        boolean persistent,
        Optional<TimelineTombstoneSavedData.Tombstone> tombstone,
        String message
    ) {
        public ErasureResult {
            tombstone = tombstone == null ? Optional.empty() : tombstone;
        }

        private static LawCataclysmService.ErasureResult rejected(String message) {
            return new LawCataclysmService.ErasureResult(false, null, null, false, Optional.empty(), message == null ? "Timeline erasure rejected" : message);
        }
    }

    public record ExplosionResult(
        boolean executed,
        float power,
        float vanillaPower,
        String requestedInteraction,
        String actualInteraction,
        boolean blockInteractionDowngraded,
        double entityDamageScale,
        double knockbackScale,
        boolean stagedBlockJob,
        @Nullable UUID stagedJobId,
        String message
    ) {
        private static LawCataclysmService.ExplosionResult rejected(String message) {
            return new LawCataclysmService.ExplosionResult(
                false, 0.0F, 0.0F, "none", "none", false, 0.0, 0.0, false, null, message == null ? "Explosion rejected" : message
            );
        }
    }

    public record JobSnapshot(
        UUID jobId,
        UUID ownerUuid,
        UUID lawUuid,
        int lawRevision,
        ResourceLocation dimension,
        String shape,
        String operation,
        long candidateBlocks,
        long maxChangedBlocks,
        long visitedBlocks,
        long changedBlocks,
        long skippedUnloaded,
        long skippedProtected,
        long skippedBounds,
        boolean complete
    ) {
    }

    private enum Operation {
        DESTROY("destroy"),
        REPLACE("replace");

        private final String serializedName;

        Operation(String serializedName) {
            this.serializedName = serializedName;
        }

        private static LawCataclysmService.Operation parse(String value) {
            return switch (value) {
                case "destroy", "break", "erase" -> DESTROY;
                case "replace", "set" -> REPLACE;
                default -> throw new IllegalArgumentException("Unknown cataclysm operation: " + value);
            };
        }
    }

    private static final class RuntimeState {
        private final ArrayDeque<LawCataclysmService.BlockJob> jobs = new ArrayDeque<>();
        private final ArrayDeque<LawCataclysmService.JobSnapshot> completed = new ArrayDeque<>();
    }

    private enum Shape {
        SPHERE("sphere"),
        BOX("box"),
        CYLINDER("cylinder"),
        LINE("line"),
        CONNECTED("connected");

        private final String serializedName;

        Shape(String serializedName) {
            this.serializedName = serializedName;
        }

        private static LawCataclysmService.Shape parse(String value) {
            return switch (value) {
                case "sphere" -> SPHERE;
                case "box", "cube", "cuboid" -> BOX;
                case "cylinder", "column" -> CYLINDER;
                case "line" -> LINE;
                case "connected" -> CONNECTED;
                default -> throw new IllegalArgumentException("Unknown cataclysm shape: " + value);
            };
        }
    }

    public record TickResult(int visitedBlocks, int changedBlocks, int completedJobs, int remainingJobs) {
        private static final LawCataclysmService.TickResult EMPTY = new LawCataclysmService.TickResult(0, 0, 0, 0);
    }
}
