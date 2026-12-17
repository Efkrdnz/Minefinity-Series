package net.efkrdnz.minefinityspiderman.server;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class WebAimAssist {
    private WebAimAssist() {
    }

    public static Vec3 findAnchor(
        ServerLevel level, ServerPlayer player, double range, double webRadius, double snapRadius, double snapStep, double minDistance
    ) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult directHit = level.clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.NONE, player));
        Vec3 blockPoint = directHit.getType() == Type.BLOCK ? directHit.getLocation() : null;
        Vec3 linePoint = WebLinkHandler.raycastLinePoint(level, eye, blockPoint == null ? end : blockPoint, webRadius);
        if (linePoint != null) {
            return linePoint;
        } else {
            return blockPoint != null ? blockPoint : snapToNearbySurface(level, player, eye, look, range, snapRadius, snapStep, minDistance);
        }
    }

    private static Vec3 snapToNearbySurface(
        ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 look, double range, double snapRadius, double snapStep, double minDistance
    ) {
        Vec3 direction = look.normalize();
        double bestScore = Double.MAX_VALUE;
        Vec3 bestAnchor = null;
        Set<Long> checked = new HashSet<>();
        int radius = (int)Math.ceil(snapRadius);
        double distance = minDistance + 2.0;

        while (distance <= range) {
            BlockPos base = BlockPos.containing(eye.add(direction.scale(distance)));

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        BlockPos position = base.offset(dx, dy, dz);
                        if (checked.add(position.asLong()) && level.isLoaded(position)) {
                            BlockState blockState = level.getBlockState(position);
                            if (!blockState.isAir() && !blockState.getCollisionShape(level, position).isEmpty()) {
                                Vec3 center = Vec3.atCenterOf(position);
                                double alongRay = center.subtract(eye).dot(direction);
                                if (!(alongRay < minDistance) && !(alongRay > range)) {
                                    double rayDistance = center.distanceTo(eye.add(direction.scale(alongRay)));
                                    if (!(rayDistance > snapRadius)) {
                                        BlockHitResult visibility = level.clip(new ClipContext(eye, center, Block.COLLIDER, Fluid.NONE, player));
                                        if (visibility.getType() == Type.BLOCK && visibility.getBlockPos().equals(position)) {
                                            double score = rayDistance * 10.0 + alongRay * 0.035;
                                            if (score < bestScore) {
                                                bestScore = score;
                                                bestAnchor = visibility.getLocation();
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            distance += snapStep;
        }

        return bestAnchor;
    }
}
