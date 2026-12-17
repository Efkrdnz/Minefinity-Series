package net.efkrdnz.minefinityironman.suit.navigation;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;

public final class AutopilotSteering {
    public static final double APPROACH_RADIUS = 12.0;
    public static final double LANDING_RADIUS = 1.6;
    public static final double ARRIVAL_HORIZONTAL_TOLERANCE = 1.75;
    public static final double ARRIVAL_VERTICAL_TOLERANCE = 1.5;
    public static final double CRUISE_SPEED_CAP = 0.72;
    public static final double MAXIMUM_CRUISE_SPEED_CAP = 1.4;
    public static final double APPROACH_SPEED_CAP = 0.34;
    public static final double LANDING_SPEED_CAP = 0.16;
    private static final double TAKEOFF_SPEED = 0.32;
    private static final double APPROACH_HEIGHT = 3.0;

    private AutopilotSteering() {
    }

    public static AutopilotSteering.Guidance guide(AutopilotSteering.Input input) {
        Objects.requireNonNull(input, "input");
        AutopilotPhase phase = normalizePhase(input);
        boolean arrivalCandidate = isArrivalCandidate(input.position(), input.destination(), input.onGround());
        if (arrivalCandidate) {
            return new AutopilotSteering.Guidance(AutopilotPhase.LANDING, Vec3.ZERO, true);
        }

        Vec3 desired = switch (phase) {
            case TAKEOFF -> new Vec3(0.0, 0.32, 0.0);
            case CRUISE -> cruiseVelocity(input.position(), input.destination(), input.cruiseAltitude(), input.cruiseSpeedCap());
            case APPROACH -> approachVelocity(input.position(), input.destination());
            case LANDING -> landingVelocity(input.position(), input.destination());
        };

        double acceleration = switch (phase) {
            case TAKEOFF -> 0.1;
            case CRUISE -> cruiseAcceleration(input.cruiseSpeedCap());
            case APPROACH -> 0.08;
            case LANDING -> 0.06;
        };
        double cap = speedCap(phase, input.cruiseSpeedCap());
        Vec3 velocity = moveToward(input.velocity(), desired, acceleration);
        return new AutopilotSteering.Guidance(phase, clampLength(velocity, cap), false);
    }

