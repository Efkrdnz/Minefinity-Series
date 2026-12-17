package net.efkrdnz.minefinityironman.suit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class SuitStateManager {
    private static final Map<UUID, SuitState> STATES = new ConcurrentHashMap<>();

    private SuitStateManager() {
    }

    public static SuitState get(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), ignored -> SuitState.load(player.getPersistentData().getCompound("MinefinityIronManSuit")));
    }

    public static SuitState getIfPresent(Player player) {
        return STATES.get(player.getUUID());
    }

    public static void save(ServerPlayer player, SuitState state) {
        player.getPersistentData().put("MinefinityIronManSuit", state.save());
    }

    public static void copy(Player original, Player replacement) {
        CompoundTag originalData = original.getPersistentData();
        if (originalData.contains("MinefinityIronManSuit")) {
            replacement.getPersistentData().put("MinefinityIronManSuit", originalData.getCompound("MinefinityIronManSuit").copy());
        }

        STATES.remove(original.getUUID());
        STATES.remove(replacement.getUUID());
    }

    public static void forget(Player player) {
        STATES.remove(player.getUUID());
    }
}
