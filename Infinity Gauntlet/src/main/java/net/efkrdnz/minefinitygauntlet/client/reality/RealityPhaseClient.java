package net.efkrdnz.minefinitygauntlet.client.reality;

import net.efkrdnz.minefinitygauntlet.ability.stone.RealityPhaseController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class RealityPhaseClient {
    private RealityPhaseClient() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            RealityPhaseController.tickClient(player);
        }
    }
}
