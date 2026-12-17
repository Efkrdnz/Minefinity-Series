package net.efkrdnz.minefinity.api.animation.network;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationCodec;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationLoopMode;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTrack;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTransform;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StopTracking;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "minefinity_core")
public final class MinefinityAnimationNetwork {
    public static final int MAX_CLIP_JSON_BYTES = 524288;
    public static final float MAX_ABSOLUTE_TRANSLATION = 1024.0F;
    public static final float MAX_ABSOLUTE_ROTATION = 36000.0F;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long MIN_REQUEST_INTERVAL_NANOS = 100000000L;
    private static final Map<UUID, MinefinityAnimationNetwork.ActivePlayback> ACTIVE_PLAYBACKS = new HashMap<>();
    private static final Map<UUID, Long> LAST_REQUEST_NANOS = new HashMap<>();
    private static volatile Consumer<MinefinityAnimationPlayPayload> clientPlayHandler = ignored -> {};
    private static volatile Consumer<MinefinityAnimationStopPayload> clientStopHandler = ignored -> {};
    private static volatile Consumer<MinefinityAnimationControlPayload> clientControlHandler = ignored -> {};

    private MinefinityAnimationNetwork() {
    }

    public static void registerPayloads(PayloadRegistrar registrar) {
        Objects.requireNonNull(registrar, "registrar")
            .playToServer(
                MinefinityAnimationPlayRequestPayload.TYPE, MinefinityAnimationPlayRequestPayload.STREAM_CODEC, MinefinityAnimationNetwork::handlePlayRequest
            )
            .playToServer(
                MinefinityAnimationStopRequestPayload.TYPE, MinefinityAnimationStopRequestPayload.STREAM_CODEC, MinefinityAnimationNetwork::handleStopRequest
            )
            .playToServer(
                MinefinityAnimationControlRequestPayload.TYPE,
                MinefinityAnimationControlRequestPayload.STREAM_CODEC,
                MinefinityAnimationNetwork::handleControlRequest
            )
            .playToClient(MinefinityAnimationPlayPayload.TYPE, MinefinityAnimationPlayPayload.STREAM_CODEC, MinefinityAnimationNetwork::handlePlay)
            .playToClient(MinefinityAnimationStopPayload.TYPE, MinefinityAnimationStopPayload.STREAM_CODEC, MinefinityAnimationNetwork::handleStop)
            .playToClient(MinefinityAnimationControlPayload.TYPE, MinefinityAnimationControlPayload.STREAM_CODEC, MinefinityAnimationNetwork::handleControl);
    }

    public static void bindClientHandlers(Consumer<MinefinityAnimationPlayPayload> playHandler, Consumer<MinefinityAnimationStopPayload> stopHandler) {
        bindClientHandlers(playHandler, stopHandler, ignored -> {});
    }

    public static void bindClientHandlers(
        Consumer<MinefinityAnimationPlayPayload> playHandler,
        Consumer<MinefinityAnimationStopPayload> stopHandler,
        Consumer<MinefinityAnimationControlPayload> controlHandler
    ) {
        clientPlayHandler = Objects.requireNonNull(playHandler, "playHandler");
        clientStopHandler = Objects.requireNonNull(stopHandler, "stopHandler");
        clientControlHandler = Objects.requireNonNull(controlHandler, "controlHandler");
    }

    public static MinefinityAnimationClip requirePlayableClip(MinefinityAnimationClip clip) {
        Objects.requireNonNull(clip, "clip");
        if (!MinefinityAnimationBones.PLAYER_BIPED_RIG.equals(clip.rigId())) {
            throw new IllegalArgumentException("Unsupported third-person animation rig: " + clip.rigId());
        }

        for (MinefinityAnimationTrack track : clip.tracks()) {
            if (!MinefinityAnimationBones.PLAYER_BIPED_BONES.contains(track.boneId())) {
                throw new IllegalArgumentException("Unsupported player-biped animation bone: " + track.boneId());
            }

            track.keyframes().forEach(keyframe -> requireBoundedTransform(keyframe.transform()));
        }

        return clip;
    }

