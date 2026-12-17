package net.efkrdnz.minefinityironman.client.suit;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.minecraft.Util;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

public final class FlightAnimationState {
    private static final Map<Integer, FlightAnimationState.SmoothedPose> POSES = new HashMap<>();

    private FlightAnimationState() {
    }

    public static FlightAnimationState.FlightPose sample(AbstractClientPlayer player) {
        SuitStatePayload state = IronManClientState.state(player.getId());
        FlightAnimationState.SmoothedPose pose = POSES.computeIfAbsent(player.getId(), ignored -> new FlightAnimationState.SmoothedPose(player.getYRot()));
        return pose.update(player, state);
    }

    public static void clear() {
        POSES.clear();
    }

    public record FlightPose(
        boolean active, float pitchDegrees, float rollDegrees, float speedRatio, float forwardInput, float strafeInput, float verticalInput
    ) {
        private static final FlightAnimationState.FlightPose INACTIVE = new FlightAnimationState.FlightPose(false, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    private static final class SmoothedPose {
        private long lastMillis = Util.getMillis();
        private float pitch;
        private float roll;
        private float speed;
        private float lastYaw;

        private SmoothedPose(float yaw) {
            this.lastYaw = yaw;
        }

        private FlightAnimationState.FlightPose update(AbstractClientPlayer player, SuitStatePayload state) {
            long now = Util.getMillis();
            float seconds = Math.clamp((float)(now - this.lastMillis) / 1000.0F, 0.0F, 0.1F);
            this.lastMillis = now;
            float response = 1.0F - (float)Math.exp(-9.0F * seconds);
            boolean active = state != null && (state.flightEnabled() || state.landingAssist());
            float actualSpeed = (float)player.getDeltaMovement().length();
            float targetSpeed = active ? Math.clamp(actualSpeed / 1.4F, 0.0F, 1.0F) : 0.0F;
            float forward = active ? state.forwardInput() : 0.0F;
            float strafe = active ? state.strafeInput() : 0.0F;
            float vertical = active ? state.verticalInput() : 0.0F;
            float targetPitch = 0.0F;
            float targetRoll = 0.0F;
            if (active) {
                if (state.landingAssist()) {
                    targetPitch = 12.0F;
                } else if (forward < 0.0F) {
                    targetPitch = -18.0F;
                } else if (!(forward > 0.0F) && !(targetSpeed > 0.08F)) {
                    targetPitch = 5.0F;
                } else {
                    targetPitch = 10.0F + 68.0F * targetSpeed;
                }

                float yawDelta = Mth.wrapDegrees(player.getYRot() - this.lastYaw);
                targetRoll = Mth.clamp(strafe * 20.0F - yawDelta * 1.35F * Math.max(0.2F, targetSpeed), -35.0F, 35.0F);
            }

            this.lastYaw = player.getYRot();
            this.pitch = Mth.lerp(response, this.pitch, targetPitch);
            this.roll = Mth.lerp(response, this.roll, targetRoll);
            this.speed = Mth.lerp(response, this.speed, targetSpeed);
            return !active && Math.abs(this.pitch) < 0.05F && Math.abs(this.roll) < 0.05F
                ? FlightAnimationState.FlightPose.INACTIVE
                : new FlightAnimationState.FlightPose(active || this.speed > 0.01F, this.pitch, this.roll, this.speed, forward, strafe, vertical);
        }
    }
}
