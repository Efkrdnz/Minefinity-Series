package net.efkrdnz.minefinityironman.suit;

import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_ironman")
public final class SuitRuntimeEvents {
    private SuitRuntimeEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SuitController.tickServer(player);
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && IronManSuitAccess.hasChestplate(player) && !event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)
            )
         {
            SuitState state = SuitStateManager.get(player);
            float amount = event.getAmount();
            if (state.impactDampeners() && IronManSuitAccess.meets(player, 15) && event.getSource().is(DamageTypeTags.IS_FALL)) {
                amount *= 0.2F;
            }

            boolean manualBrace = state.braceMode() && IronManSuitAccess.meets(player, 13);
            boolean automaticBrace = state.autoBrace() && IronManSuitAccess.meets(player, 5);
            if (manualBrace) {
                amount *= 0.6F;
                state.addReactorLoad(Math.min(8.0F, event.getAmount() * 0.35F));
            } else if (automaticBrace && (event.getAmount() >= 8.0F || event.getSource().is(DamageTypeTags.IS_EXPLOSION))) {
                amount *= 0.8F;
                state.addReactorLoad(Math.min(6.0F, event.getAmount() * 0.25F));
            }

            event.setAmount(amount);
        }
    }

    @SubscribeEvent
    public static void onClone(Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original) {
            SuitState state = SuitStateManager.getIfPresent(original);
            if (state != null) {
                SuitAutopilot.forget(original, state);
                SuitStateManager.save(original, state);
            }
        }

        SuitStateManager.copy(event.getOriginal(), event.getEntity());
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SuitController.sync(player, SuitStateManager.get(player), true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SuitState state = SuitStateManager.getIfPresent(player);
            if (state != null) {
                SuitController.shutdown(player, state);
                SuitStateManager.save(player, state);
            }

            SuitStateManager.forget(player);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer wearer) {
            SuitController.syncTo(wearer, tracker);
        }
    }
}
