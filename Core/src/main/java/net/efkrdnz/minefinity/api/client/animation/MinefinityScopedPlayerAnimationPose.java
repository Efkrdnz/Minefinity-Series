package net.efkrdnz.minefinity.api.client.animation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityScopedPlayerAnimationPose {
    private static final ThreadLocal<Deque<MinefinityScopedPlayerAnimationPose.Entry>> SCOPES = new ThreadLocal<>();

    private MinefinityScopedPlayerAnimationPose() {
    }

    public static MinefinityScopedPlayerAnimationPose.Scope push(UUID playerId, MinefinityAnimationPose pose) {
        MinefinityScopedPlayerAnimationPose.Entry entry = new MinefinityScopedPlayerAnimationPose.Entry(
            Objects.requireNonNull(playerId, "playerId"), Objects.requireNonNull(pose, "pose")
        );
        Deque<MinefinityScopedPlayerAnimationPose.Entry> scopes = SCOPES.get();
        if (scopes == null) {
            scopes = new ArrayDeque<>();
            SCOPES.set(scopes);
        }

        scopes.push(entry);
        return new MinefinityScopedPlayerAnimationPose.Scope(entry, Thread.currentThread());
    }

    public static Optional<MinefinityAnimationPose> current(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        Deque<MinefinityScopedPlayerAnimationPose.Entry> scopes = SCOPES.get();
        return scopes == null ? Optional.empty() : scopes.stream().filter(entry -> entry.playerId.equals(playerId)).map(entry -> entry.pose).findFirst();
    }

    private record Entry(UUID playerId, MinefinityAnimationPose pose) {
    }

    public static final class Scope implements AutoCloseable {
        private final MinefinityScopedPlayerAnimationPose.Entry entry;
        private final Thread ownerThread;
        private boolean closed;

        private Scope(MinefinityScopedPlayerAnimationPose.Entry entry, Thread ownerThread) {
            this.entry = entry;
            this.ownerThread = ownerThread;
        }

        @Override
        public void close() {
            if (!this.closed) {
                if (Thread.currentThread() != this.ownerThread) {
                    throw new IllegalStateException("Animation preview scope closed on another thread");
                }

                Deque<MinefinityScopedPlayerAnimationPose.Entry> scopes = MinefinityScopedPlayerAnimationPose.SCOPES.get();
                if (scopes == null) {
                    throw new IllegalStateException("Animation preview scope is not active");
                }

                if (scopes.peek() != this.entry) {
                    throw new IllegalStateException("Animation preview scopes must close in LIFO order");
                }

                scopes.pop();
                if (scopes.isEmpty()) {
                    MinefinityScopedPlayerAnimationPose.SCOPES.remove();
                }

                this.closed = true;
            }
        }
    }
}
