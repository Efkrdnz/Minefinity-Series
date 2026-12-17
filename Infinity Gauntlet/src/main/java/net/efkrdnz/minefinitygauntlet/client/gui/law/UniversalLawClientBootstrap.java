package net.efkrdnz.minefinitygauntlet.client.gui.law;

import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.client.gui.GuiSyncClientHandler;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class UniversalLawClientBootstrap {
    private UniversalLawClientBootstrap() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        MinefinityGauntletMod.bindGuiSyncClientHandler(GuiSyncClientHandler::handle);
        UniversalLawNetwork.bindClientResponseHandler(UniversalLawClientState::handle);
        NeoForge.EVENT_BUS.addListener(UniversalLawClientBootstrap::onLogout);
    }

    private static void onLogout(LoggingOut event) {
        UniversalLawExternalEditor.stop();
    }
}
