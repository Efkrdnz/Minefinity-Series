package net.efkrdnz.minefinity.api.client.animation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackCursor;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackState;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent.Pre;
import org.jetbrains.annotations.ApiStatus.Internal;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
public final class MinefinityClientAnimationPlayer {
    private static final Object DEFAULT_OWNER = new Object();
    private static final Map<UUID, MinefinityClientAnimationPlayer.PlaybackSession> SESSIONS = new HashMap<>();
    private static ClientLevel level;

    private MinefinityClientAnimationPlayer() {
    }

    public static void play(UUID playerId, MinefinityAnimationClip clip) {
        play(playerId, clip, 1.0);
    }

    public static synchronized void play(UUID playerId, MinefinityAnimationClip clip, double speed) {
        play(playerId, clip, speed, 0L);
    }

    public static synchronized void play(UUID playerId, MinefinityAnimationClip clip, double speed, long initialPlayheadMicros) {
        playOwned(playerId, clip, speed, initialPlayheadMicros, DEFAULT_OWNER);
    }

    @Internal
    public static synchronized void playOwned(UUID playerId, MinefinityAnimationClip clip, double speed, long initialPlayheadMicros, Object ownerToken) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(clip, "clip");
        Objects.requireNonNull(ownerToken, "ownerToken");
        if (!MinefinityAnimationBones.PLAYER_BIPED_RIG.equals(clip.rigId())) {
            throw new IllegalArgumentException("Unsupported third-person animation rig: " + clip.rigId());
        }

