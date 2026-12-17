package net.efkrdnz.minefinityspiderman.client.stretch;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.network.WebStretchPayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebStretchClientState {
    private static final double MAX_STRETCH = 20.0;
    private static final float SHAKE_THRESHOLD = 0.45F;
    private static final Map<Long, WebStretchClientState.Anchor> ANCHORS = new HashMap<>();

    private WebStretchClientState() {
    }

    public static void accept(WebStretchPayload payload) {
        long key = key(payload.playerId(), payload.arm());
        if (!payload.active()) {
            ANCHORS.remove(key);
        } else {
            ANCHORS.put(key, new WebStretchClientState.Anchor(new Vec3(payload.anchorX(), payload.anchorY(), payload.anchorZ()), payload.restLength()));
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        ANCHORS.clear();
    }

    public static boolean isEmpty() {
        return ANCHORS.isEmpty();
    }

    public static Vec3 anchor(Player player, WebShooterArm arm) {
        WebStretchClientState.Anchor anchor = ANCHORS.get(key(player.getId(), arm));
        return anchor == null ? null : anchor.point;
    }

    public static double stretch(Player player, WebShooterArm arm) {
        WebStretchClientState.Anchor anchor = ANCHORS.get(key(player.getId(), arm));
        return anchor == null ? 0.0 : Math.max(0.0, player.position().distanceTo(anchor.point) - anchor.restLength);
    }

    public static float localShake() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !ANCHORS.isEmpty()) {
            double worst = 0.0;

            for (WebShooterArm arm : WebShooterArm.values()) {
                worst = Math.max(worst, stretch(player, arm));
            }

            float ratio = (float)Mth.clamp(worst / 20.0, 0.0, 1.0);
            return ratio <= 0.45F ? 0.0F : (ratio - 0.45F) / 0.55F;
        } else {
            return 0.0F;
        }
    }

    private static long key(int playerId, WebShooterArm arm) {
        return (long)playerId << 1 | arm.wireId();
    }

    private record Anchor(Vec3 point, double restLength) {
    }
}
