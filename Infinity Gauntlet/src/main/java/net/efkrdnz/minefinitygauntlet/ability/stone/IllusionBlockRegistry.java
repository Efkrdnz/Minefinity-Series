package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class IllusionBlockRegistry {
    private static final Map<ServerLevel, Set<BlockPos>> LOADED = new WeakHashMap<>();

    private IllusionBlockRegistry() {
    }

    public static void register(ServerLevel level, BlockPos pos) {
        LOADED.computeIfAbsent(level, ignored -> new HashSet<>()).add(pos.immutable());
    }

    public static void unregister(ServerLevel level, BlockPos pos) {
        Set<BlockPos> positions = LOADED.get(level);
        if (positions != null) {
            positions.remove(pos);
            if (positions.isEmpty()) {
                LOADED.remove(level);
            }
        }
    }

    public static int clear(ServerLevel level, Vec3 center, double radius) {
        Set<BlockPos> positions = LOADED.get(level);
        if (positions != null && !positions.isEmpty()) {
            double radiusSquared = radius * radius;
            int removed = 0;

            for (BlockPos pos : Set.copyOf(positions)) {
                if (level.isLoaded(pos) && !(center.distanceToSqr(Vec3.atCenterOf(pos)) > radiusSquared)) {
                    if (level.getBlockState(pos).is(MinefinityGauntletModBlocks.ILLUSION_BLOCK.get()) && level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)
                        )
                     {
                        removed++;
                    } else {
                        positions.remove(pos);
                    }
                }
            }

            return removed;
        } else {
            return 0;
        }
    }
}
