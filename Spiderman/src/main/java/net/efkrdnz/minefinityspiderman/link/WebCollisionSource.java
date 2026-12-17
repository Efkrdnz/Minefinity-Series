package net.efkrdnz.minefinityspiderman.link;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WebCollisionSource {
    private static final double THICKNESS = 0.09;
    private static final WebCollisionSource.Provider EMPTY = (level, box) -> List.of();
    private static WebCollisionSource.Provider serverProvider = EMPTY;
    private static WebCollisionSource.Provider clientProvider = EMPTY;

    private WebCollisionSource() {
    }

    public static void setServerProvider(WebCollisionSource.Provider provider) {
        serverProvider = provider == null ? EMPTY : provider;
    }

    public static void setClientProvider(WebCollisionSource.Provider provider) {
        clientProvider = provider == null ? EMPTY : provider;
    }

    public static List<VoxelShape> shapes(Level level, AABB box) {
        if (level != null && box != null) {
            List<WebRope> ropes = (level.isClientSide ? clientProvider : serverProvider).ropes(level, box);
            if (ropes.isEmpty()) {
                return List.of();
            }

            List<VoxelShape> shapes = new ArrayList<>();

            for (WebRope rope : ropes) {
                addSegments(rope, box, shapes);
            }

            return shapes;
        } else {
            return List.of();
        }
    }

    private static void addSegments(WebRope rope, AABB box, List<VoxelShape> shapes) {
        for (int index = 0; index < rope.pointCount() - 1; index++) {
            Vec3 start = rope.point(index);
            Vec3 end = rope.point(index + 1);
            AABB segment = new AABB(
                Math.min(start.x, end.x) - 0.09,
                Math.min(start.y, end.y) - 0.09,
                Math.min(start.z, end.z) - 0.09,
                Math.max(start.x, end.x) + 0.09,
                Math.max(start.y, end.y) + 0.09,
                Math.max(start.z, end.z) + 0.09
            );
            if (segment.intersects(box)) {
                shapes.add(Shapes.create(segment));
            }
        }
    }

    public static AABB bounds(WebRope rope) {
        Vec3 first = rope.point(0);
        double minX = first.x;
        double minY = first.y;
        double minZ = first.z;
        double maxX = first.x;
        double maxY = first.y;
        double maxZ = first.z;

        for (int index = 1; index < rope.pointCount(); index++) {
            Vec3 point = rope.point(index);
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }

        return new AABB(minX - 0.09, minY - 0.09, minZ - 0.09, maxX + 0.09, maxY + 0.09, maxZ + 0.09);
    }

    @FunctionalInterface
    public interface Provider {
        List<WebRope> ropes(Level var1, AABB var2);
    }
}
