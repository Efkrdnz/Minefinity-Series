package net.efkrdnz.minefinitygauntlet.law.runtime;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.law.UniversalLawAccess;
import net.efkrdnz.minefinitygauntlet.law.model.LawEntityMatcher;
import net.efkrdnz.minefinitygauntlet.law.model.LawEntityMatcherType;
import net.efkrdnz.minefinitygauntlet.law.model.LawExceptionPolicy;
import net.efkrdnz.minefinitygauntlet.law.model.LawOwnerExceptionMode;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LawEntityMatcherService {
    private LawEntityMatcherService() {
    }

    public static List<Entity> find(ServerLevel level, MinecraftServer server, Vec3 center, double radius, int limit, LawEntityMatcher matcher, UUID ownerId) {
        if (limit <= 0) {
            return List.of();
        } else if (matcher.type() == LawEntityMatcherType.PLAYER_UUID || matcher.type() == LawEntityMatcherType.ENTITY_UUID) {
            UUID id = parseUuid(matcher.value());
            Entity entity = id == null ? null : resolve(server, level, id);
            return entity != null && within(entity, center, radius) && matches(entity, matcher, ownerId) ? List.of(entity) : List.of();
        } else if (matcher.type() != LawEntityMatcherType.PLAYER_NAME) {
            AABB bounds = new AABB(center, center).inflate(Math.max(1.0, radius));
            return level.getEntities((Entity)null, bounds, entityx -> matches(entityx, matcher, ownerId))
                .stream()
                .sorted(Comparator.comparingDouble(entityx -> entityx.distanceToSqr(center)))
                .limit(limit)
                .toList();
        } else {
            ServerPlayer player = findOnlinePlayer(server, matcher.value());
            return player != null && within(player, center, radius) ? List.of(player) : List.of();
        }
    }

    public static boolean matches(Entity entity, LawEntityMatcher matcher, UUID ownerId) {
        String expected = normalized(matcher.value());

        return switch (matcher.type()) {
            case PLAYER_UUID -> entity instanceof ServerPlayer && uuidEquals(entity, expected);
            case PLAYER_NAME -> {
                if (entity instanceof ServerPlayer player && normalized(player.getGameProfile().getName()).equals(expected)) {
                    yield true;
                }

                yield false;
            }
            case ENTITY_UUID -> uuidEquals(entity, expected);
            case ENTITY_TYPE -> {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                ResourceLocation wanted = ResourceLocation.tryParse(expected);
                yield id != null && wanted != null && id.equals(wanted);
            }
            case ENTITY_TAG -> entity.getTags().stream().map(LawEntityMatcherService::normalized).anyMatch(expected::equals);
            case CUSTOM_NAME -> entity.hasCustomName() && normalized(entity.getCustomName().getString()).equals(expected);
            case TEAM -> entity.getTeam() != null && normalized(entity.getTeam().getName()).equals(expected);
            case OWNER -> entity.getUUID().equals(ownerId);
            case UNKNOWN -> false;
        };
    }

    public static boolean isExempt(UniversalLaw law, Entity entity, @Nullable ServerPlayer owner) {
        LawExceptionPolicy policy = law.exceptionPolicy();
        if (owner != null && entity.getUUID().equals(owner.getUUID())) {
            if (policy.ownerMode() == LawOwnerExceptionMode.WHILE_HOLDING_FULL_GAUNTLET && UniversalLawAccess.isHoldingFullGauntlet(owner)) {
                return true;
            }

            if (policy.ownerMode() == LawOwnerExceptionMode.WHILE_CARRYING_FULL_GAUNTLET && UniversalLawAccess.isCarryingFullGauntlet(owner)) {
                return true;
            }
        }

        if (policy.excludeAllFullGauntletHolders() && entity instanceof ServerPlayer player && UniversalLawAccess.isCarryingFullGauntlet(player)) {
            return true;
        } else {
            UUID ownerId = law.ownerUuid();

            for (LawEntityMatcher matcher : policy.exactMatchers()) {
                if (matches(entity, matcher, ownerId)) {
                    return true;
                }
            }

            return false;
        }
    }

    public static Optional<LawEntityMatcher> matcher(CompoundTag parameters) {
        if (!parameters.contains("matcher", 10)) {
            return Optional.empty();
        }

        CompoundTag tag = parameters.getCompound("matcher");
        String rawType = tag.getString("Type").trim().toUpperCase(Locale.ROOT);
        String value = tag.getString("Value").trim();
        if (rawType.isEmpty()) {
            return Optional.empty();
        }

        try {
            LawEntityMatcherType type = LawEntityMatcherType.valueOf(rawType);
            UUID matcherId = tag.hasUUID("MatcherId")
                ? tag.getUUID("MatcherId")
                : UUID.nameUUIDFromBytes((rawType + "\u0000" + value).getBytes(StandardCharsets.UTF_8));
            return Optional.of(new LawEntityMatcher(matcherId, type, value));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    public static List<Entity> union(List<Entity> base, List<Entity> additions, int limit) {
        Map<UUID, Entity> unique = new LinkedHashMap<>();
        base.forEach(entity -> unique.put(entity.getUUID(), entity));
        additions.forEach(entity -> unique.putIfAbsent(entity.getUUID(), entity));
        return new ArrayList<>(unique.values()).stream().limit(Math.max(1, limit)).toList();
    }

    public static List<Entity> subtract(List<Entity> base, LawEntityMatcher matcher, UUID ownerId) {
        return base.stream().filter(entity -> !matches(entity, matcher, ownerId)).toList();
    }

    public static List<Entity> filter(List<Entity> base, LawEntityMatcher matcher, UUID ownerId) {
        return base.stream().filter(entity -> matches(entity, matcher, ownerId)).toList();
    }

    @Nullable
    private static Entity resolve(MinecraftServer server, ServerLevel preferred, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            return player;
        }

        Entity local = preferred.getEntity(id);
        if (local != null) {
            return local;
        }

        for (ServerLevel level : server.getAllLevels()) {
            Entity candidate = level.getEntity(id);
            if (candidate != null) {
                return candidate;
            }
        }

        return null;
    }

    @Nullable
    private static ServerPlayer findOnlinePlayer(MinecraftServer server, String name) {
        String expected = normalized(name);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (normalized(player.getGameProfile().getName()).equals(expected)) {
                return player;
            }
        }

        return null;
    }

    private static boolean within(Entity entity, Vec3 center, double radius) {
        return radius <= 0.0 || entity.position().distanceToSqr(center) <= radius * radius;
    }

    private static boolean uuidEquals(Entity entity, String expected) {
        UUID id = parseUuid(expected);
        return id != null && entity.getUUID().equals(id);
    }

    @Nullable
    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
