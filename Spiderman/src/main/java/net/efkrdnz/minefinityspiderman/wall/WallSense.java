package net.efkrdnz.minefinityspiderman.wall;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class WallSense {
    public static final double WALL_PROBE = 0.3;
    public static final double CEILING_PROBE = 0.3;
    public static final int MAX_SCAN = 6;

    private WallSense() {
    }

    public static Direction findWall(Player player) {
        Direction facing = player.getDirection();
        if (isWallToward(player, facing)) {
            return facing;
        }

        for (Direction direction : Plane.HORIZONTAL) {
            if (direction != facing && isWallToward(player, direction)) {
                return direction;
            }
        }

        return null;
    }

    public static boolean isWallToward(Player player, Direction direction) {
        AABB bounds = player.getBoundingBox();
        AABB slab = new AABB(bounds.minX + 0.05, bounds.minY + 0.25, bounds.minZ + 0.05, bounds.maxX - 0.05, bounds.maxY - 0.25, bounds.maxZ - 0.05)
            .move(direction.getStepX() * 0.3, 0.0, direction.getStepZ() * 0.3);
        return !player.level().noCollision(player, slab);
    }

    public static int wallHeightAboveFeet(Player player, Direction direction) {
        Level level = player.level();
        BlockPos column = wallColumn(player, direction);
        int height = 0;

        for (BlockPos probe = column; height < 6 && isSolid(level, probe); probe = probe.above()) {
            height++;
        }

        return height;
    }

    public static boolean isClearAboveWall(Player player, Direction direction, int wallHeight) {
        Level level = player.level();
        BlockPos top = wallColumn(player, direction).above(wallHeight);
        return !isSolid(level, top) && !isSolid(level, top.above());
    }

    public static boolean isCeilingAbove(Player player) {
        AABB bounds = player.getBoundingBox();
        AABB slab = new AABB(bounds.minX + 0.05, bounds.maxY, bounds.minZ + 0.05, bounds.maxX - 0.05, bounds.maxY + 0.3, bounds.maxZ - 0.05);
        return !player.level().noCollision(player, slab);
    }

    private static BlockPos wallColumn(Player player, Direction direction) {
        double reach = player.getBbWidth() * 0.5 + 0.45;
        return BlockPos.containing(player.getX() + direction.getStepX() * reach, player.getY() + 0.1, player.getZ() + direction.getStepZ() * reach);
    }

    private static boolean isSolid(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
