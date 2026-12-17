package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class JarvisHomeMemory {
    public static final String DATA_KEY = "MinefinityIronManJarvisMemory";
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_HORIZONTAL_COORDINATE = 29999984;
    public static final int MIN_PACKED_Y = -2048;
    public static final int MAX_PACKED_Y = 2047;

    private JarvisHomeMemory() {
    }

    public static Optional<JarvisHomeMemory.HomeLocation> getHome(Player player) {
        return JarvisPlayerMemory.getHome(player).map(JarvisHomeMemory::fromMemory);
    }

    public static JarvisHomeMemory.HomeLocation rememberHere(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        return setHome(player, player.level().dimension().location(), player.blockPosition());
    }

    public static JarvisHomeMemory.HomeLocation rememberAt(ServerPlayer player, BlockPos position) {
        Objects.requireNonNull(player, "player");
        return setHome(player, player.level().dimension().location(), position);
    }

    public static JarvisHomeMemory.HomeLocation setHome(Player player, ResourceLocation dimension, BlockPos position) {
        JarvisPlayerMemory.HomeSaveResult result = JarvisPlayerMemory.saveHome(player, dimension, position);
        if (result.status() == JarvisPlayerMemory.HomeSaveStatus.UNSUPPORTED_FORMAT) {
            throw new IllegalStateException("JARVIS memory uses a newer unsupported format");
        } else {
            return fromMemory(result.home());
        }
    }

    public static void clearHome(Player player) {
        JarvisPlayerMemory.clearHome(player);
    }

    public static void copy(Player original, Player replacement) {
        JarvisPlayerMemory.copy(original, replacement);
    }

    public static boolean isValidPosition(BlockPos position) {
        return position == null
            ? false
            : position.getX() >= -29999984
                && position.getX() <= 29999984
                && position.getZ() >= -29999984
                && position.getZ() <= 29999984
                && position.getY() >= -2048
                && position.getY() <= 2047;
    }

    static CompoundTag encode(JarvisHomeMemory.HomeLocation home) {
        return JarvisPlayerMemory.encode(new JarvisPlayerMemory.HomeLocation(home.dimension(), home.position()));
    }

    static Optional<JarvisHomeMemory.HomeLocation> decode(CompoundTag tag) {
        return JarvisPlayerMemory.decodeHome(tag).map(JarvisHomeMemory::fromMemory);
    }

    static void copyPersistentData(CompoundTag originalData, CompoundTag replacementData) {
        JarvisPlayerMemory.copyPersistentData(originalData, replacementData);
    }

    public static Optional<String> normalizePlaceName(String value) {
        try {
            return Optional.of(JarvisPlayerMemory.normalizePlaceName(value));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static JarvisHomeMemory.HomeLocation fromMemory(JarvisPlayerMemory.HomeLocation home) {
        return new JarvisHomeMemory.HomeLocation(home.dimension(), home.position());
    }

    public record HomeLocation(ResourceLocation dimension, BlockPos position) {
        public HomeLocation {
            dimension = Objects.requireNonNull(dimension, "dimension");
            position = Objects.requireNonNull(position, "position").immutable();
            if (!JarvisHomeMemory.isValidPosition(position)) {
                throw new IllegalArgumentException("Home position is outside Minecraft coordinate bounds: " + position);
            }
        }
    }
}
