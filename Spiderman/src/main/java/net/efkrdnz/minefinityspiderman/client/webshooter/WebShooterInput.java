package net.efkrdnz.minefinityspiderman.client.webshooter;

import net.efkrdnz.minefinityspiderman.network.WebShooterFirePayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebShooterInput {
    private static boolean leftDown;
    private static boolean rightDown;

    private WebShooterInput() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteraction(InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.screen == null && WebShooterClientState.isLocalModeActive() && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(LeftClickBlock event) {
        if (event.getEntity().level().isClientSide && WebShooterClientState.isLocalModeActive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            leftDown = false;
            rightDown = false;
        } else {
            boolean accepting = minecraft.screen == null
                && minecraft.getOverlay() == null
                && minecraft.isWindowActive()
                && WebShooterClientState.isLocalModeActive();
            leftDown = track(WebShooterArm.LEFT, leftDown, accepting && minecraft.options.keyAttack.isDown());
            rightDown = track(WebShooterArm.RIGHT, rightDown, accepting && minecraft.options.keyUse.isDown());
        }
    }

    private static boolean track(WebShooterArm arm, boolean wasDown, boolean isDown) {
        if (isDown != wasDown) {
            PacketDistributor.sendToServer(new WebShooterFirePayload(arm, isDown ? WebShooterFirePayload.Phase.PRESS : WebShooterFirePayload.Phase.RELEASE));
        }

        return isDown;
    }
}