        if (initialPlayheadMicros >= 0L && initialPlayheadMicros <= clip.durationMicros()) {
            MinefinityAnimationPlaybackCursor cursor = new MinefinityAnimationPlaybackCursor(clip);
            cursor.setSpeed(speed);
            cursor.playFromStart();
            cursor.seek(initialPlayheadMicros);
            SESSIONS.put(playerId, new MinefinityClientAnimationPlayer.PlaybackSession(cursor, ownerToken));
        } else {
            throw new IllegalArgumentException("Initial animation playhead must be within the clip duration");
        }
    }

    public static boolean playLocal(MinefinityAnimationClip clip) {
        return playLocal(clip, 1.0);
    }

    public static boolean playLocal(MinefinityAnimationClip clip, double speed) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }

        play(player.getUUID(), clip, speed);
        return true;
    }

    public static synchronized boolean pause(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        if (session == null) {
            return false;
        }

        session.cursor.pause();
        return true;
    }

    public static synchronized boolean resume(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        if (session == null) {
            return false;
        }

        session.cursor.resume();
        return true;
    }

    public static synchronized boolean seek(UUID playerId, long timeMicros) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        if (session == null) {
            return false;
        }

        session.cursor.seek(timeMicros);
        if (session.cursor.state() != MinefinityAnimationPlaybackState.FINISHED) {
            session.finishedFrame = -1L;
        }

        return true;
    }

    public static synchronized boolean setSpeed(UUID playerId, double speed) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        if (session == null) {
            return false;
        }

        session.cursor.setSpeed(speed);
        return true;
    }

    @Internal
    public static synchronized boolean seekServerPlayback(UUID playerId, long timeMicros) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, DEFAULT_OWNER);
        if (session == null) {
            return false;
        }

        session.cursor.seek(timeMicros);
        if (session.cursor.state() != MinefinityAnimationPlaybackState.FINISHED) {
            session.finishedFrame = -1L;
        }

        return true;
    }

    @Internal
    public static synchronized boolean pauseServerPlayback(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, DEFAULT_OWNER);
        if (session == null) {
            return false;
        }

        session.cursor.pause();
        return true;
    }

    @Internal
    public static synchronized boolean resumeServerPlayback(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, DEFAULT_OWNER);
        if (session == null) {
            return false;
        }

        session.cursor.resume();
        return true;
    }

    @Internal
    public static synchronized boolean setServerPlaybackSpeed(UUID playerId, double speed) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, DEFAULT_OWNER);
        if (session == null) {
            return false;
        }

        session.cursor.setSpeed(speed);
        return true;
    }

    @Internal
    public static synchronized boolean stopServerPlayback(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, DEFAULT_OWNER);
        if (session == null) {
            return false;
        }

        SESSIONS.remove(playerId);
        return true;
    }

    @Internal
    public static synchronized boolean pauseOwned(UUID playerId, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        if (session == null) {
            return false;
        }

        session.cursor.pause();
        return true;
    }

    @Internal
    public static synchronized boolean resumeOwned(UUID playerId, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        if (session == null) {
            return false;
        }

        session.cursor.resume();
        return true;
    }

    @Internal
    public static synchronized boolean seekOwned(UUID playerId, long timeMicros, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        if (session == null) {
            return false;
        }

        session.cursor.seek(timeMicros);
        if (session.cursor.state() != MinefinityAnimationPlaybackState.FINISHED) {
            session.finishedFrame = -1L;
        }

        return true;
    }

    @Internal
    public static synchronized boolean setSpeedOwned(UUID playerId, double speed, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        if (session == null) {
            return false;
        }

        session.cursor.setSpeed(speed);
        return true;
    }

    public static synchronized boolean stop(UUID playerId) {
        return SESSIONS.remove(Objects.requireNonNull(playerId, "playerId")) != null;
    }

    @Internal
    public static synchronized boolean stopOwned(UUID playerId, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        if (session == null) {
            return false;
        }

        SESSIONS.remove(playerId);
        return true;
    }

    public static synchronized void stopAll() {
        SESSIONS.clear();
    }

    public static synchronized int activeCount() {
        return SESSIONS.size();
    }

    public static synchronized Optional<MinefinityClientAnimationPlayer.PlaybackStatus> status(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        return session == null ? Optional.empty() : Optional.of(statusOf(playerId, session));
    }

    @Internal
    public static synchronized Optional<MinefinityClientAnimationPlayer.PlaybackStatus> statusOwned(UUID playerId, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = ownedSession(playerId, ownerToken);
        return session == null ? Optional.empty() : Optional.of(statusOf(playerId, session));
    }

    public static synchronized Optional<MinefinityAnimationPose> currentPose(UUID playerId) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        return session != null && session.cursor.hasActivePose() ? Optional.of(session.cursor.samplePose()) : Optional.empty();
    }

    public static synchronized void advanceFrame(MinefinityAnimationFrameTime frameTime) {
        Objects.requireNonNull(frameTime, "frameTime");
        Iterator<Entry<UUID, MinefinityClientAnimationPlayer.PlaybackSession>> iterator = SESSIONS.entrySet().iterator();

        while (iterator.hasNext()) {
            MinefinityClientAnimationPlayer.PlaybackSession session = iterator.next().getValue();
            if (session.lastAdvancedFrame != frameTime.frameIndex()) {
                if (session.finishedFrame >= 0L && session.finishedFrame != frameTime.frameIndex()) {
                    iterator.remove();
                } else {
                    session.cursor.advance(frameTime.deltaMicros());
                    session.lastAdvancedFrame = frameTime.frameIndex();
                    if (session.cursor.state() == MinefinityAnimationPlaybackState.FINISHED && session.finishedFrame < 0L) {
                        session.finishedFrame = frameTime.frameIndex();
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static synchronized void onRenderFrame(Pre event) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level) {
            if (level != null || current == null) {
                SESSIONS.clear();
            }

            level = current;
        }

        if (current != null) {
            advanceFrame(MinefinityRealtimeAnimationClock.currentFrame());
        }
    }

    private static MinefinityClientAnimationPlayer.PlaybackSession ownedSession(UUID playerId, Object ownerToken) {
        MinefinityClientAnimationPlayer.PlaybackSession session = SESSIONS.get(Objects.requireNonNull(playerId, "playerId"));
        return session != null && session.owner == Objects.requireNonNull(ownerToken, "ownerToken") ? session : null;
    }

    private static MinefinityClientAnimationPlayer.PlaybackStatus statusOf(UUID playerId, MinefinityClientAnimationPlayer.PlaybackSession session) {
        MinefinityAnimationPlaybackCursor cursor = session.cursor;
        return new MinefinityClientAnimationPlayer.PlaybackStatus(
            playerId, cursor.clip().id(), cursor.state(), cursor.playheadMicros(), cursor.clip().durationMicros(), cursor.speed()
        );
    }

    private static final class PlaybackSession {
        private final MinefinityAnimationPlaybackCursor cursor;
        private final Object owner;
        private long lastAdvancedFrame = -1L;
        private long finishedFrame = -1L;

        private PlaybackSession(MinefinityAnimationPlaybackCursor cursor, Object owner) {
            this.cursor = cursor;
            this.owner = owner;
        }
    }

    public record PlaybackStatus(
        UUID playerId, ResourceLocation clipId, MinefinityAnimationPlaybackState state, long playheadMicros, long durationMicros, double speed
    ) {
    }
}
