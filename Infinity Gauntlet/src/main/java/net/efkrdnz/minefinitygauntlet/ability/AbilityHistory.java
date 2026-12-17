package net.efkrdnz.minefinitygauntlet.ability;

import java.util.Collection;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

public final class AbilityHistory {
    private static final int MAX_BLOCKS = 512;

    private AbilityHistory() {
    }

    public static int capture(ServerPlayer player, String key, Collection<BlockPos> positions) {
        ListTag blocks = new ListTag();

        for (BlockPos pos : new LinkedHashSet<>(positions)) {
            if (blocks.size() >= 512 || !player.serverLevel().hasChunkAt(pos)) {
                break;
            }

            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", pos.asLong());
            entry.put("State", NbtUtils.writeBlockState(player.serverLevel().getBlockState(pos)));
            blocks.add(entry);
        }

        CompoundTag snapshot = new CompoundTag();
        snapshot.putString("Dimension", player.serverLevel().dimension().location().toString());
        snapshot.putLong("Created", player.serverLevel().getGameTime());
        snapshot.put("Blocks", blocks);
        AbilityState.data(player).put(key, snapshot);
        return blocks.size();
    }

    public static int restore(ServerPlayer player, String key, boolean consume) {
        CompoundTag root = AbilityState.data(player);
        if (!root.contains(key, 10)) {
            return 0;
        }

        CompoundTag snapshot = root.getCompound(key);
        if (!player.serverLevel().dimension().location().toString().equals(snapshot.getString("Dimension"))) {
            AbilitySupport.actionbar(player, "The saved edit belongs to another dimension");
            return 0;
        }

        ListTag blocks = snapshot.getList("Blocks", 10);
        int restored = 0;

        for (Tag raw : blocks) {
            CompoundTag entry = (CompoundTag)raw;
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            if (AbilitySupport.canEdit(player, pos, Direction.UP) && !player.serverLevel().getBlockState(pos).hasBlockEntity()) {
                BlockState state = NbtUtils.readBlockState(player.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State"));
                if (player.serverLevel().setBlock(pos, state, 3)) {
                    restored++;
                }
            }
        }

        if (consume) {
            root.remove(key);
        }

        return restored;
    }

    public static int differences(ServerPlayer player, String key) {
        CompoundTag root = AbilityState.data(player);
        if (!root.contains(key, 10)) {
            return -1;
        }

        CompoundTag snapshot = root.getCompound(key);
        if (!player.serverLevel().dimension().location().toString().equals(snapshot.getString("Dimension"))) {
            return -1;
        }

        int differences = 0;

        for (Tag raw : snapshot.getList("Blocks", 10)) {
            CompoundTag entry = (CompoundTag)raw;
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            BlockState expected = NbtUtils.readBlockState(player.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State"));
            if (!expected.equals(player.serverLevel().getBlockState(pos))) {
                differences++;
            }
        }

        return differences;
    }
}
