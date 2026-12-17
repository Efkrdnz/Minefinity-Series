package net.efkrdnz.minefinityspiderman.client.spin;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.network.WebSpinPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebSpinClientState {
    private static final float TOTAL_SPIN_DEGREES = 720.0F;
    private static final float ALIGN_IN = 0.18F;
    private static final float ALIGN_OUT = 0.78F;
    private static final Map<Integer, WebSpinClientState.Spin> SPINS = new HashMap<>();
    private static int clientTick;

    private WebSpinClientState() {
    }

    public static void accept(WebSpinPayload payload) {
        if (payload.durationTicks() > 0) {
            SPINS.put(payload.playerId(), new WebSpinClientState.Spin(clientTick, payload.durationTicks()));
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        if (Minecraft.getInstance().level == null) {
            clear();
        } else {
            clientTick++;
            SPINS.values().removeIf(spin -> clientTick - spin.startTick > spin.durationTicks);
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        clear();
    }

    public static boolean isSpinning(Player player) {
        return player != null && SPINS.containsKey(player.getId());
    }

    public static float progress(Player player, float partialTick) {
        WebSpinClientState.Spin spin = player == null ? null : SPINS.get(player.getId());
        if (spin == null) {
            return -1.0F;
        }

        float elapsed = clientTick - spin.startTick + Mth.clamp(partialTick, 0.0F, 1.0F);
        return Mth.clamp(elapsed / spin.durationTicks, 0.0F, 1.0F);
    }

    public static float spinDegrees(float progress) {
        float eased = progress * progress * (3.0F - 2.0F * progress);
        return eased * 720.0F;
    }

    public static float alignDegrees(Player player, float progress) {
        Vec3 velocity = player.getDeltaMovement();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontal < 1.0E-4 && Math.abs(velocity.y) < 1.0E-4) {
            return 0.0F;
        }

        float toTravel = (float)(-(Math.atan2(horizontal, velocity.y) * (180.0F / (float)Math.PI)));
        return toTravel * blend(progress);
    }

    private static float blend(float progress) {
        if (progress < 0.18F) {
            return progress / 0.18F;
        } else {
            return progress > 0.78F ? Math.max(0.0F, (1.0F - progress) / 0.22000003F) : 1.0F;
        }
    }

    private static void clear() {
        SPINS.clear();
        clientTick = 0;
    }

    private record Spin(int startTick, int durationTicks) {
    }
}
