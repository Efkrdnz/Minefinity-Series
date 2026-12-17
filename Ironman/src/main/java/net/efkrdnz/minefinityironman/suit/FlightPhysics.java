package net.efkrdnz.minefinityironman.suit;

import net.minecraft.world.phys.Vec3;

public final class FlightPhysics {
    private static final double[] SPEED_LIMITS = new double[]{0.25, 0.5, 0.75, 1.0};

    private FlightPhysics() {
    }

    public static Vec3 nextVelocity(
        Vec3 current,
        float yaw,
        float pitch,
        FlightMode mode,
        int speedStep,
        byte forwardInput,
        byte strafeInput,
        byte verticalInput,
        boolean boost,
        boolean autoHover,
        boolean rescueHover,
        float reactorLoad
    ) {
        double limiter = SPEED_LIMITS[Math.clamp(speedStep, 0, SPEED_LIMITS.length - 1)];

        double baseSpeed = switch (mode) {
            case PRECISION -> 0.25;
            case HOVER -> 0.45;
            case CRUISE -> 0.9;
        };
        if (boost && mode == FlightMode.CRUISE && reactorLoad < 90.0F) {
            baseSpeed = 1.4;
        }

        if (rescueHover) {
            baseSpeed = Math.min(baseSpeed, 0.32);
        }

        double maximumSpeed = baseSpeed * limiter;
        Vec3 forward = mode == FlightMode.CRUISE ? Vec3.directionFromRotation(pitch, yaw).normalize() : Vec3.directionFromRotation(0.0F, yaw).normalize();
        Vec3 right = Vec3.directionFromRotation(0.0F, yaw + 90.0F).normalize();
        Vec3 desired = forward.scale(forwardInput).add(right.scale(strafeInput));
        if (mode != FlightMode.CRUISE) {
            desired = new Vec3(desired.x, 0.0, desired.z);
        }

        if (desired.lengthSqr() > 1.0) {
            desired = desired.normalize();
        }

        desired = desired.scale(maximumSpeed);
        double verticalSpeed = mode == FlightMode.PRECISION ? 0.18 : 0.32;
        desired = desired.add(0.0, verticalInput * verticalSpeed * limiter, 0.0);
        boolean hasInput = forwardInput != 0 || strafeInput != 0 || verticalInput != 0;
        if (!hasInput && !autoHover) {
            desired = current.scale(0.985);
        }

        double response = hasInput ? (mode == FlightMode.PRECISION ? 0.32 : 0.2) : (autoHover ? 0.38 : 0.1);
        return current.lerp(desired, response);
    }

    public static int speedPercent(int speedStep) {
        return (int)Math.round(SPEED_LIMITS[Math.clamp(speedStep, 0, SPEED_LIMITS.length - 1)] * 100.0);
    }
}
