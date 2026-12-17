package net.efkrdnz.minefinityironman.suit.navigation;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class AutopilotMotionSync {
    private AutopilotMotionSync() {
    }

    static void apply(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        ClientboundSetEntityMotionPacket packet = packet(player.getId(), velocity);
        player.serverLevel().getChunkSource().broadcast(player, packet);
        player.connection.send(packet);
    }

    static ClientboundSetEntityMotionPacket packet(int entityId, Vec3 velocity) {
        return new ClientboundSetEntityMotionPacket(entityId, velocity);
    }
}
