package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.runtime.TimeInfinityRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class TimeInfinityAbilityEvents {
    private TimeInfinityAbilityEvents() {
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TimeInfinityRuntime.clearPlayer(player);
            InfinityAbilities.clearRuntime(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TimeInfinityRuntime.restoreProjectiles(player);
            InfinityAbilities.clearRuntime(player);
        }
    }
}
