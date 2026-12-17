package net.efkrdnz.minefinityspiderman.client.wall;

import java.util.HashMap;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.wall.WallMoveSnapshot;
import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WallAnimationState {
    private static final float EASE = 0.25F;
    private static final double IDLE_SPEED = 0.045;
    private static final double RUN_SPEED = 0.24;
    private static final float CRAWL_CYCLE = 3.0F;
    private static final float RUN_CYCLE = 3.6F;
    private static final double AIM_SPEED = 0.035;
    private static final Map<Integer, WallAnimationState.Anim> ANIMS = new HashMap<>();

    private WallAnimationState() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ANIMS.clear();
        } else {
            for (Player player : minecraft.level.players()) {
                ANIMS.computeIfAbsent(player.getId(), ignored -> new WallAnimationState.Anim()).tick(player);
            }

            ANIMS.entrySet().removeIf(entry -> {
                WallAnimationState.Anim anim = entry.getValue();
                boolean gone = minecraft.level.getEntity(entry.getKey()) == null;
                return gone || anim.isIdle();
            });
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        ANIMS.clear();
    }

    public static WallAnimationState.Anim of(Player player) {
        WallAnimationState.Anim anim = player == null ? null : ANIMS.get(player.getId());
        return anim != null && !anim.isIdle() ? anim : null;
    }

    public static final class Anim {
        private float cling;
        private float prevCling;
        private float ceiling;
        private float prevCeiling;
        private float runAlong;
        private float prevRunAlong;
        private float runUp;
        private float prevRunUp;
        private float idle;
        private float prevIdle;
        private float running;
        private float prevRunning;
        private float side;
        private float prevSide;
        private float wallYaw;
        private float prevWallYaw;
        private float crawlAngle;
        private float prevCrawlAngle;
        private float aim;
        private float prevAim;
        private float phase;
        private float phaseSpeed;
        private Vec3 lastPosition = Vec3.ZERO;
        private boolean hasPosition;

        private void tick(Player player) {
            this.prevCling = this.cling;
            this.prevCeiling = this.ceiling;
            this.prevRunAlong = this.runAlong;
            this.prevRunUp = this.runUp;
            this.prevIdle = this.idle;
            this.prevRunning = this.running;
            this.prevSide = this.side;
            this.prevWallYaw = this.wallYaw;
            this.prevCrawlAngle = this.crawlAngle;
            this.prevAim = this.aim;
            WallMoveSnapshot snapshot = player.getData(SpidermanAttachments.WALL_MOVE.get());
            WallMoveState state = snapshot.state();
            this.cling = ease(this.cling, state == WallMoveState.CLING);
            this.ceiling = ease(this.ceiling, state == WallMoveState.CEILING);
            this.runAlong = ease(this.runAlong, state == WallMoveState.RUN_ALONG);
            this.runUp = ease(this.runUp, state == WallMoveState.RUN_UP);
            Vec3 position = player.position();
            double speed = this.hasPosition ? Math.min(position.subtract(this.lastPosition).length(), 1.0) : 0.0;
            this.idle = ease(this.idle, state == WallMoveState.CLING && speed < 0.045);
            this.running = ease(this.running, state.isActive() && speed >= 0.24);
            float cycle = Mth.lerp(this.running, 3.0F, 3.6F);
            this.phaseSpeed = state.isActive() && speed > 0.01 ? (float)speed * cycle : 0.0F;
            this.phase += this.phaseSpeed;
            Direction wall = snapshot.wallDirection();
            if (wall != null) {
                this.wallYaw = approachDegrees(this.wallYaw, wall.toYRot());
                Vec3 motion = position.subtract(this.lastPosition);
                Vec3 normal = new Vec3(-wall.getStepX(), 0.0, -wall.getStepZ());
                Vec3 along = normal.cross(new Vec3(0.0, 1.0, 0.0));
                double across = motion.x * along.x + motion.z * along.z;
                double planar = Math.sqrt(across * across + motion.y * motion.y);
                if (this.hasPosition && planar > 0.035) {
                    this.crawlAngle = approachDegrees(this.crawlAngle, (float)Math.toDegrees(Math.atan2(across, motion.y)));
                    this.aim = ease(this.aim, 1.0F, 0.25F);
                } else {
                    this.aim = ease(this.aim, 0.0F, 0.25F);
                }

                float bodyYaw = player.yBodyRot * (float) (Math.PI / 180.0);
                Vec3 right = new Vec3(-Mth.cos(bodyYaw), 0.0, -Mth.sin(bodyYaw));
                double dot = right.x * wall.getStepX() + right.z * wall.getStepZ();
                this.side = ease(this.side, state == WallMoveState.RUN_ALONG ? (float)Math.signum(dot) : 0.0F, 0.25F);
            } else {
                this.side = ease(this.side, 0.0F, 0.25F);
                this.aim = ease(this.aim, 0.0F, 0.25F);
            }

            this.lastPosition = position;
            this.hasPosition = true;
        }

        private static float ease(float current, boolean on) {
            return ease(current, on ? 1.0F : 0.0F, 0.25F);
        }

        private static float ease(float current, float target, float step) {
            float next = Mth.lerp(step, current, target);
            return Math.abs(next - target) < 0.005F ? target : next;
        }

        private static float approachDegrees(float current, float target) {
            return Mth.wrapDegrees(current + Mth.clamp(Mth.degreesDifference(current, target), -25.0F, 25.0F));
        }

        private boolean isIdle() {
            return this.cling <= 0.0F && this.ceiling <= 0.0F && this.runAlong <= 0.0F && this.runUp <= 0.0F && Math.abs(this.side) <= 0.0F && this.aim <= 0.0F;
        }

        public float cling(float partialTick) {
            return Mth.lerp(partialTick, this.prevCling, this.cling);
        }

        public float ceiling(float partialTick) {
            return Mth.lerp(partialTick, this.prevCeiling, this.ceiling);
        }

        public float runAlong(float partialTick) {
            return Mth.lerp(partialTick, this.prevRunAlong, this.runAlong);
        }

        public float runUp(float partialTick) {
            return Mth.lerp(partialTick, this.prevRunUp, this.runUp);
        }

        public float idleBlend(float partialTick) {
            return Mth.lerp(partialTick, this.prevIdle, this.idle);
        }

        public float running(float partialTick) {
            return Mth.lerp(partialTick, this.prevRunning, this.running);
        }

        public float side(float partialTick) {
            return Mth.lerp(partialTick, this.prevSide, this.side);
        }

        public float wallYaw(float partialTick) {
            return Mth.rotLerp(partialTick, this.prevWallYaw, this.wallYaw);
        }

        public float aimDegrees(float partialTick) {
            return Mth.rotLerp(partialTick, this.prevCrawlAngle, this.crawlAngle) * Mth.lerp(partialTick, this.prevAim, this.aim);
        }

        public float phaseAt(float partialTick) {
            return this.phase + this.phaseSpeed * Mth.clamp(partialTick, 0.0F, 1.0F);
        }
    }
}
