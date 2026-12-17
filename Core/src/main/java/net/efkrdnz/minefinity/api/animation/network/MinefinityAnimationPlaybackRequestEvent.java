package net.efkrdnz.minefinity.api.animation.network;

import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

public final class MinefinityAnimationPlaybackRequestEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final MinefinityAnimationClip clip;
    private final double speed;

    public MinefinityAnimationPlaybackRequestEvent(ServerPlayer player, MinefinityAnimationClip clip, double speed) {
        this.player = Objects.requireNonNull(player, "player");
        this.clip = Objects.requireNonNull(clip, "clip");
        this.speed = MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
    }

    public ServerPlayer player() {
        return this.player;
    }

    public MinefinityAnimationClip clip() {
        return this.clip;
    }

    public double speed() {
        return this.speed;
    }
}
