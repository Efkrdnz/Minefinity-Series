package net.efkrdnz.minefinitygauntlet.client.input;

import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.network.RealitySizeNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Pre;
import net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class RealitySizeInput {
    private static final int MAX_STEPS_PER_MESSAGE = 4;
    private static double accumulatedScroll;
    private static boolean capturing;

    private RealitySizeInput() {
    }

    @SubscribeEvent
    public static void onMouseScroll(MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (isAdjusting(minecraft)) {
            event.setCanceled(true);
            if (!capturing) {
                capturing = true;
                accumulatedScroll = 0.0;
            }

            accumulatedScroll = accumulatedScroll + event.getScrollDeltaY();
            int steps = (int)accumulatedScroll;
            if (steps != 0) {
                steps = Math.clamp(steps, -4, 4);
                accumulatedScroll -= steps;
                PacketDistributor.sendToServer(new RealitySizeNetwork.ScrollMessage(steps));
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(Pre event) {
        if (!isAdjusting(Minecraft.getInstance())) {
            capturing = false;
            accumulatedScroll = 0.0;
        }
    }

    private static boolean isAdjusting(Minecraft minecraft) {
        if (minecraft.player != null
            && minecraft.screen == null
            && minecraft.getOverlay() == null
            && minecraft.player.isUsingItem()
            && GauntletAccess.isGauntlet(minecraft.player.getUseItem())) {
            MinefinityGauntletModVariables.PlayerVariables variables = minecraft.player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            return Math.round(variables.SelectedStone) == 2L && Math.round(variables.SelectedPower) == 30L;
        } else {
            return false;
        }
    }
}