    public static void play(ServerPlayer player, MinefinityAnimationClip clip) {
        play(player, clip, 1.0);
    }

    public static void play(ServerPlayer player, MinefinityAnimationClip clip, double speed) {
        Objects.requireNonNull(player, "player");
        requirePlayableClip(clip);
        MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
        String clipJson = MinefinityAnimationCodec.encode(clip);
        MinefinityAnimationPlayPayload payload = new MinefinityAnimationPlayPayload(player.getUUID(), clipJson, speed, 0L);
        long startedAtNanos = System.nanoTime();
        synchronized (ACTIVE_PLAYBACKS) {
            ACTIVE_PLAYBACKS.put(player.getUUID(), new MinefinityAnimationNetwork.ActivePlayback(clip, clipJson, speed, startedAtNanos));
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }

    public static boolean pause(ServerPlayer player) {
        return control(player, MinefinityAnimationControlAction.PAUSE, 1.0);
    }

    public static boolean resume(ServerPlayer player) {
        return control(player, MinefinityAnimationControlAction.RESUME, 1.0);
    }

    public static boolean setSpeed(ServerPlayer player, double speed) {
        MinefinityAnimationNetworkPayloadCodec.requireSpeed(speed);
        return control(player, MinefinityAnimationControlAction.SPEED, speed);
    }

    public static boolean stop(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        boolean removed;
        synchronized (ACTIVE_PLAYBACKS) {
            removed = ACTIVE_PLAYBACKS.remove(player.getUUID()) != null;
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MinefinityAnimationStopPayload(player.getUUID()));
        return removed;
    }

    public static boolean isPlaying(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (ACTIVE_PLAYBACKS) {
            return ACTIVE_PLAYBACKS.containsKey(playerId);
        }
    }

    public static int activeCount() {
        synchronized (ACTIVE_PLAYBACKS) {
            return ACTIVE_PLAYBACKS.size();
        }
    }

    private static void handlePlayRequest(MinefinityAnimationPlayRequestPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(
                () -> {
                    if (context.player() instanceof ServerPlayer player && player.level().hasChunkAt(player.blockPosition())) {
                        if (acceptRequest(player.getUUID(), System.nanoTime())) {
                            MinefinityAnimationClip clip;
                            try {
                                clip = requirePlayableClip(MinefinityAnimationCodec.decode(payload.clipJson()));
                                new MinefinityAnimationPlayPayload(player.getUUID(), MinefinityAnimationCodec.encode(clip), payload.speed(), 0L);
                            } catch (RuntimeException exception) {
                                LOGGER.warn(
                                    "Rejected invalid third-person animation request from {}: {}", player.getGameProfile().getName(), exception.getMessage()
                                );
                                context.disconnect(Component.literal("Invalid Minefinity animation playback request"));
                                return;
                            }

                            try {
                                MinefinityAnimationPlaybackRequestEvent event = new MinefinityAnimationPlaybackRequestEvent(player, clip, payload.speed());
                                if (!NeoForge.EVENT_BUS.post(event).isCanceled()) {
                                    play(player, clip, payload.speed());
                                }
                            } catch (RuntimeException exception) {
                                LOGGER.error(
                                    "Failed to process an approved third-person animation request from {}", player.getGameProfile().getName(), exception
                                );
                            }
                        }
                    }
                }
            );
        }
    }

