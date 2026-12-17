package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityFreeCameraState {
    public static final double DEFAULT_SPEED = 8.0;
    public static final double MIN_SPEED = 0.25;
    public static final double MAX_SPEED = 64.0;
    public static final double BOOST_MULTIPLIER = 4.0;
    public static final double SPEED_STEP_FACTOR = 1.25;
    public static final float LOOK_DEGREES_PER_PIXEL = 0.35F;
    private static final double MICROS_PER_SECOND = 1000000.0;
    private static final double MAX_ABSOLUTE_COORDINATE = 3.0E7;
    private final MinefinityFreeCameraState.Snapshot initial;
    private Vec3 position;
    private float yaw;
    private float pitch;
    private double speed;

    public MinefinityFreeCameraState(Vec3 position, float yaw, float pitch) {
        this(position, yaw, pitch, 8.0);
    }

    public MinefinityFreeCameraState(Vec3 position, float yaw, float pitch, double speed) {
        this.position = requireFinitePosition(position);
        this.yaw = wrapDegrees(requireFinite(yaw, "yaw"));
        this.pitch = clampPitch(requireFinite(pitch, "pitch"));
        this.speed = requireSpeed(speed);
        this.initial = this.snapshot();
    }

    public MinefinityFreeCameraState.Snapshot snapshot() {
        return new MinefinityFreeCameraState.Snapshot(this.position, this.yaw, this.pitch, this.speed);
    }

    public void advance(long deltaMicros, MinefinityFreeCameraState.MovementInput input) {
        if (deltaMicros < 0L) {
            throw new IllegalArgumentException("Camera delta must not be negative");
        }

        Objects.requireNonNull(input, "input");
        if (deltaMicros != 0L) {
            double forward = input.forward();
            double strafe = input.strafe();
            double vertical = input.vertical();
            double magnitudeSquared = forward * forward + strafe * strafe + vertical * vertical;
            if (magnitudeSquared != 0.0) {
                if (magnitudeSquared > 1.0) {
                    double inverseMagnitude = 1.0 / Math.sqrt(magnitudeSquared);
                    forward *= inverseMagnitude;
                    strafe *= inverseMagnitude;
                    vertical *= inverseMagnitude;
                }

                double yawRadians = Math.toRadians(this.yaw);
                double sinYaw = Math.sin(yawRadians);
                double cosYaw = Math.cos(yawRadians);
                double xDirection = -sinYaw * forward - cosYaw * strafe;
                double zDirection = cosYaw * forward - sinYaw * strafe;
                double appliedSpeed = this.speed * (input.boosted() ? 4.0 : 1.0);
                double distance = appliedSpeed * (deltaMicros / 1000000.0);
                this.position = new Vec3(
                    clampCoordinate(this.position.x + xDirection * distance),
                    clampCoordinate(this.position.y + vertical * distance),
                    clampCoordinate(this.position.z + zDirection * distance)
                );
            }
        }
    }

    public void rotate(double dragX, double dragY) {
        if (Double.isFinite(dragX) && Double.isFinite(dragY)) {
            this.yaw = wrapDegrees(this.yaw + dragX * 0.35F);
            this.pitch = clampPitch(this.pitch + (float)(dragY * 0.35F));
        }
    }

    public void adjustSpeed(double wheelSteps) {
        if (Double.isFinite(wheelSteps) && wheelSteps != 0.0) {
            double scaled = this.speed * Math.pow(1.25, wheelSteps);
            this.speed = Math.max(0.25, Math.min(64.0, scaled));
        }
    }

    public void reset() {
        this.position = this.initial.position();
        this.yaw = this.initial.yaw();
        this.pitch = this.initial.pitch();
        this.speed = this.initial.speed();
    }

    private static Vec3 requireFinitePosition(Vec3 position) {
        Objects.requireNonNull(position, "position");
        if (Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z)) {
            return new Vec3(clampCoordinate(position.x), clampCoordinate(position.y), clampCoordinate(position.z));
        } else {
            throw new IllegalArgumentException("Camera position must be finite");
        }
    }

    private static float requireFinite(float value, String name) {
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException("Camera " + name + " must be finite");
        } else {
            return value;
        }
    }

    private static double requireSpeed(double speed) {
        if (Double.isFinite(speed) && !(speed < 0.25) && !(speed > 64.0)) {
            return speed;
        } else {
            throw new IllegalArgumentException("Camera speed must be between 0.25 and 64.0");
        }
    }

    private static float wrapDegrees(double degrees) {
        double wrapped = degrees % 360.0;
        if (wrapped >= 180.0) {
            wrapped -= 360.0;
        }

        if (wrapped < -180.0) {
            wrapped += 360.0;
        }

        return (float)wrapped;
    }

    private static float clampPitch(float pitch) {
        return Math.max(-90.0F, Math.min(90.0F, pitch));
    }

    private static double clampCoordinate(double coordinate) {
        return Math.max(-3.0E7, Math.min(3.0E7, coordinate));
    }

    public record MovementInput(double forward, double strafe, double vertical, boolean boosted) {
        public static final MinefinityFreeCameraState.MovementInput ZERO = new MinefinityFreeCameraState.MovementInput(0.0, 0.0, 0.0, false);

        public MovementInput {
            requireAxis(forward, "forward");
            requireAxis(strafe, "strafe");
            requireAxis(vertical, "vertical");
        }

        private static void requireAxis(double value, String name) {
            if (!Double.isFinite(value) || value < -1.0 || value > 1.0) {
                throw new IllegalArgumentException("Camera " + name + " input must be between -1 and 1");
            }
        }
    }

    public record Snapshot(Vec3 position, float yaw, float pitch, double speed) {
        public Snapshot {
            Objects.requireNonNull(position, "position");
        }
    }
}
