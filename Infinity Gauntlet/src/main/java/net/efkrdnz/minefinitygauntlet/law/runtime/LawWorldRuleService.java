package net.efkrdnz.minefinitygauntlet.law.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.law.model.LawEntityMatcher;
import net.efkrdnz.minefinitygauntlet.law.model.LawNode;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawIds;
import net.efkrdnz.minefinitygauntlet.mixins.EntityGravityAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class LawWorldRuleService {
    private static final long LEASE_TICKS = 10L;
    private static final Map<MinecraftServer, LawWorldRuleService.RuntimeState> STATES = new WeakHashMap<>();

    private LawWorldRuleService() {
    }

    public static void beginTick(MinecraftServer server, long gameTime) {
        LawWorldRuleService.RuntimeState state = state(server);
        state.now = gameTime;
        state.offers.entrySet().removeIf(entry -> entry.getValue().expiresAt() < gameTime);
        if (gameTime % 200L == 0L) {
            state.managed.entrySet().removeIf(entry -> entry.getValue().lastSeen + 400L < gameTime);
        }
    }

    public static void offer(MinecraftServer server, ServerLevel level, UniversalLaw law, LawNode node) {
        if (UniversalLawIds.WORLD_RULES.contains(node.typeId())) {
            LawWorldRuleService.RuntimeState state = state(server);
            CompoundTag parameters = node.parameters();
            Optional<LawEntityMatcher> matcher = LawEntityMatcherService.matcher(parameters);
            LawWorldRuleService.RuleKey key = new LawWorldRuleService.RuleKey(law.id(), node.nodeId(), level.dimension());
            state.offers
                .put(key, new LawWorldRuleService.RuleOffer(node.typeId(), law, level.dimension(), parameters.copy(), matcher.orElse(null), state.now + 10L));
        }
    }

    public static void beforeEntityTick(Entity entity) {
        if (entity.level() instanceof ServerLevel level) {
            LawWorldRuleService.RuntimeState state = state(level.getServer());
            List<LawWorldRuleService.RuleOffer> rules = matching(state, level.dimension(), entity);
            Boolean collision = aggregateBoolean(rules, UniversalLawIds.LAW_RULE_COLLISION);
            LawWorldRuleService.ManagedEntity managed = state.managed.get(entity.getUUID());
            if (collision != null && !collision || managed != null) {
                if (managed == null) {
                    managed = new LawWorldRuleService.ManagedEntity(entity.getUUID(), entity.noPhysics, state.now);
                    state.managed.put(entity.getUUID(), managed);
                }

                managed.lastSeen = state.now;
                if (collision != null && !collision) {
                    entity.noPhysics = true;
                    managed.collisionOverridden = true;
                } else if (managed.collisionOverridden) {
                    entity.noPhysics = managed.originalNoPhysics;
                    managed.collisionOverridden = false;
                }

                if (!managed.collisionOverridden) {
                    state.managed.remove(entity.getUUID());
                }
            }
        }
    }

    public static void afterEntityTick(Entity entity) {
        if (entity.level() instanceof ServerLevel level && !entity.isNoGravity() && !entity.onGround() && !entity.isInWaterOrBubble() && !entity.isInLava()) {
            Double multiplier = gravityMultiplier(level, entity);
            if (multiplier != null && !(Math.abs(multiplier - 1.0) < 1.0E-6)) {
                double gravity = ((EntityGravityAccessor)entity).minefinity$getGravity();
                if (Double.isFinite(gravity) && gravity != 0.0) {
                    double adjustment = -gravity * (multiplier - 1.0);
                    Vec3 velocity = entity.getDeltaMovement();
                    entity.setDeltaMovement(velocity.x, velocity.y + adjustment, velocity.z);
                    entity.hurtMarked = true;
                }
            }
        }
    }

    @Nullable
    public static Double gravityMultiplier(ServerLevel level, Entity entity) {
        return aggregateGravity(matching(state(level.getServer()), level.dimension(), entity));
    }

    public static boolean allowsFallDamage(ServerLevel level, LivingEntity entity) {
        Boolean enabled = aggregateBoolean(matching(state(level.getServer()), level.dimension(), entity), UniversalLawIds.LAW_RULE_FALL_DAMAGE);
        return enabled == null || enabled;
    }

    public static boolean allowsMobGriefing(ServerLevel level, Entity entity) {
        Boolean enabled = aggregateBoolean(matching(state(level.getServer()), level.dimension(), entity), UniversalLawIds.LAW_RULE_MOB_GRIEFING);
        return enabled == null || enabled;
    }

    public static boolean allowsEntityAi(ServerLevel level, Entity entity) {
        Boolean enabled = aggregateBoolean(matching(state(level.getServer()), level.dimension(), entity), UniversalLawIds.LAW_RULE_ENTITY_AI);
        return enabled == null || enabled;
    }

    public static boolean allowsFluidFlow(Level level) {
        return worldBoolean(level, UniversalLawIds.LAW_RULE_FLUID_FLOW, true);
    }

    public static boolean allowsFireSpread(Level level) {
        return worldBoolean(level, UniversalLawIds.LAW_RULE_FIRE_SPREAD, true);
    }

    public static boolean allowsRedstone(Level level) {
        return worldBoolean(level, UniversalLawIds.LAW_RULE_REDSTONE, true);
    }

    public static boolean allowsExplosionBlocks(Level level) {
        return worldBoolean(level, UniversalLawIds.LAW_RULE_EXPLOSION_BLOCKS, true);
    }

    public static boolean allowsExplosionEntities(Level level) {
        return worldBoolean(level, UniversalLawIds.LAW_RULE_EXPLOSION_ENTITIES, true);
    }

    public static boolean allowsExplosionDamage(ServerLevel level, Entity entity) {
        Boolean enabled = aggregateBoolean(matching(state(level.getServer()), level.dimension(), entity), UniversalLawIds.LAW_RULE_EXPLOSION_ENTITIES);
        return enabled == null || enabled;
    }

    public static void clear(MinecraftServer server) {
        LawWorldRuleService.RuntimeState removed;
        synchronized (STATES) {
            removed = STATES.remove(server);
        }

        if (removed != null) {
            for (ServerLevel level : server.getAllLevels()) {
                for (LawWorldRuleService.ManagedEntity managed : removed.managed.values()) {
                    Entity entity = level.getEntity(managed.id);
                    if (entity != null) {
                        restore(entity, managed);
                    }
                }
            }
        }
    }

    private static boolean worldBoolean(Level level, ResourceLocation id, boolean fallback) {
        if (level instanceof ServerLevel serverLevel) {
            List<LawWorldRuleService.RuleOffer> rules = matching(state(serverLevel.getServer()), serverLevel.dimension(), null);
            Boolean enabled = aggregateBoolean(rules, id);
            return enabled == null ? fallback : enabled;
        } else {
            return fallback;
        }
    }

    private static List<LawWorldRuleService.RuleOffer> matching(LawWorldRuleService.RuntimeState state, ResourceKey<Level> dimension, @Nullable Entity entity) {
        List<LawWorldRuleService.RuleOffer> result = new ArrayList<>();

        for (LawWorldRuleService.RuleOffer offer : state.offers.values()) {
            if (offer.expiresAt() >= state.now && offer.dimension().equals(dimension)) {
                MinecraftServer server = entity == null ? null : entity.getServer();
                ServerPlayer owner = server == null ? null : server.getPlayerList().getPlayer(offer.law().ownerUuid());
                if ((entity == null || !LawEntityMatcherService.isExempt(offer.law(), entity, owner))
                    && (entity == null || offer.matcher() == null || LawEntityMatcherService.matches(entity, offer.matcher(), offer.law().ownerUuid()))) {
                    result.add(offer);
                }
            }
        }

        return result;
    }

    @Nullable
    private static Double aggregateGravity(List<LawWorldRuleService.RuleOffer> rules) {
        double product = 1.0;
        boolean present = false;

        for (LawWorldRuleService.RuleOffer rule : rules) {
            if (rule.type().equals(UniversalLawIds.LAW_RULE_GRAVITY)) {
                double multiplier = rule.parameters().contains("multiplier", 99) ? rule.parameters().getDouble("multiplier") : 1.0;
                if (Double.isFinite(multiplier)) {
                    product *= Mth.clamp(multiplier, -64.0, 64.0);
                    product = Mth.clamp(product, -64.0, 64.0);
                    present = true;
                }
            }
        }

        return present ? product : null;
    }

    @Nullable
    private static Boolean aggregateBoolean(List<LawWorldRuleService.RuleOffer> rules, ResourceLocation type) {
        Boolean result = null;

        for (LawWorldRuleService.RuleOffer rule : rules) {
            if (rule.type().equals(type)) {
                boolean enabled = !rule.parameters().contains("enabled") || rule.parameters().getBoolean("enabled");
                if (!enabled) {
                    return false;
                }

                result = true;
            }
        }

        return result;
    }

    private static void restore(Entity entity, LawWorldRuleService.ManagedEntity managed) {
        if (managed.collisionOverridden) {
            entity.noPhysics = managed.originalNoPhysics;
        }
    }

    private static LawWorldRuleService.RuntimeState state(MinecraftServer server) {
        synchronized (STATES) {
            return STATES.computeIfAbsent(server, ignored -> new LawWorldRuleService.RuntimeState());
        }
    }

    private static final class ManagedEntity {
        private final UUID id;
        private final boolean originalNoPhysics;
        private boolean collisionOverridden;
        private long lastSeen;

        private ManagedEntity(UUID id, boolean originalNoPhysics, long lastSeen) {
            this.id = id;
            this.originalNoPhysics = originalNoPhysics;
            this.lastSeen = lastSeen;
        }
    }

    private record RuleKey(UUID lawId, UUID nodeId, ResourceKey<Level> dimension) {
    }

    private record RuleOffer(
        ResourceLocation type, UniversalLaw law, ResourceKey<Level> dimension, CompoundTag parameters, @Nullable LawEntityMatcher matcher, long expiresAt
    ) {
    }

    private static final class RuntimeState {
        private final Map<LawWorldRuleService.RuleKey, LawWorldRuleService.RuleOffer> offers = new HashMap<>();
        private final Map<UUID, LawWorldRuleService.ManagedEntity> managed = new HashMap<>();
        private long now;
    }

    private static final class TagNumber {
        private static final int ANY_NUMERIC = 99;
    }
}
