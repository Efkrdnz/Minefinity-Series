package net.efkrdnz.minefinityspiderman.client.sense;

import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry;
import net.efkrdnz.minefinity.api.client.MinefinityClientGlowRegistry.Highlight;
import net.efkrdnz.minefinityspiderman.network.SpiderSensePayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class SpiderSenseClientState {
    private static final ResourceLocation SOURCE_ID = ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "spider_sense");
    private static final int PRIORITY = 100;
    private static final int LIFETIME_TICKS = 30;

    private SpiderSenseClientState() {
    }

    public static void accept(SpiderSensePayload payload) {
        if (payload.threats().isEmpty()) {
            MinefinityClientGlowRegistry.clear(SOURCE_ID);
        } else {
            List<Highlight> highlights = new ArrayList<>(payload.threats().size());

            for (SpiderSensePayload.Threat threat : payload.threats()) {
                highlights.add(new Highlight(threat.entityId(), threat.level().color()));
            }

            MinefinityClientGlowRegistry.replace(SOURCE_ID, 100, 30, highlights);
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        MinefinityClientGlowRegistry.clear(SOURCE_ID);
    }
}
