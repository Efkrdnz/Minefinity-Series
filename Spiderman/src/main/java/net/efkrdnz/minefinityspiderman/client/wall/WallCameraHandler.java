package net.efkrdnz.minefinityspiderman.client.wall;

import net.efkrdnz.minefinityspiderman.client.spin.WebSpinClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WallCameraHandler {
    private static final float MAX_ROLL_DEGREES = 80.0F;
    private static final float RESPONSE = 0.14F;
    private static float roll;
    private static float prevRoll;

    private WallCameraHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            roll = 0.0F;
            prevRoll = 0.0F;
        } else {
            prevRoll = roll;
            WallAnimationState.Anim anim = WallAnimationState.of(minecraft.player);
            float target = anim == null ? 0.0F : anim.runAlong(1.0F) * anim.side(1.0F) * 80.0F;
            roll = Mth.lerp(0.14F, roll, target);
            if (Math.abs(roll) < 0.05F) {
                roll = 0.0F;
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ComputeCameraAngles event) {
        if (roll != 0.0F || prevRoll != 0.0F) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || !WebSpinClientState.isSpinning(minecraft.player)) {
                float partialTick = (float)event.getPartialTick();
                event.setRoll(event.getRoll() + Mth.lerp(partialTick, prevRoll, roll));
            }
        }
    }
}
