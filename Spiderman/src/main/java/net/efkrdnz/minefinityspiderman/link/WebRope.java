package net.efkrdnz.minefinityspiderman.link;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class WebRope {
    private static final int MIN_POINTS = 6;
    private static final int MAX_POINTS = 24;
    private static final double POINTS_PER_BLOCK = 1.4;
    private static final double DAMPING = 0.55;
    private static final double STRAIGHTEN = 0.42;
    private static final int DEFAULT_ITERATIONS = 6;
    private static final double SETTLE_EPSILON = 0.002;
    private static final int SETTLE_TICKS = 8;
    private final Vec3[] points;
    private final Vec3[] previous;
    private int stillTicks;
    private boolean settled;

    public WebRope(Vec3 start, Vec3 end, double restLength) {
        int count = Mth.clamp((int)(restLength * 1.4), 6, 24);
        this.points = new Vec3[count];
        this.previous = new Vec3[count];

        for (int index = 0; index < count; index++) {
            Vec3 seeded = start.lerp(end, (double)index / (count - 1));
            this.points[index] = seeded;
            this.previous[index] = seeded;
        }
    }

    public int pointCount() {
        return this.points.length;
    }

    public Vec3 point(int index) {
        return this.points[Mth.clamp(index, 0, this.points.length - 1)];
    }

    public Vec3 sample(double t) {
        double clamped = Mth.clamp(t, 0.0, 1.0) * (this.points.length - 1);
        int index = (int)clamped;
        return index >= this.points.length - 1 ? this.points[this.points.length - 1] : this.points[index].lerp(this.points[index + 1], clamped - index);
    }

    public double span() {
        return this.points[0].distanceTo(this.points[this.points.length - 1]);
    }

    public void simulate(Vec3 start, Vec3 end, double restLength) {
        this.simulate(start, end, restLength, 6);
    }

    public boolean isSettled() {
        return this.settled;
    }

    public void disturb() {
        this.settled = false;
        this.stillTicks = 0;
    }

    public void simulate(Vec3 start, Vec3 end, double restLength, int iterations) {
        if (this.settled) {
            if (!(this.points[0].distanceToSqr(start) > 1.0E-6) && !(this.points[this.points.length - 1].distanceToSqr(end) > 1.0E-6)) {
                return;
            }

            this.disturb();
        }

        double moved = this.integrate(start, end);
        double segmentLength = Math.max(restLength, start.distanceTo(end)) / (this.points.length - 1);

        for (int pass = 0; pass < iterations; pass++) {
            this.points[0] = start;
            this.points[this.points.length - 1] = end;
            this.relax(segmentLength);
        }

        this.points[0] = start;
        this.points[this.points.length - 1] = end;
        this.stillTicks = moved < 0.002 ? this.stillTicks + 1 : 0;
        if (this.stillTicks >= 8) {
            this.settled = true;
        }
    }

    private double integrate(Vec3 start, Vec3 end) {
        double moved = 0.0;
        int last = this.points.length - 1;

        for (int index = 1; index < last; index++) {
            Vec3 current = this.points[index];
            Vec3 velocity = current.subtract(this.previous[index]).scale(0.55);
            this.previous[index] = current;
            Vec3 straight = start.lerp(end, (double)index / last);
            Vec3 restoring = straight.subtract(current).scale(0.42);
            this.points[index] = current.add(velocity).add(restoring);
            moved = Math.max(moved, this.points[index].distanceTo(current));
        }

        return moved;
    }

    private void relax(double segmentLength) {
        for (int index = 0; index < this.points.length - 1; index++) {
            Vec3 first = this.points[index];
            Vec3 second = this.points[index + 1];
            Vec3 delta = second.subtract(first);
            double distance = delta.length();
            if (!(distance < 1.0E-6)) {
                double error = (distance - segmentLength) / distance;
                Vec3 correction = delta.scale(error * 0.5);
                this.points[index] = first.add(correction);
                this.points[index + 1] = second.subtract(correction);
            }
        }
    }
}
