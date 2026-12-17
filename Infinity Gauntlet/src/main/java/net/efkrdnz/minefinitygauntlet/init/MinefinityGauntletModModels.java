package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.client.model.Modelbeam1;
import net.efkrdnz.minefinitygauntlet.client.model.Modelfakeblockentity;
import net.efkrdnz.minefinitygauntlet.client.model.Modelinv;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions;

@EventBusSubscriber(bus = Bus.MOD, value = Dist.CLIENT)
public class MinefinityGauntletModModels {
    @SubscribeEvent
    public static void registerLayerDefinitions(RegisterLayerDefinitions event) {
        event.registerLayerDefinition(Modelbeam1.LAYER_LOCATION, Modelbeam1::createBodyLayer);
        event.registerLayerDefinition(Modelinv.LAYER_LOCATION, Modelinv::createBodyLayer);
        event.registerLayerDefinition(Modelfakeblockentity.LAYER_LOCATION, Modelfakeblockentity::createBodyLayer);
    }
}
