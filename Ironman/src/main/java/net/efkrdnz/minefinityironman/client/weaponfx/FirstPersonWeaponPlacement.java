package net.efkrdnz.minefinityironman.client.weaponfx;

import net.minecraft.world.phys.Vec3;

final class FirstPersonWeaponPlacement {
    private static final double HORIZONTAL_NDC = 0.64;
    private static final double VERTICAL_NDC = -0.52;
    private static final double VIEW_DEPTH = 0.64;

    private FirstPersonWeaponPlacement() {
    }

    static FirstPersonWeaponPlacement.Placement resolve(
        Vec3 cameraPosition,
        Vec3 cameraRight,
        Vec3 cameraUp,
        Vec3 cameraForward,
        boolean rightArm,
        float horizontalProjectionScale,
        float verticalProjectionScale,
        int guiHeight
    ) {
        if (valid(cameraPosition) && valid(cameraRight) && valid(cameraUp) && valid(cameraForward)) {
            if (!Float.isFinite(horizontalProjectionScale)
                || Math.abs(horizontalProjectionScale) <= 1.0E-6F
                || !Float.isFinite(verticalProjectionScale)
                || Math.abs(verticalProjectionScale) <= 1.0E-6F) {
                throw new IllegalArgumentException("Projection scales must be finite and non-zero");
            }

            if (guiHeight <= 0) {
                throw new IllegalArgumentException("GUI height must be positive");
            }

            double side = rightArm ? 1.0 : -1.0;
            double horizontal = side * 0.64 * 0.64 / Math.abs(horizontalProjectionScale);
            double vertical = -0.33280000000000004 / Math.abs(verticalProjectionScale);
            Vec3 anchor = cameraPosition.add(cameraForward.scale(0.64)).add(cameraRight.scale(horizontal)).add(cameraUp.scale(vertical));
            double worldUnitsPerGuiPixel = 1.28 / (Math.abs(verticalProjectionScale) * guiHeight);
            return new FirstPersonWeaponPlacement.Placement(anchor, worldUnitsPerGuiPixel, 0.64);
        } else {
            throw new IllegalArgumentException("Camera basis must be finite");
        }
    }

    static double horizontalNdc() {
        return 0.64;
    }

    static double verticalNdc() {
        return -0.52;
    }

    private static boolean valid(Vec3 vector) {
        return vector != null && Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }

    record Placement(Vec3 anchor, double worldUnitsPerGuiPixel, double viewDepth) {
        double radiusForGuiPixels(double pixels) {
            return Math.max(0.0, pixels) * this.worldUnitsPerGuiPixel;
        }
    }
}
