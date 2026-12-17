package net.efkrdnz.minefinityironman.entity;

final class MissileGuidance {
    private static final double EPSILON = 1.0E-9;

    private MissileGuidance() {
    }

    static MissileGuidance.Vector3 interceptPoint(
        MissileGuidance.Vector3 missilePosition,
        MissileGuidance.Vector3 targetPosition,
        MissileGuidance.Vector3 targetVelocity,
        double missileSpeed,
        double maximumLeadTicks
    ) {
        if (!missilePosition.isFinite()) {
            return targetPosition.isFinite() ? targetPosition : MissileGuidance.Vector3.ZERO;
        }

        if (!targetPosition.isFinite()) {
            return missilePosition;
        }

        if (!targetVelocity.isFinite()) {
            return targetPosition;
        }

        MissileGuidance.Vector3 relativePosition = targetPosition.subtract(missilePosition);
        double leadTicks = interceptTime(relativePosition, targetVelocity, missileSpeed, maximumLeadTicks);
        return targetPosition.add(targetVelocity.scale(leadTicks));
    }

    static double interceptTime(MissileGuidance.Vector3 relativePosition, MissileGuidance.Vector3 targetVelocity, double missileSpeed, double maximumLeadTicks) {
        if (relativePosition.isFinite()
            && targetVelocity.isFinite()
            && Double.isFinite(missileSpeed)
            && !(missileSpeed <= 1.0E-9)
            && Double.isFinite(maximumLeadTicks)
            && !(maximumLeadTicks <= 0.0)) {
            double distanceSquared = relativePosition.lengthSquared();
            if (distanceSquared <= 1.0E-9) {
                return 0.0;
            }

            double a = targetVelocity.lengthSquared() - missileSpeed * missileSpeed;
            double b = 2.0 * relativePosition.dot(targetVelocity);
            double c = distanceSquared;
            double intercept = Double.NaN;
            if (Math.abs(a) <= 1.0E-9) {
                if (Math.abs(b) > 1.0E-9) {
                    double candidate = -c / b;
                    if (candidate > 0.0) {
                        intercept = candidate;
                    }
                }
            } else {
                double discriminant = b * b - 4.0 * a * c;
                if (discriminant >= 0.0 && Double.isFinite(discriminant)) {
                    double root = Math.sqrt(discriminant);
                    double first = (-b - root) / (2.0 * a);
                    double second = (-b + root) / (2.0 * a);
                    intercept = earliestPositive(first, second);
                }
            }

            if (!Double.isFinite(intercept) || intercept <= 0.0) {
                intercept = Math.sqrt(distanceSquared) / missileSpeed;
            }

            return Math.clamp(intercept, 0.0, maximumLeadTicks);
        } else {
            return 0.0;
        }
    }

    static MissileGuidance.Vector3 turnToward(MissileGuidance.Vector3 currentHeading, MissileGuidance.Vector3 desiredHeading, double maximumTurnRadians) {
        MissileGuidance.Vector3 current = currentHeading.normalize();
        MissileGuidance.Vector3 desired = desiredHeading.normalize();
        if (current.lengthSquared() <= 1.0E-9) {
            return desired;
        }

        if (desired.lengthSquared() <= 1.0E-9) {
            return current;
        }

        double turnLimit = Double.isFinite(maximumTurnRadians) ? Math.clamp(maximumTurnRadians, 0.0, Math.PI) : 0.0;
        double dot = Math.clamp(current.dot(desired), -1.0, 1.0);
        double angle = Math.acos(dot);
        if (angle <= turnLimit + 1.0E-9) {
            return desired;
        }

        if (turnLimit <= 1.0E-9) {
            return current;
        }

        MissileGuidance.Vector3 perpendicular = desired.subtract(current.scale(dot));
        if (perpendicular.lengthSquared() <= 1.0E-9) {
            MissileGuidance.Vector3 axis = Math.abs(current.x()) < 0.75
                ? new MissileGuidance.Vector3(1.0, 0.0, 0.0)
                : new MissileGuidance.Vector3(0.0, 1.0, 0.0);
            perpendicular = axis.subtract(current.scale(current.dot(axis)));
        }

        perpendicular = perpendicular.normalize();
        return current.scale(Math.cos(turnLimit)).add(perpendicular.scale(Math.sin(turnLimit))).normalize();
    }

    private static double earliestPositive(double first, double second) {
        boolean firstValid = Double.isFinite(first) && first > 0.0;
        boolean secondValid = Double.isFinite(second) && second > 0.0;
        if (firstValid && secondValid) {
            return Math.min(first, second);
        } else if (firstValid) {
            return first;
        } else {
            return secondValid ? second : Double.NaN;
        }
    }

    record Vector3(double x, double y, double z) {
        private static final MissileGuidance.Vector3 ZERO = new MissileGuidance.Vector3(0.0, 0.0, 0.0);

        MissileGuidance.Vector3 add(MissileGuidance.Vector3 other) {
            return new MissileGuidance.Vector3(this.x + other.x, this.y + other.y, this.z + other.z);
        }

        MissileGuidance.Vector3 subtract(MissileGuidance.Vector3 other) {
            return new MissileGuidance.Vector3(this.x - other.x, this.y - other.y, this.z - other.z);
        }

        MissileGuidance.Vector3 scale(double factor) {
            return new MissileGuidance.Vector3(this.x * factor, this.y * factor, this.z * factor);
        }

        double dot(MissileGuidance.Vector3 other) {
            return this.x * other.x + this.y * other.y + this.z * other.z;
        }

        double lengthSquared() {
            return this.dot(this);
        }

        MissileGuidance.Vector3 normalize() {
            double lengthSquared = this.lengthSquared();
            return Double.isFinite(lengthSquared) && !(lengthSquared <= 1.0E-9) ? this.scale(1.0 / Math.sqrt(lengthSquared)) : ZERO;
        }

        boolean isFinite() {
            return Double.isFinite(this.x) && Double.isFinite(this.y) && Double.isFinite(this.z);
        }
    }
}