    public static boolean isArrivalCandidate(Vec3 position, Vec3 destination, boolean onGround) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(destination, "destination");
        return onGround && horizontalDistance(position, destination) <= 1.75 && Math.abs(position.y - destination.y) <= 1.5;
    }

    public static double progressMetric(AutopilotPhase phase, Vec3 position, Vec3 destination, double cruiseAltitude) {
        return switch (phase) {
            case TAKEOFF -> Math.max(0.0, cruiseAltitude - position.y);
            case CRUISE -> horizontalDistance(position, destination);
            case APPROACH, LANDING -> position.distanceTo(destination);
        };
    }

    public static double speedCap(AutopilotPhase phase) {
        return speedCap(phase, 0.72);
    }

    public static double speedCap(AutopilotPhase phase, double cruiseSpeedCap) {
        return switch (phase) {
            case TAKEOFF -> 0.32;
            case CRUISE -> cruiseSpeedCap;
            case APPROACH -> 0.34;
            case LANDING -> 0.16;
        };
    }

    private static AutopilotPhase normalizePhase(AutopilotSteering.Input input) {
        AutopilotPhase phase = input.phase();
        double horizontal = horizontalDistance(input.position(), input.destination());
        if (phase == AutopilotPhase.TAKEOFF && input.position().y >= input.cruiseAltitude() - 0.75) {
            phase = horizontal > 12.0 ? AutopilotPhase.CRUISE : AutopilotPhase.APPROACH;
        }

        if (phase == AutopilotPhase.CRUISE && horizontal <= 12.0) {
            phase = AutopilotPhase.APPROACH;
        }

        if (phase == AutopilotPhase.APPROACH && horizontal <= 1.6 && input.position().y <= input.destination().y + 3.0 + 0.75) {
            phase = AutopilotPhase.LANDING;
        }

        return phase;
    }

    private static Vec3 cruiseVelocity(Vec3 position, Vec3 destination, double cruiseAltitude, double cruiseSpeedCap) {
        Vec3 waypoint = new Vec3(destination.x, cruiseAltitude, destination.z);
        Vec3 delta = waypoint.subtract(position);
        Vec3 horizontal = new Vec3(delta.x, 0.0, delta.z);
        Vec3 horizontalVelocity = horizontal.lengthSqr() < 1.0E-6 ? Vec3.ZERO : horizontal.normalize().scale(cruiseSpeedCap);
        double vertical = Math.clamp(delta.y * 0.12, -0.2, 0.2);
        return clampLength(horizontalVelocity.add(0.0, vertical, 0.0), cruiseSpeedCap);
    }

    private static double cruiseAcceleration(double cruiseSpeedCap) {
        double range = 0.6799999999999999;
        double ratio = Math.clamp((cruiseSpeedCap - 0.72) / range, 0.0, 1.0);
        return 0.08 + ratio * 0.06;
    }

    private static Vec3 approachVelocity(Vec3 position, Vec3 destination) {
        Vec3 waypoint = destination.add(0.0, 3.0, 0.0);
        Vec3 delta = waypoint.subtract(position);
        Vec3 horizontal = new Vec3(delta.x, 0.0, delta.z);
        double horizontalSpeed = Math.clamp(horizontal.length() * 0.07, 0.0, 0.34);
        Vec3 horizontalVelocity = horizontal.lengthSqr() < 1.0E-6 ? Vec3.ZERO : horizontal.normalize().scale(horizontalSpeed);
        double vertical = Math.clamp(delta.y * 0.1, -0.18, 0.18);
        return clampLength(horizontalVelocity.add(0.0, vertical, 0.0), 0.34);
    }

    private static Vec3 landingVelocity(Vec3 position, Vec3 destination) {
        Vec3 horizontal = new Vec3(destination.x - position.x, 0.0, destination.z - position.z);
        double horizontalSpeed = Math.clamp(horizontal.length() * 0.08, 0.0, 0.1);
        Vec3 horizontalVelocity = horizontal.lengthSqr() < 1.0E-6 ? Vec3.ZERO : horizontal.normalize().scale(horizontalSpeed);
        double vertical = Math.clamp((destination.y - position.y) * 0.08, -0.12, 0.12);
        if (Math.abs(vertical) < 0.045) {
            vertical = destination.y <= position.y ? -0.045 : 0.045;
        }

        return clampLength(horizontalVelocity.add(0.0, vertical, 0.0), 0.16);
    }

    private static Vec3 moveToward(Vec3 current, Vec3 desired, double maximumDelta) {
        Vec3 delta = desired.subtract(current);
        return delta.lengthSqr() <= maximumDelta * maximumDelta ? desired : current.add(delta.normalize().scale(maximumDelta));
    }

    private static Vec3 clampLength(Vec3 value, double maximum) {
        return value.lengthSqr() <= maximum * maximum ? value : value.normalize().scale(maximum);
    }

    private static double horizontalDistance(Vec3 first, Vec3 second) {
        double x = first.x - second.x;
        double z = first.z - second.z;
        return Math.sqrt(x * x + z * z);
    }

    public record Guidance(AutopilotPhase phase, Vec3 velocity, boolean arrivalCandidate) {
        public Guidance {
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(velocity, "velocity");
        }
    }

    public record Input(AutopilotPhase phase, Vec3 position, Vec3 velocity, Vec3 destination, double cruiseAltitude, boolean onGround, double cruiseSpeedCap) {
        public Input(AutopilotPhase phase, Vec3 position, Vec3 velocity, Vec3 destination, double cruiseAltitude, boolean onGround, double cruiseSpeedCap) {
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(velocity, "velocity");
            Objects.requireNonNull(destination, "destination");
            if (!Double.isFinite(cruiseAltitude)) {
                throw new IllegalArgumentException("Cruise altitude must be finite");
            }

            if (Double.isFinite(cruiseSpeedCap) && !(cruiseSpeedCap < 0.72) && !(cruiseSpeedCap > 1.4)) {
                this.phase = phase;
                this.position = position;
                this.velocity = velocity;
                this.destination = destination;
                this.cruiseAltitude = cruiseAltitude;
                this.onGround = onGround;
                this.cruiseSpeedCap = cruiseSpeedCap;
            } else {
                throw new IllegalArgumentException("Cruise speed cap is outside suit limits");
            }
        }

        public Input(AutopilotPhase phase, Vec3 position, Vec3 velocity, Vec3 destination, double cruiseAltitude, boolean onGround) {
            this(phase, position, velocity, destination, cruiseAltitude, onGround, 0.72);
        }
    }
}
