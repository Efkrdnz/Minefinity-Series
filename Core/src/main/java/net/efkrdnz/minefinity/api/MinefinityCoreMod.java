package net.efkrdnz.minefinity.api;

import net.efkrdnz.minefinity.api.creative.MinefinityCreativeTabs;
import net.efkrdnz.minefinity.api.network.MinefinityInputNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("minefinity_core")
public final class MinefinityCoreMod {
    public static final String MOD_ID = "minefinity_core";
    public static final String PROTOCOL_VERSION = "1";

    public MinefinityCoreMod(IEventBus modEventBus) {
        MinefinityCreativeTabs.REGISTRY.register(modEventBus);
        modEventBus.addListener(MinefinityInputNetwork::registerPayloads);
    }
}
