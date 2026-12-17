package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record JarvisNavigationOrigin(ResourceLocation dimension, BlockPos position) {
    public JarvisNavigationOrigin {
        dimension = Objects.requireNonNull(dimension, "dimension");
        position = Objects.requireNonNull(position, "position").immutable();
        if (!JarvisHomeMemory.isValidPosition(position)) {
            throw new IllegalArgumentException("Request origin is outside Minecraft coordinate bounds: " + position);
        }
    }

    public static JarvisNavigationOrigin capture(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        return new JarvisNavigationOrigin(player.level().dimension().location(), player.blockPosition());
    }
}
