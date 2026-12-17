package net.efkrdnz.minefinitygauntlet.client;

import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class GauntletStoneColors {
    private GauntletStoneColors() {
    }

    @SubscribeEvent
    public static void registerItemColors(Item event) {
        event.register(
            (stack, tintIndex) -> tintIndex >= 0 && tintIndex < 6 && !GauntletStones.hasStone(stack, tintIndex) ? 16777215 : -1,
            MinefinityGauntletModItems.INFINITY_GAUNTLET.get()
        );
    }
}
