package net.efkrdnz.minefinitygauntlet.ability.fx;

import net.efkrdnz.minefinitygauntlet.network.AbilityFxNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class AbilityFx {
    private AbilityFx() {
    }

    public static void burst(ServerLevel level, Vec3 position, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        emitNear(level, 0, position, position, -1, -1, stoneId, profile, radius, intensity, duration, seed);
    }

    public static void beam(ServerLevel level, Vec3 start, Vec3 end, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        emitNear(level, 1, start, end, -1, -1, stoneId, profile, radius, intensity, duration, seed);
    }

    public static void area(ServerLevel level, Vec3 center, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        emitNear(level, 2, center, center, -1, -1, stoneId, profile, radius, intensity, duration, seed);
    }

    public static void ring(ServerLevel level, Vec3 center, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        emitNear(level, 5, center, center, -1, -1, stoneId, profile, radius, intensity, duration, seed);
    }

    public static void marker(ServerLevel level, Vec3 position, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        emitNear(level, 7, position, position, -1, -1, stoneId, profile, radius, intensity, duration, seed);
    }

    public static void attached(Entity entity, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        if (entity.level() instanceof ServerLevel level) {
            Vec3 var10 = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            emitTracking(level, entity, 3, var10, var10, entity.getId(), -1, stoneId, profile, radius, intensity, duration, seed);
        }
    }

    public static void trail(Entity entity, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        if (entity.level() instanceof ServerLevel level) {
            Vec3 var10 = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            emitTracking(level, entity, 6, var10, var10, entity.getId(), -1, stoneId, profile, radius, intensity, duration, seed);
        }
    }

    public static void tether(Entity source, Entity target, int stoneId, int profile, float radius, float intensity, int duration, long seed) {
        if (source.level() instanceof ServerLevel level && source.level() == target.level()) {
            Vec3 start = source.position().add(0.0, source.getBbHeight() * 0.5, 0.0);
            Vec3 end = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            emitTracking(level, source, 4, start, end, source.getId(), target.getId(), stoneId, profile, radius, intensity, duration, seed);
        }
    }

    private static void emitNear(
        ServerLevel level,
        int shape,
        Vec3 start,
        Vec3 end,
        int sourceId,
        int targetId,
        int stoneId,
        int profile,
        float radius,
        float intensity,
        int duration,
        long seed
    ) {
        if (level != null && valid(start) && valid(end)) {
            AbilityFxNetwork.sendNear(
                level, AbilityFxNetwork.message(shape, stoneId, profile, sourceId, targetId, start, end, radius, intensity, duration, seed)
            );
        }
    }

    private static void emitTracking(
        ServerLevel level,
        Entity trackingEntity,
        int shape,
        Vec3 start,
        Vec3 end,
        int sourceId,
        int targetId,
        int stoneId,
        int profile,
        float radius,
        float intensity,
        int duration,
        long seed
    ) {
        if (valid(start) && valid(end)) {
            AbilityFxNetwork.sendTracking(
                trackingEntity, AbilityFxNetwork.message(shape, stoneId, profile, sourceId, targetId, start, end, radius, intensity, duration, seed)
            );
        }
    }

    private static boolean valid(Vec3 position) {
        return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z);
    }

    public static final class Profile {
        public static final int ENERGY = 0;
        public static final int RIFT = 1;
        public static final int ENTROPY = 2;
        public static final int REALITY_WEAVE = 3;
        public static final int TEMPORAL = 4;
        public static final int SPIRIT = 5;
        public static final int PSIONIC = 6;
        public static final int CONVERGENCE = 7;
        public static final int FRACTURE = 8;
        public static final int GRID = 9;
        public static final int DISSOLVE = 10;
        public static final int SHIELD = 11;
        public static final int RESTORE = 12;
        public static final int DANGER = 13;
        public static final int VOID = 14;
        public static final int SCAN = 15;

        private Profile() {
        }
    }

    public static final class Stone {
        public static final int SPACE = 0;
        public static final int POWER = 1;
        public static final int REALITY = 2;
        public static final int TIME = 3;
        public static final int SOUL = 4;
        public static final int MIND = 5;
        public static final int INFINITY = 6;

        private Stone() {
        }
    }
}
