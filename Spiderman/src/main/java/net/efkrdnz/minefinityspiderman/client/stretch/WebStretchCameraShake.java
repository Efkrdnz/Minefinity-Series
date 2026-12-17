package net.efkrdnz.minefinityspiderman.client.stretch;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebStretchCameraShake {
    private static final float MAX_PITCH_DEGREES = 0.55F;
    private static final float MAX_YAW_DEGREES = 0.45F;
    private static final float MAX_ROLL_DEGREES = 0.35F;
    private static final float RESPONSE = 0.18F;
    private static float intensity;
    private static float phase;

    private WebStretchCameraShake() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        if (Minecraft.getInstance().player == null) {
            intensity = 0.0F;
            phase = 0.0F;
        } else {
            intensity = Mth.lerp(0.18F, intensity, WebStretchClientState.localShake());
            if (intensity < 0.002F) {
                intensity = 0.0F;
            }

            phase++;
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ComputeCameraAngles event) {
        if (!(intensity <= 0.0F)) {
            float time = phase + (float)event.getPartialTick();
            float pitch = Mth.sin(time * 1.7F) * 0.55F * intensity;
            float yaw = Mth.sin(time * 2.3F + 1.1F) * 0.45F * intensity;
            float roll = Mth.sin(time * 1.3F + 2.7F) * 0.35F * intensity;
            event.setPitch(event.getPitch() + pitch);
            event.setYaw(event.getYaw() + yaw);
            event.setRoll(event.getRoll() + roll);
        }
    }
}
