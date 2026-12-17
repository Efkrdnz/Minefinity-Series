package net.efkrdnz.minefinityspiderman.link;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;

public final class WebLine {
    public static final int LIFETIME_TICKS = 1200;
    private static final double MIN_REST_LENGTH = 1.4;
    private static final double CONTRACT_PER_TICK = 0.035;
    private final int id;
    private final UUID owner;
    private final WebAnchor start;
    private final WebAnchor end;
    private final boolean symbiote;
    private double restLength;
    private int remainingTicks = 1200;
    private WebRope rope;

    public WebLine(int id, UUID owner, WebAnchor start, WebAnchor end, double restLength, boolean symbiote) {
        this.id = id;
        this.owner = owner;
        this.start = start;
        this.end = end;
        this.restLength = restLength;
        this.symbiote = symbiote;
    }

    public boolean symbiote() {
        return this.symbiote;
    }

    public int id() {
        return this.id;
    }

    public UUID owner() {
        return this.owner;
    }

    public WebAnchor start() {
        return this.start;
    }

    public WebAnchor end() {
        return this.end;
    }

    public double restLength() {
        return this.restLength;
    }

    public int remainingTicks() {
        return this.remainingTicks;
    }

    public boolean isExpired() {
        return this.remainingTicks <= 0;
    }

    public void age() {
        this.remainingTicks--;
    }

    public boolean reelsTogether() {
        return this.start instanceof WebAnchor.OnEntity && this.end instanceof WebAnchor.OnEntity;
    }

    public void contract() {
        this.restLength = Math.max(1.4, this.restLength - 0.035);
    }

    public boolean simulate(WebAnchorContext context) {
        Vec3 startPoint = this.start.position(context);
        Vec3 endPoint = this.end.position(context);
        if (startPoint != null && endPoint != null) {
            if (this.rope == null) {
                this.rope = new WebRope(startPoint, endPoint, this.restLength);
            }

            this.rope.simulate(startPoint, endPoint, this.restLength);
            return true;
        } else {
            return false;
        }
    }

    public WebRope rope() {
        return this.rope;
    }

    public Vec3 sample(double t) {
        return this.rope == null ? null : this.rope.sample(t);
    }
}
