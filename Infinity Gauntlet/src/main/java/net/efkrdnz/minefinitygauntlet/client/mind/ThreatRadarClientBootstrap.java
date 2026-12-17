package net.efkrdnz.minefinitygauntlet.client.mind;

import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry;
import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry.Highlight;
import net.efkrdnz.minefinitygauntlet.network.ThreatRadarNetwork;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class ThreatRadarClientBootstrap {
    private static final ResourceLocation GLOW_SOURCE = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "threat_radar");
    private static final int GLOW_PRIORITY = 100;

    private ThreatRadarClientBootstrap() {
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        ThreatRadarNetwork.bindClientHandler(ThreatRadarClientBootstrap::accept);
    }

    private static void accept(ThreatRadarNetwork.Message message) {
        if (!message.enabled()) {
            MinefinityClientGlowRegistry.clear(GLOW_SOURCE);
        } else {
            MinefinityClientGlowRegistry.replace(
                GLOW_SOURCE,
                100,
                message.lifetimeTicks(),
                message.highlights().stream().map(highlight -> new Highlight(highlight.entityId(), highlight.color())).toList()
            );
        }
    }
}
