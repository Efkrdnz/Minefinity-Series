package net.efkrdnz.minefinity.api.client;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
public final class MinefinityClientGlowRegistry {
    private static final Map<ResourceLocation, MinefinityClientGlowRegistry.GlowLayer> LAYERS = new HashMap<>();
    private static ClientLevel level;
    private static long clientTicks;

    private MinefinityClientGlowRegistry() {
    }

    public static void replace(ResourceLocation sourceId, int priority, int lifetimeTicks, Collection<MinefinityClientGlowRegistry.Highlight> highlights) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(highlights, "highlights");
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel current = minecraft.level;
        if (current == null) {
            clearAll();
        } else {
            ensureLevel(current);
            if (lifetimeTicks > 0 && !highlights.isEmpty()) {
                Map<Integer, Integer> colors = new HashMap<>();

                for (MinefinityClientGlowRegistry.Highlight highlight : highlights) {
                    Objects.requireNonNull(highlight, "highlights cannot contain null");
                    colors.put(highlight.entityId(), highlight.color());
                }

                if (colors.isEmpty()) {
                    clear(sourceId);
                } else {
                    long expiresAt = lifetimeTicks > Long.MAX_VALUE - clientTicks ? Long.MAX_VALUE : clientTicks + lifetimeTicks;
                    LAYERS.put(sourceId, new MinefinityClientGlowRegistry.GlowLayer(priority, Map.copyOf(colors), expiresAt));
                }
            } else {
                clear(sourceId);
            }
        }
    }

    public static void clear(ResourceLocation sourceId) {
        LAYERS.remove(Objects.requireNonNull(sourceId, "sourceId"));
    }

    public static boolean isHighlighted(Entity entity) {
        return color(entity) >= 0;
    }

    public static int color(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level == level && entity.level() == level) {
            ResourceLocation winningSource = null;
            MinefinityClientGlowRegistry.GlowLayer winningLayer = null;
            int winningColor = -1;

            for (Entry<ResourceLocation, MinefinityClientGlowRegistry.GlowLayer> entry : LAYERS.entrySet()) {
                MinefinityClientGlowRegistry.GlowLayer layer = entry.getValue();
                if (layer.expiresAt() > clientTicks) {
                    Integer candidateColor = layer.colors().get(entity.getId());
                    if (candidateColor != null
                        && (
                            winningLayer == null
                                || layer.priority() > winningLayer.priority()
                                || layer.priority() == winningLayer.priority() && entry.getKey().toString().compareTo(winningSource.toString()) < 0
                        )) {
                        winningSource = entry.getKey();
                        winningLayer = layer;
                        winningColor = candidateColor;
                    }
                }
            }

            return winningColor;
        } else {
            return -1;
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level) {
            ensureLevel(current);
        }

        if (current != null) {
            clientTicks++;
            LAYERS.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= clientTicks);
        }
    }

    private static void ensureLevel(ClientLevel current) {
        if (current != level) {
            clearAll();
            level = current;
        }
    }

    private static void clearAll() {
        LAYERS.clear();
        level = null;
        clientTicks = 0L;
    }

    private record GlowLayer(int priority, Map<Integer, Integer> colors, long expiresAt) {
    }

    public record Highlight(int entityId, int color) {
        public Highlight {
            if (entityId < 0) {
                throw new IllegalArgumentException("Client glow entity ID cannot be negative");
            }

            color &= 16777215;
        }
    }
}
