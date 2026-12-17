package net.efkrdnz.minefinitygauntlet.ability;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class AbilityStateEvents {
    private AbilityStateEvents() {
    }

    @SubscribeEvent
    public static void onPlayerClone(Clone event) {
        AbilityState.copy(event.getOriginal(), event.getEntity());
    }
}
