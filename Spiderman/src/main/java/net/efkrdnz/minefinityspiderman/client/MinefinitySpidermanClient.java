package net.efkrdnz.minefinityspiderman.client;

import net.efkrdnz.minefinityspiderman.client.entity.SpidermanEntityRenderers;
import net.efkrdnz.minefinityspiderman.client.suit.SpidermanSuitSkinReload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = "minefinity_spiderman", dist = Dist.CLIENT)
public final class MinefinitySpidermanClient {
    public MinefinitySpidermanClient(IEventBus modEventBus) {
        modEventBus.addListener(SpidermanEntityRenderers::registerRenderers);
        modEventBus.addListener(SpidermanEntityRenderers::addLayers);
        modEventBus.addListener(SpidermanSuitSkinReload::registerReloadListener);
        modEventBus.addListener(SpidermanKeyMappings::registerKeyMappings);
    }
}
