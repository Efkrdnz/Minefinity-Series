package net.efkrdnz.minefinitygauntlet.ability;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public final class AbilityState {
    private static final String ROOT = "MinefinityStoneAbilities";
    private static final String COOLDOWNS = "Cooldowns";

    private AbilityState() {
    }

    public static CompoundTag data(Entity entity) {
        CompoundTag persistent = entity.getPersistentData();
        if (!persistent.contains("MinefinityStoneAbilities", 10)) {
            persistent.put("MinefinityStoneAbilities", new CompoundTag());
        }

        CompoundTag root = persistent.getCompound("MinefinityStoneAbilities");
        clearLegacyCooldownData(root);
        return root;
    }

    public static void copy(Entity original, Entity replacement) {
        CompoundTag source = original.getPersistentData();
        if (source.contains("MinefinityStoneAbilities", 10)) {
            replacement.getPersistentData().put("MinefinityStoneAbilities", source.getCompound("MinefinityStoneAbilities").copy());
        }
    }

    public static boolean beginCooldown(ServerPlayer player, int ignoredStoneId, int ignoredPowerId, int ignoredTicks) {
        clearLegacyCooldownData(data(player));
        return true;
    }

    public static void clearCooldown(ServerPlayer player, int ignoredStoneId, int ignoredPowerId) {
        clearLegacyCooldownData(data(player));
    }

    private static void clearLegacyCooldownData(CompoundTag root) {
        root.remove("Cooldowns");
        root.remove("CooldownDebt");
    }

    public static void putPosition(CompoundTag tag, String key, Level level, BlockPos pos) {
        tag.putLong(key + "Pos", pos.asLong());
        tag.putString(key + "Dimension", level.dimension().location().toString());
    }

    public static Optional<AbilityState.SavedPosition> getPosition(CompoundTag tag, String key) {
        if (tag.contains(key + "Pos", 4) && tag.contains(key + "Dimension", 8)) {
            ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(key + "Dimension"));
            return dimension == null ? Optional.empty() : Optional.of(new AbilityState.SavedPosition(dimension, BlockPos.of(tag.getLong(key + "Pos"))));
        } else {
            return Optional.empty();
        }
    }

    public static void removePosition(CompoundTag tag, String key) {
        tag.remove(key + "Pos");
        tag.remove(key + "Dimension");
    }

    public static String formatTicks(long ticks) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0L, ticks) / 20.0);
    }

    public record SavedPosition(ResourceLocation dimension, BlockPos pos) {
        public boolean is(ResourceKey<Level> key) {
            return key.location().equals(this.dimension);
        }
    }
}
