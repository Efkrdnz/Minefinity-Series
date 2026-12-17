package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class MindAbilityEvents {
    private MindAbilityEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MindAbilities.tickPersistent(player);
        }
    }

    @SubscribeEvent
    public static void onDamage(Pre event) {
        if (event.getNewDamage() > 0.0F && event.getEntity() instanceof ServerPlayer player) {
            MindAbilities.endRemoteView(player);
        }
    }

    @SubscribeEvent
    public static void onTargetChange(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            long var8 = mob.level().getGameTime();
            CompoundTag state = mob.getPersistentData();
            if (state.getBoolean("MinefinityMindAnnihilated")) {
                mob.setNoAi(true);
                event.setNewAboutToBeSetTarget(null);
            } else if (state.getLong("MinefinityMindBrokenUntil") <= var8
                && state.getLong("MinefinityConfusedUntil") <= var8
                && state.getLong("MinefinityPacifiedUntil") <= var8
                && state.getLong("MinefinityPossessedUntil") <= var8) {
                state.remove("MinefinityMindBrokenUntil");
                state.remove("MinefinityConfusedUntil");
                if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer target
                    && GauntletStones.hasCarriedStone(target, 5)
                    && AbilityState.data(target).getLong("MindWardUntil") > var8) {
                    event.setNewAboutToBeSetTarget(null);
                } else if (state.getLong("MinefinityRedirectUntil") > var8 && state.hasUUID("MinefinityRedirectTarget")) {
                    if ((mob.level() instanceof ServerLevel level ? level.getEntity(state.getUUID("MinefinityRedirectTarget")) : null) instanceof LivingEntity living
                        && living.isAlive()) {
                        event.setNewAboutToBeSetTarget(living);
                    }
                } else {
                    state.remove("MinefinityRedirectUntil");
                    state.remove("MinefinityRedirectTarget");
                }
            } else {
                event.setNewAboutToBeSetTarget(null);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && mob.getPersistentData().getBoolean("MinefinityMindAnnihilated")) {
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.setNoAi(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MindAbilities.endRemoteView(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MindAbilities.endRemoteView(player);
        }
    }
}
