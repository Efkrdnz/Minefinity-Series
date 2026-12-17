package net.efkrdnz.minefinityspiderman.client.zip;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.network.WebZipPayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.wall.WallMoveSnapshot;
import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.efkrdnz.minefinityspiderman.zip.WebZipPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebZipClientState {
    private static final Map<Integer, WebZipPhase> PHASES = new HashMap<>();

    private WebZipClientState() {
    }

    public static void accept(WebZipPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            if (payload.phase() == WebZipPhase.NONE) {
                PHASES.remove(payload.playerId());
            } else {
                PHASES.put(payload.playerId(), payload.phase());
            }

            if (minecraft.level.getEntity(payload.playerId()) instanceof Player player) {
                applyPose(player, payload.phase(), payload.face());
            }
        }
    }

    private static void applyPose(Player player, WebZipPhase phase, Direction face) {
        WallMoveSnapshot snapshot = player.getData(SpidermanAttachments.WALL_MOVE.get());
        if (phase == WebZipPhase.LATCH && face != null) {
            if (face == Direction.DOWN) {
                snapshot.setState(WallMoveState.CEILING, null);
            } else if (face.getAxis().isHorizontal()) {
                snapshot.setState(WallMoveState.CLING, face.getOpposite());
            }
        } else if (phase != WebZipPhase.LATCH) {
            snapshot.setState(WallMoveState.NONE, null);
        }
    }

    public static boolean isActive(Player player) {
        return player != null && PHASES.getOrDefault(player.getId(), WebZipPhase.NONE).isActive();
    }

    public static boolean isLocalActive() {
        return isActive(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        PHASES.clear();
    }
}
