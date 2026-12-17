package net.efkrdnz.minefinityspiderman.client;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class PosedHands {
    private static final Map<Long, Vec3> HANDS = new HashMap<>();

    private PosedHands() {
    }

    public static void capture(int playerId, WebShooterArm arm, Vec3 cameraRelative) {
        HANDS.put(key(playerId, arm), cameraRelative);
    }

    public static Vec3 of(Player player, WebShooterArm arm) {
        return player != null && arm != null ? HANDS.get(key(player.getId(), arm)) : null;
    }

    public static void clear() {
        HANDS.clear();
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        HANDS.clear();
    }

    private static long key(int playerId, WebShooterArm arm) {
        return (long)playerId << 1 | arm.ordinal();
    }
}
