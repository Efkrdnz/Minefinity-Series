package net.efkrdnz.minefinity.api.input;

import com.mojang.logging.LogUtils;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

public final class MinefinityInputRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceLocation, MinefinityInputRegistry.Entry> HANDLERS = new ConcurrentHashMap<>();
    private static final Comparator<MinefinityInputRegistry.Entry> ORDER = Comparator.comparingInt(MinefinityInputRegistry.Entry::priority)
        .reversed()
        .thenComparing(entry -> entry.id().toString());

    private MinefinityInputRegistry() {
    }

    public static MinefinityInputRegistration register(ResourceLocation id, int priority, MinefinityInputHandler handler) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(handler, "handler");
        MinefinityInputRegistry.Entry entry = new MinefinityInputRegistry.Entry(id, priority, handler);
        if (HANDLERS.putIfAbsent(id, entry) != null) {
            throw new IllegalStateException("Minefinity input handler is already registered: " + id);
        } else {
            return new MinefinityInputRegistry.Registration(entry);
        }
    }

    public static MinefinityInputResult dispatch(ServerPlayer player, MinefinityInputAction action) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(action, "action");

        for (MinefinityInputRegistry.Entry entry : HANDLERS.values().stream().sorted(ORDER).toList()) {
            try {
                if (entry.handler().handle(player, action) == MinefinityInputResult.CONSUME) {
                    return MinefinityInputResult.CONSUME;
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Minefinity input handler {} failed for {}", entry.id(), action.wireId(), exception);
            }
        }

        return MinefinityInputResult.PASS;
    }

    private record Entry(ResourceLocation id, int priority, MinefinityInputHandler handler) {
    }

    private static final class Registration implements MinefinityInputRegistration {
        private final MinefinityInputRegistry.Entry entry;
        private volatile boolean registered = true;

        private Registration(MinefinityInputRegistry.Entry entry) {
            this.entry = entry;
        }

        @Override
        public ResourceLocation id() {
            return this.entry.id();
        }

        @Override
        public boolean isRegistered() {
            return this.registered && MinefinityInputRegistry.HANDLERS.get(this.entry.id()) == this.entry;
        }

        @Override
        public void close() {
            if (this.registered) {
                MinefinityInputRegistry.HANDLERS.remove(this.entry.id(), this.entry);
                this.registered = false;
            }
        }
    }
}
