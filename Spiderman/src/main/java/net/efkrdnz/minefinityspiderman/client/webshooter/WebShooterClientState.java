package net.efkrdnz.minefinityspiderman.client.webshooter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityspiderman.network.WebShooterFireEffectPayload;
import net.efkrdnz.minefinityspiderman.network.WebShooterStatePayload;
import net.efkrdnz.minefinityspiderman.server.WebShooterAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebShooterClientState {
    private static final int RECOIL_TICKS = 7;
    private static final float WEIGHT_STEP = 0.34F;
    private static final Set<Integer> REMOTE_ACTIVE = new HashSet<>();
    private static final Map<Integer, Float> POSE_WEIGHTS = new HashMap<>();
    private static final Map<Long, Integer> FIRE_TICKS = new HashMap<>();
    private static WebLoadout loadout = WebLoadout.EMPTY;
    private static boolean localActive;
    private static int clientTick;

    private WebShooterClientState() {
    }

    public static void accept(WebShooterStatePayload payload) {
        if (payload.active()) {
            REMOTE_ACTIVE.add(payload.playerId());
        } else {
            REMOTE_ACTIVE.remove(payload.playerId());
        }
    }

    public static void accept(WebShooterFireEffectPayload payload) {
        FIRE_TICKS.put(fireKey(payload.playerId(), payload.arm()), clientTick);
    }

    public static void setLoadout(WebLoadout updated) {
        loadout = updated == null ? WebLoadout.EMPTY : updated;
    }

    public static WebLoadout loadout() {
        return loadout;
    }

    public static boolean isModeActive(Player player) {
        if (player == null) {
            return false;
        }

        LocalPlayer local = Minecraft.getInstance().player;
        return local != null && player.getId() == local.getId() ? localActive : REMOTE_ACTIVE.contains(player.getId());
    }

    public static boolean isLocalModeActive() {
        return localActive;
    }

    public static float poseWeight(Player player) {
        return player == null ? 0.0F : POSE_WEIGHTS.getOrDefault(player.getId(), 0.0F);
    }

    public static float armRecoil(Player player, WebShooterArm arm, float partialTick) {
        if (player == null) {
            return 0.0F;
        } else {
            Integer firedAt = FIRE_TICKS.get(fireKey(player.getId(), arm));
            if (firedAt == null) {
                return 0.0F;
            } else {
                float elapsed = clientTick - firedAt + Mth.clamp(partialTick, 0.0F, 1.0F);
                if (!(elapsed < 0.0F) && !(elapsed >= 7.0F)) {
                    float progress = elapsed / 7.0F;
                    return Mth.sin((1.0F - progress) * (float) Math.PI * 0.5F) * (1.0F - progress * 0.35F);
                } else {
                    return 0.0F;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != null && minecraft.level != null) {
            clientTick++;
            localActive = minecraft.screen == null && MinefinityKeyMappings.SUIT_ABILITY_2.isDown() && WebShooterAccess.canUseShooters(player);
            updatePoseWeights(player);
            FIRE_TICKS.values().removeIf(firedAt -> clientTick - firedAt > 7);
        } else {
            clear();
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        clear();
    }

    private static void updatePoseWeights(LocalPlayer localPlayer) {
        int localId = localPlayer.getId();
        if (localActive) {
            POSE_WEIGHTS.putIfAbsent(localId, 0.0F);
        }

        for (Integer playerId : REMOTE_ACTIVE) {
            POSE_WEIGHTS.putIfAbsent(playerId, 0.0F);
        }

        POSE_WEIGHTS.entrySet().removeIf(entry -> {
            int playerIdx = entry.getKey();
            boolean active = playerIdx == localId ? localActive : REMOTE_ACTIVE.contains(playerIdx);
            float stepped = stepWeight(entry.getValue(), active);
            entry.setValue(stepped);
            return !active && stepped < 0.01F;
        });
    }

    private static float stepWeight(float current, boolean active) {
        return Mth.lerp(0.34F, current, active ? 1.0F : 0.0F);
    }

    private static long fireKey(int playerId, WebShooterArm arm) {
        return (long)playerId << 1 | arm.wireId();
    }

    private static void clear() {
        REMOTE_ACTIVE.clear();
        POSE_WEIGHTS.clear();
        FIRE_TICKS.clear();
        loadout = WebLoadout.EMPTY;
        localActive = false;
        clientTick = 0;
    }
}
