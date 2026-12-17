package net.efkrdnz.minefinitygauntlet.law.event;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawIds;
import net.efkrdnz.minefinitygauntlet.law.runtime.LawEventContext;
import net.efkrdnz.minefinitygauntlet.law.runtime.LawWorldRuleService;
import net.efkrdnz.minefinitygauntlet.law.runtime.UniversalLawEngine;
import net.efkrdnz.minefinitygauntlet.law.runtime.cataclysm.LawCataclysmService;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent.Detonate;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent.Pre;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class LawEventBridge {
    private static final int MAX_PENDING_CONFIRMATIONS = 2048;
    private static final Map<MinecraftServer, ArrayDeque<LawEventBridge.PendingConfirmation>> PENDING = new WeakHashMap<>();
    private static final ThreadLocal<Set<UUID>> GAUNTLET_REENTRY = ThreadLocal.withInitial(HashSet::new);

    private LawEventBridge() {
    }

    public static void fireGauntletUse(ServerPlayer player) {
        Set<UUID> active = GAUNTLET_REENTRY.get();
        if (active.add(player.getUUID())) {
            try {
                fire(
                    LawEventContext.of(
                        player.serverLevel(), UniversalLawIds.GAUNTLET_USE, player, player, null, player.position(), player.blockPosition(), 0.0F
                    )
                );
            } finally {
                active.remove(player.getUUID());
                if (active.isEmpty()) {
                    GAUNTLET_REENTRY.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(Post event) {
        if (!(event.getNewDamage() <= 0.0F) && event.getEntity().level() instanceof ServerLevel level) {
            LivingEntity var6 = event.getEntity();
            Entity attacker = event.getSource().getEntity();
            Vec3 position = var6.position();
            BlockPos blockPos = var6.blockPosition();
            if (var6 instanceof ServerPlayer) {
                fire(LawEventContext.of(level, UniversalLawIds.PLAYER_HURT, attacker, var6, attacker, position, blockPos, event.getNewDamage()));
            }

            if (attacker instanceof ServerPlayer) {
                fire(LawEventContext.of(level, UniversalLawIds.PLAYER_DEALS_DAMAGE, attacker, var6, attacker, position, blockPos, event.getNewDamage()));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityTickPre(Pre event) {
        if (event.getEntity().level() instanceof ServerLevel) {
            LawWorldRuleService.beforeEntityTick(event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityTickPost(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity().level() instanceof ServerLevel) {
            LawWorldRuleService.afterEntityTick(event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level && !LawWorldRuleService.allowsFallDamage(level, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMobGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level && !LawWorldRuleService.allowsMobGriefing(level, event.getEntity())) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosionDetonate(Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            if (!LawWorldRuleService.allowsExplosionBlocks(level)) {
                event.getAffectedBlocks().clear();
            }

            event.getAffectedEntities().removeIf(entity -> !LawWorldRuleService.allowsExplosionDamage(level, entity));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity().level() instanceof ServerLevel level) {
            LivingEntity var5 = event.getEntity();
            Entity attacker = event.getSource().getEntity();
            LawEventContext death = LawEventContext.of(
                level, UniversalLawIds.ENTITY_DEATH, attacker, var5, attacker, var5.position(), var5.blockPosition(), 0.0F
            );
            fire(death);
            if (attacker != null) {
                fire(LawEventContext.of(level, UniversalLawIds.ENTITY_KILLED, attacker, var5, attacker, death.position(), death.blockPos(), 0.0F));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (UniversalLawEngine.suppressesErasureDrops(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            fire(LawEventContext.of(level, UniversalLawIds.DIMENSION_CHANGE, player, player, null, player.position(), player.blockPosition(), 0.0F));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UniversalLawEngine.enforcePlayerTimeline(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BreakEvent event) {
        if (!event.isCanceled()
            && event.getLevel() instanceof ServerLevel level
            && event.getPlayer() instanceof ServerPlayer player
            && player.serverLevel() == level) {
            enqueue(
                level.getServer(),
                new LawEventBridge.PendingBreak(level.dimension(), player.getUUID(), event.getPos().immutable(), event.getState(), nextTick(level.getServer()))
            );
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockPlace(EntityPlaceEvent event) {
        if (!event.isCanceled()
            && event.getLevel() instanceof ServerLevel level
            && event.getEntity() instanceof ServerPlayer player
            && player.serverLevel() == level) {
            enqueue(
                level.getServer(),
                new LawEventBridge.PendingPlace(
                    level.dimension(), player.getUUID(), event.getPos().immutable(), event.getPlacedBlock(), nextTick(level.getServer())
                )
            );
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level) {
            if (LawCataclysmService.enforceTombstone(event.getEntity())) {
                event.setCanceled(true);
            } else if (!event.loadedFromDisk() && event.getEntity() instanceof LivingEntity entity && !(entity instanceof ServerPlayer)) {
                enqueue(
                    level.getServer(),
                    new LawEventBridge.PendingJoin(
                        level.dimension(), entity.getUUID(), entity.getType(), entity.position(), entity.blockPosition(), nextTick(level.getServer())
                    )
                );
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        confirmPending(server);
        UniversalLawEngine.tick(server);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        UniversalLawNetwork.initializeServer(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        synchronized (PENDING) {
            PENDING.remove(event.getServer());
        }

        UniversalLawEngine.clear(event.getServer());
        LawWorldRuleService.clear(event.getServer());
        LawCataclysmService.clear(event.getServer());
        UniversalLawNetwork.clearServerState(event.getServer());
    }

    private static long nextTick(MinecraftServer server) {
        return server.getTickCount() + 1L;
    }

    private static void enqueue(MinecraftServer server, LawEventBridge.PendingConfirmation confirmation) {
        synchronized (PENDING) {
            ArrayDeque<LawEventBridge.PendingConfirmation> queue = PENDING.computeIfAbsent(server, ignored -> new ArrayDeque<>());
            if (queue.size() < 2048) {
                queue.addLast(confirmation);
            }
        }
    }

    private static void confirmPending(MinecraftServer server) {
        List<LawEventBridge.PendingConfirmation> ready = new ArrayList<>();
        synchronized (PENDING) {
            ArrayDeque<LawEventBridge.PendingConfirmation> queue = PENDING.get(server);
            if (queue == null) {
                return;
            }

            int pendingCount = queue.size();
            long currentTick = server.getTickCount();

            for (int index = 0; index < pendingCount; index++) {
                LawEventBridge.PendingConfirmation confirmation = queue.removeFirst();
                if (confirmation.readyTick() <= currentTick) {
                    ready.add(confirmation);
                } else {
                    queue.addLast(confirmation);
                }
            }

            if (queue.isEmpty()) {
                PENDING.remove(server);
            }
        }

        for (LawEventBridge.PendingConfirmation confirmation : ready) {
            try {
                confirmation.confirm(server);
            } catch (RuntimeException exception) {
                MinefinityGauntletMod.LOGGER.error("Failed to confirm a deferred Universal Law event", exception);
            }
        }
    }

    private static void fire(LawEventContext context) {
        try {
            UniversalLawEngine.fire(context);
        } catch (RuntimeException exception) {
            MinefinityGauntletMod.LOGGER.error("Failed to dispatch Universal Law trigger {}", context.triggerType(), exception);
        }
    }

    private record PendingBreak(ResourceKey<Level> dimension, UUID playerId, BlockPos pos, BlockState previousState, long readyTick)
        implements LawEventBridge.PendingConfirmation {
        @Override
        public void confirm(MinecraftServer server) {
            ServerLevel level = server.getLevel(this.dimension);
            ServerPlayer player = server.getPlayerList().getPlayer(this.playerId);
            if (level != null
                && player != null
                && player.serverLevel() == level
                && level.hasChunkAt(this.pos)
                && !level.getBlockState(this.pos).is(this.previousState.getBlock())) {
                LawEventBridge.fire(LawEventContext.of(level, UniversalLawIds.BLOCK_BREAK, player, null, null, Vec3.atCenterOf(this.pos), this.pos, 0.0F));
            }
        }
    }

    private interface PendingConfirmation {
        long readyTick();

        void confirm(MinecraftServer var1);
    }

    private record PendingJoin(ResourceKey<Level> dimension, UUID entityId, EntityType<?> expectedType, Vec3 position, BlockPos blockPos, long readyTick)
        implements LawEventBridge.PendingConfirmation {
        @Override
        public void confirm(MinecraftServer server) {
            ServerLevel level = server.getLevel(this.dimension);
            if ((level == null ? null : level.getEntity(this.entityId)) instanceof LivingEntity living
                && living.isAlive()
                && living.getType() == this.expectedType) {
                LawEventBridge.fire(LawEventContext.of(level, UniversalLawIds.ENTITY_SPAWN, null, living, null, this.position, this.blockPos, 0.0F));
            }
        }
    }

    private record PendingPlace(ResourceKey<Level> dimension, UUID playerId, BlockPos pos, BlockState placedState, long readyTick)
        implements LawEventBridge.PendingConfirmation {
        @Override
        public void confirm(MinecraftServer server) {
            ServerLevel level = server.getLevel(this.dimension);
            ServerPlayer player = server.getPlayerList().getPlayer(this.playerId);
            if (level != null
                && player != null
                && player.serverLevel() == level
                && level.hasChunkAt(this.pos)
                && level.getBlockState(this.pos).is(this.placedState.getBlock())) {
                LawEventBridge.fire(LawEventContext.of(level, UniversalLawIds.BLOCK_PLACE, player, null, null, Vec3.atCenterOf(this.pos), this.pos, 0.0F));
            }
        }
    }
}