    private static void handleStopRequest(MinefinityAnimationStopRequestPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    stop(player);
                }
            });
        }
    }

    private static void handleControlRequest(MinefinityAnimationControlRequestPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    switch (payload.action()) {
                        case PAUSE:
                            pause(player);
                            break;
                        case RESUME:
                            resume(player);
                            break;
                        case SPEED:
                            setSpeed(player, payload.speed());
                    }
                }
            });
        }
    }

    private static void handlePlay(MinefinityAnimationPlayPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.CLIENTBOUND) {
            context.enqueueWork(() -> clientPlayHandler.accept(payload));
        }
    }

    private static void handleStop(MinefinityAnimationStopPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.CLIENTBOUND) {
            context.enqueueWork(() -> clientStopHandler.accept(payload));
        }
    }

    private static void handleControl(MinefinityAnimationControlPayload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.CLIENTBOUND) {
            context.enqueueWork(() -> clientControlHandler.accept(payload));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            MinefinityAnimationPlayPayload payload = payloadAt(target.getUUID(), System.nanoTime());
            if (payload != null) {
                PacketDistributor.sendToPlayer(observer, payload);
                MinefinityAnimationControlPayload paused = pausedPayloadAt(target.getUUID(), System.nanoTime());
                if (paused != null) {
                    PacketDistributor.sendToPlayer(observer, paused);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onStopTracking(StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target && isPlaying(target.getUUID())) {
            PacketDistributor.sendToPlayer(observer, new MinefinityAnimationStopPayload(target.getUUID()));
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MinefinityAnimationPlayPayload payload = payloadAt(player.getUUID(), System.nanoTime());
            if (payload != null) {
                PacketDistributor.sendToPlayer(player, payload);
                MinefinityAnimationControlPayload paused = pausedPayloadAt(player.getUUID(), System.nanoTime());
                if (paused != null) {
                    PacketDistributor.sendToPlayer(player, paused);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean removed;
            synchronized (ACTIVE_PLAYBACKS) {
                removed = ACTIVE_PLAYBACKS.remove(player.getUUID()) != null;
            }

            synchronized (LAST_REQUEST_NANOS) {
                LAST_REQUEST_NANOS.remove(player.getUUID());
            }

            if (removed) {
                PacketDistributor.sendToPlayersTrackingEntity(player, new MinefinityAnimationStopPayload(player.getUUID()));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(Post event) {
        long nowNanos = System.nanoTime();
        synchronized (ACTIVE_PLAYBACKS) {
            Iterator<MinefinityAnimationNetwork.ActivePlayback> iterator = ACTIVE_PLAYBACKS.values().iterator();

            while (iterator.hasNext()) {
                MinefinityAnimationNetwork.ActivePlayback playback = iterator.next();
                if (playback.expired(nowNanos)) {
                    iterator.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        synchronized (ACTIVE_PLAYBACKS) {
            ACTIVE_PLAYBACKS.clear();
        }

        synchronized (LAST_REQUEST_NANOS) {
            LAST_REQUEST_NANOS.clear();
        }
    }

    private static boolean acceptRequest(UUID playerId, long nowNanos) {
        synchronized (LAST_REQUEST_NANOS) {
            Long previous = LAST_REQUEST_NANOS.put(playerId, nowNanos);
            if (previous == null) {
                return true;
            }

            long elapsed = nowNanos - previous;
            return elapsed < 0L || elapsed >= 100000000L;
        }
    }

    private static MinefinityAnimationPlayPayload payloadAt(UUID playerId, long nowNanos) {
        synchronized (ACTIVE_PLAYBACKS) {
            MinefinityAnimationNetwork.ActivePlayback playback = ACTIVE_PLAYBACKS.get(playerId);
            if (playback == null) {
                return null;
            }

            MinefinityAnimationPlayPayload payload = playback.payload(playerId, nowNanos);
            if (payload == null) {
                ACTIVE_PLAYBACKS.remove(playerId);
            }

            return payload;
        }
    }

    private static MinefinityAnimationControlPayload pausedPayloadAt(UUID playerId, long nowNanos) {
        synchronized (ACTIVE_PLAYBACKS) {
            MinefinityAnimationNetwork.ActivePlayback playback = ACTIVE_PLAYBACKS.get(playerId);
            return playback != null && playback.paused() ? playback.controlPayload(playerId, MinefinityAnimationControlAction.PAUSE, nowNanos) : null;
        }
    }

    private static boolean control(ServerPlayer player, MinefinityAnimationControlAction action, double requestedSpeed) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(action, "action");
        long nowNanos = System.nanoTime();
        MinefinityAnimationControlPayload payload;
        synchronized (ACTIVE_PLAYBACKS) {
            MinefinityAnimationNetwork.ActivePlayback playback = ACTIVE_PLAYBACKS.get(player.getUUID());
            if (playback == null) {
                return false;
            }

            if (playback.expired(nowNanos)) {
                ACTIVE_PLAYBACKS.remove(player.getUUID());
                payload = null;
            } else {
                playback.apply(action, requestedSpeed, nowNanos);
                payload = playback.controlPayload(player.getUUID(), action, nowNanos);
            }
        }

        if (payload == null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MinefinityAnimationStopPayload(player.getUUID()));
            return false;
        } else {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
            return true;
        }
    }

    private static void requireBoundedTransform(MinefinityAnimationTransform transform) {
        requireMagnitude(transform.x(), 1024.0F, "translation X");
        requireMagnitude(transform.y(), 1024.0F, "translation Y");
        requireMagnitude(transform.z(), 1024.0F, "translation Z");
        requireMagnitude(transform.pitch(), 36000.0F, "pitch");
        requireMagnitude(transform.yaw(), 36000.0F, "yaw");
        requireMagnitude(transform.roll(), 36000.0F, "roll");
    }

    private static void requireMagnitude(float value, float maximum, String fieldName) {
        if (Math.abs(value) > maximum) {
            throw new IllegalArgumentException("Animation " + fieldName + " exceeds " + maximum);
        }
    }

    private static final class ActivePlayback {
        private final MinefinityAnimationClip clip;
        private final String clipJson;
        private double speed;
        private long anchorPlayheadMicros;
        private long anchorNanos;
        private boolean paused;

        private ActivePlayback(MinefinityAnimationClip clip, String clipJson, double speed, long startedAtNanos) {
            this.clip = clip;
            this.clipJson = clipJson;
            this.speed = speed;
            this.anchorNanos = startedAtNanos;
        }

        private boolean paused() {
            return this.paused;
        }

        private boolean expired(long nowNanos) {
            return !this.paused && this.clip.loopMode() == MinefinityAnimationLoopMode.ONCE && this.unboundedPlayhead(nowNanos) >= this.clip.durationMicros();
        }

        private MinefinityAnimationPlayPayload payload(UUID playerId, long nowNanos) {
            long elapsedPlayhead = this.playhead(nowNanos);
            long initialPlayhead;
            switch (this.clip.loopMode()) {
                case ONCE:
                    if (!this.paused && this.unboundedPlayhead(nowNanos) >= this.clip.durationMicros()) {
                        return null;
                    }

                    initialPlayhead = elapsedPlayhead;
                    break;
                case LOOP:
                case HOLD:
                    initialPlayhead = elapsedPlayhead;
                    break;
                default:
                    throw new IllegalStateException("Unhandled animation loop mode");
            }

            return new MinefinityAnimationPlayPayload(playerId, this.clipJson, this.speed, initialPlayhead);
        }

        private void apply(MinefinityAnimationControlAction action, double requestedSpeed, long nowNanos) {
            this.anchorPlayheadMicros = this.playhead(nowNanos);
            this.anchorNanos = nowNanos;
            switch (action) {
                case PAUSE:
                    this.paused = true;
                    break;
                case RESUME:
                    this.paused = false;
                    break;
                case SPEED:
                    this.speed = requestedSpeed;
            }
        }

        private MinefinityAnimationControlPayload controlPayload(UUID playerId, MinefinityAnimationControlAction action, long nowNanos) {
            return new MinefinityAnimationControlPayload(playerId, action, this.speed, this.playhead(nowNanos));
        }

        private long playhead(long nowNanos) {
            long unbounded = this.unboundedPlayhead(nowNanos);

            return switch (this.clip.loopMode()) {
                case ONCE, HOLD -> Math.min(unbounded, this.clip.durationMicros());
                case LOOP -> unbounded % this.clip.durationMicros();
            };
        }

        private long unboundedPlayhead(long nowNanos) {
            if (this.paused) {
                return this.anchorPlayheadMicros;
            }

            long elapsedNanos = nowNanos - this.anchorNanos;
            if (elapsedNanos <= 0L) {
                return this.anchorPlayheadMicros;
            }

            double scaledMicros = elapsedNanos / 1000.0 * this.speed + this.anchorPlayheadMicros;
            return scaledMicros >= 9.223372E18F ? Long.MAX_VALUE : (long)scaledMicros;
        }
    }
}
