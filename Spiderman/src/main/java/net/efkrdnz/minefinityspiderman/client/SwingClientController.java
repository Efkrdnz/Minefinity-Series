package net.efkrdnz.minefinityspiderman.client;

import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityspiderman.network.WebSwingPayload;
import net.efkrdnz.minefinityspiderman.server.WebShooterAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class SwingClientController {
    private static boolean jumpWasDown;

    private SwingClientController() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            reset();
        } else {
            boolean swingKeyDown = MinefinityKeyMappings.SUIT_ABILITY_3.isDown();
            boolean jumpDown = minecraft.options.keyJump.isDown();
            boolean canControl = minecraft.screen == null && WebShooterAccess.canSwing(player);
            if (canControl && swingKeyDown && WebStrandRenderer.isLocalSwingActive() && jumpDown && !jumpWasDown) {
                PacketDistributor.sendToServer(new WebSwingPayload(WebSwingPayload.Action.BURST));
            }

            jumpWasDown = jumpDown;
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        reset();
    }

    public static boolean shouldShowAimCrosshair() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return player != null
            && minecraft.screen == null
            && WebShooterAccess.canSwing(player)
            && (MinefinityKeyMappings.SUIT_ABILITY_3.isDown() || WebStrandRenderer.isLocalSwingActive());
    }

    public static boolean isSwingActive() {
        return WebStrandRenderer.isLocalSwingActive();
    }

    private static void reset() {
        jumpWasDown = false;
    }
}
