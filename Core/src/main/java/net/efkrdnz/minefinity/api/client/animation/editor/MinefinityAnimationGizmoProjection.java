package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.Objects;
import java.util.Optional;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@Internal
public final class MinefinityAnimationGizmoProjection {
    private static final float MIN_CLIP_W = 1.0E-5F;

    private MinefinityAnimationGizmoProjection() {
    }

    public static Optional<MinefinityAnimationGizmoProjection.ScreenPoint> project(
        Matrix4f localToRender, Matrix4f modelView, Matrix4f projection, int screenWidth, int screenHeight
    ) {
        return project(localToRender, modelView, projection, screenWidth, screenHeight, 0.0F, 0.0F, 0.0F);
    }

    public static Optional<MinefinityAnimationGizmoProjection.ScreenPoint> project(
        Matrix4f localToRender, Matrix4f modelView, Matrix4f projection, int screenWidth, int screenHeight, float localX, float localY, float localZ
    ) {
        Objects.requireNonNull(localToRender, "localToRender");
        Objects.requireNonNull(modelView, "modelView");
        Objects.requireNonNull(projection, "projection");
        if (screenWidth > 0 && screenHeight > 0) {
            Vector4f clip = new Vector4f(localX, localY, localZ, 1.0F);
            localToRender.transform(clip);
            modelView.transform(clip);
            projection.transform(clip);
            if (Float.isFinite(clip.x) && Float.isFinite(clip.y) && Float.isFinite(clip.w) && !(clip.w <= 1.0E-5F)) {
                double normalizedX = clip.x / clip.w;
                double normalizedY = clip.y / clip.w;
                double screenX = (normalizedX + 1.0) * 0.5 * screenWidth;
                double screenY = (1.0 - normalizedY) * 0.5 * screenHeight;
                return Double.isFinite(screenX) && Double.isFinite(screenY)
                    ? Optional.of(new MinefinityAnimationGizmoProjection.ScreenPoint(screenX, screenY))
                    : Optional.empty();
            } else {
                return Optional.empty();
            }
        } else {
            throw new IllegalArgumentException("Projection dimensions must be positive");
        }
    }

    public record ScreenPoint(double x, double y) {
    }
}
