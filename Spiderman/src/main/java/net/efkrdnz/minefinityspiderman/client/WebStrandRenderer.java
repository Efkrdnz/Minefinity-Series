package net.efkrdnz.minefinityspiderman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.efkrdnz.minefinityspiderman.network.WebStrandPayload;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebStrandRenderer {
    private static final int SNAPSHOT_LIFETIME_TICKS = 10;
    private static final double MAX_RENDER_DISTANCE_SQUARED = 6400.0;
    private static final float EXTEND_TICKS = 2.5F;
    private static final float SETTLE_TICKS = 7.0F;
    private static final float WAVE_TRAVEL_TICKS = 5.5F;
    private static final float IMPACT_TICKS = 7.0F;
    private static final int SEGMENTS = 32;
    private static final double WAVE_WIDTH = 0.18;
    private static final double CORE_WIDTH = 0.02;
    private static final double FIBRE_WIDTH = 0.009;
    private static final double FIBRE_RADIUS = 0.055;
    private static final float RED = 0.93F;
    private static final float GREEN = 0.97F;
    private static final float BLUE = 1.0F;
    private static final float MAX_BANK_DEGREES = 34.0F;
    private static final float MAX_PITCH_DEGREES = 26.0F;
    private static final double SHOULDER_HEIGHT = 1.36;
    private static final double SHOULDER_SIDE = 0.31;
    private static final double ARM_LENGTH = 0.72;
    private static final double INVERTED_GRIP_HEIGHT = 1.95;
    private static final double FIRST_PERSON_FORWARD = 0.55;
    private static final double FIRST_PERSON_DROP = -0.32;
    private static final double FIRST_PERSON_SIDE = 0.36;
    private static final float BANK_RESPONSE = 0.16F;
    private static final Map<Integer, WebStrandRenderer.StrandState> STRANDS = new HashMap<>();
    private static final Map<Integer, Float> BANK = new HashMap<>();
    private static final Map<Integer, Float> PITCH = new HashMap<>();
    private static final Map<Integer, Vec3> CAPTURED_HANDS = new HashMap<>();
    private static int clientTick;

    private WebStrandRenderer() {
    }

    public static void accept(WebStrandPayload payload) {
        if (payload.playerId() < 0 || !Double.isFinite(payload.anchorX()) || !Double.isFinite(payload.anchorY()) || !Double.isFinite(payload.anchorZ())) {
            STRANDS.remove(payload.playerId());
        } else if (!payload.active()) {
            STRANDS.remove(payload.playerId());
        } else {
            Vec3 anchor = new Vec3(payload.anchorX(), payload.anchorY(), payload.anchorZ());
            WebStrandRenderer.StrandState existing = STRANDS.get(payload.playerId());
            int startTick = existing == null ? clientTick : existing.startTick;
            STRANDS.put(payload.playerId(), new WebStrandRenderer.StrandState(anchor, clientTick, startTick, payload.arm(), payload.inverted()));
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null) {
            clientTick++;
            STRANDS.entrySet().removeIf(entry -> clientTick - entry.getValue().lastUpdateTick > 10);
            updateBanking();
        } else {
            clear();
        }
    }

    private static void updateBanking() {
        for (Entry<Integer, WebStrandRenderer.StrandState> entry : STRANDS.entrySet()) {
            BANK.putIfAbsent(entry.getKey(), 0.0F);
        }

        for (Entry<Integer, WebStrandRenderer.StrandState> entry : STRANDS.entrySet()) {
            PITCH.putIfAbsent(entry.getKey(), 0.0F);
        }

        Minecraft minecraft = Minecraft.getInstance();
        BANK.entrySet().removeIf(entryx -> {
            WebStrandRenderer.StrandState state = STRANDS.get(entryx.getKey());
            float target = 0.0F;
            if (state != null && minecraft.level != null && minecraft.level.getEntity((Integer)entryx.getKey()) instanceof Player player) {
                target = targetBank(player, state.anchor);
            }

            float eased = Mth.lerp(0.16F, (Float)entryx.getValue(), target);
            entryx.setValue(eased);
            return state == null && Math.abs(eased) < 0.05F;
        });
        PITCH.entrySet().removeIf(entryx -> {
            WebStrandRenderer.StrandState state = STRANDS.get(entryx.getKey());
            float target = 0.0F;
            if (state != null && minecraft.level != null && minecraft.level.getEntity((Integer)entryx.getKey()) instanceof Player player) {
                Vec3 toAnchor = state.anchor.subtract(player.position());
                double length = toAnchor.length();
                if (length > 1.0E-4) {
                    target = (float)(-toAnchor.y / length) * 26.0F;
                }
            }

            float eased = Mth.lerp(0.16F, (Float)entryx.getValue(), target);
            entryx.setValue(eased);
            return state == null && Math.abs(eased) < 0.05F;
        });
    }

    private static float targetBank(Player player, Vec3 anchor) {
        Vec3 toAnchor = anchor.subtract(player.position());
        Vec3 flat = new Vec3(toAnchor.x, 0.0, toAnchor.z);
        if (flat.lengthSqr() < 1.0E-4) {
            return 0.0F;
        }

        flat = flat.normalize();
        float yaw = player.yBodyRot * (float) (Math.PI / 180.0);
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        return (float)(-(flat.dot(right) * 34.0));
    }

    public static void captureHand(int playerId, Vec3 cameraRelative) {
        CAPTURED_HANDS.put(playerId, cameraRelative);
    }

    public static boolean isSwinging(Player player) {
        return player != null && STRANDS.containsKey(player.getId());
    }

    public static float bankDegrees(Player player) {
        return player == null ? 0.0F : BANK.getOrDefault(player.getId(), 0.0F);
    }

    public static float pitchDegrees(Player player) {
        return player == null ? 0.0F : PITCH.getOrDefault(player.getId(), 0.0F);
    }

    public static Vec3 anchorOf(Player player) {
        WebStrandRenderer.StrandState state = player == null ? null : STRANDS.get(player.getId());
        return state == null ? null : state.anchor;
    }

    public static WebShooterArm armOf(Player player) {
        WebStrandRenderer.StrandState state = player == null ? null : STRANDS.get(player.getId());
        return state == null ? null : state.arm;
    }

    public static boolean isInvertedSwing(Player player) {
        WebStrandRenderer.StrandState state = player == null ? null : STRANDS.get(player.getId());
        return state != null && state.inverted;
    }

    public static Vec3 shoulderPosition(Player player, WebShooterArm arm, float partialTick) {
        double x = Mth.lerp(partialTick, player.xOld, player.getX());
        double y = Mth.lerp(partialTick, player.yOld, player.getY()) + 1.36;
        double z = Mth.lerp(partialTick, player.zOld, player.getZ());
        float yaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * (float) (Math.PI / 180.0);
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        return new Vec3(x, y, z).add(right.scale(arm == WebShooterArm.LEFT ? -0.31 : 0.31));
    }

    public static Vec3 swingHandPosition(Player player, WebShooterArm arm, Vec3 anchor, float partialTick) {
        if (isInvertedSwing(player)) {
            double x = Mth.lerp(partialTick, player.xOld, player.getX());
            double y = Mth.lerp(partialTick, player.yOld, player.getY());
            double z = Mth.lerp(partialTick, player.zOld, player.getZ());
            return new Vec3(x, y + 1.95, z);
        } else {
            Vec3 shoulder = shoulderPosition(player, arm, partialTick);
            Vec3 toAnchor = anchor.subtract(shoulder);
            double length = toAnchor.length();
            return length < 1.0E-4 ? shoulder : shoulder.add(toAnchor.scale(Math.min(0.72, length * 0.5) / length));
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        clear();
    }

    public static boolean isLocalSwingActive() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && STRANDS.containsKey(player.getId());
    }

    public static float getLocalSwingSide() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return 0.0F;
        }

        WebStrandRenderer.StrandState state = STRANDS.get(player.getId());
        if (state == null) {
            return 0.0F;
        }

        Vec3 velocity = player.getDeltaMovement();
        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
        if (flatLook.lengthSqr() < 0.001) {
            flatLook = new Vec3(0.0, 0.0, 1.0);
        }

        flatLook = flatLook.normalize();
        Vec3 right = new Vec3(-flatLook.z, 0.0, flatLook.x);
        double side = new Vec3(velocity.x, 0.0, velocity.z).dot(right) * 1.9;
        if (Math.abs(side) < 0.08) {
            Vec3 toAnchor = state.anchor.subtract(player.position());
            side = new Vec3(toAnchor.x, 0.0, toAnchor.z).dot(right) * -0.08;
        }

        return Mth.clamp((float)side, -1.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES && !STRANDS.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
                Vec3 cameraPosition = event.getCamera().getPosition();
                PoseStack poseStack = event.getPoseStack();
                Matrix4f matrix = poseStack.last().pose();
                BufferSource buffers = minecraft.renderBuffers().bufferSource();
                VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
                boolean rendered = false;

                for (Entry<Integer, WebStrandRenderer.StrandState> entry : STRANDS.entrySet()) {
                    if (minecraft.level.getEntity(entry.getKey()) instanceof Player player) {
                        WebStrandRenderer.StrandState state = entry.getValue();
                        Vec3 hand;
                        if (minecraft.player != null && player.getId() == minecraft.player.getId() && !event.getCamera().isDetached()) {
                            hand = firstPersonHand(event.getCamera(), state.arm);
                        } else {
                            Vec3 captured = CAPTURED_HANDS.get(entry.getKey());
                            hand = captured != null ? captured.add(cameraPosition) : swingHandPosition(player, state.arm, state.anchor, partialTick);
                        }

                        if (!(hand.distanceToSqr(state.anchor) > 6400.0)) {
                            float age = clientTick - state.startTick + partialTick;
                            drawWeb(
                                matrix, consumer, hand.subtract(cameraPosition), state.anchor.subtract(cameraPosition), age, WebSilkRenderer.styleFor(player)
                            );
                            rendered = true;
                        }
                    }
                }

                if (rendered) {
                    buffers.endBatch(RenderType.debugQuads());
                }

                CAPTURED_HANDS.clear();
                PosedHands.clear();
            }
        }
    }

    public static Vec3 firstPersonHand(Camera camera, WebShooterArm arm) {
        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vector3f left = camera.getLeftVector();
        double side = arm == WebShooterArm.LEFT ? 0.36 : -0.36;
        return camera.getPosition()
            .add(look.x() * 0.55, look.y() * 0.55, look.z() * 0.55)
            .add(up.x() * -0.32, up.y() * -0.32, up.z() * -0.32)
            .add(left.x() * side, left.y() * side, left.z() * side);
    }

    private static void drawWeb(Matrix4f matrix, VertexConsumer consumer, Vec3 hand, Vec3 anchor, float age, WebStyle style) {
        Vec3 span = anchor.subtract(hand);
        double length = span.length();
        if (!(length < 0.05)) {
            Vec3 direction = span.scale(1.0 / length);
            Vec3 side = direction.cross(new Vec3(0.0, 1.0, 0.0));
            if (side.lengthSqr() < 1.0E-6) {
                side = direction.cross(new Vec3(1.0, 0.0, 0.0));
            }

            side = side.normalize();
            Vec3 up = side.cross(direction).normalize();
            float extend = Mth.clamp(age / 2.5F, 0.0F, 1.0F);
            float slack = 1.0F - Mth.clamp((age - 2.5F) / 7.0F, 0.0F, 1.0F);
            if (style == WebStyle.SYMBIOTE) {
                slack = Math.max(slack, 0.16F);
            }

            float wavePos = age / 5.5F;
            List<Vec3> core = new ArrayList<>(33);

            for (int segment = 0; segment <= 32; segment++) {
                double t = extend * segment / 32.0F;
                core.add(strandPoint(hand, anchor, side, up, t, age, extend, slack, wavePos, length));
            }

            double viewScale = Math.clamp(1.0 + hand.lerp(anchor, 0.5).length() * 0.085, 1.0, 6.0);
            if (style == WebStyle.SYMBIOTE) {
                WebSilkRenderer.drawGoo(matrix, consumer, core, side, up, age, viewScale, length, 1.0F);
            } else {
                double turns = Math.clamp(length * 0.55, 3.0, 26.0);
                drawRibbon(matrix, consumer, core, 0.02 * viewScale, 0.88F);
                drawFibre(matrix, consumer, core, side, up, extend, age, slack, turns, 0.0, viewScale);
                drawFibre(matrix, consumer, core, side, up, extend, age, slack, turns, Math.PI, viewScale);
            }

            if (age >= 2.5F && age < 9.5F) {
                float progress = (age - 2.5F) / 7.0F;
                if (style == WebStyle.SYMBIOTE) {
                    WebSilkRenderer.drawGooImpact(matrix, consumer, anchor, side, up, progress, viewScale);
                } else {
                    drawImpact(matrix, consumer, anchor, side, up, progress, viewScale);
                }
            }
        }
    }

    private static Vec3 strandPoint(Vec3 hand, Vec3 anchor, Vec3 side, Vec3 up, double t, float age, float extend, float slack, float wavePos, double length) {
        double sag = Math.sin(Math.PI * t) * Math.min(1.7, length * 0.055) * slack * extend;
        double offset = t - wavePos;
        double packet = Math.exp(-(offset * offset) / 0.0648);
        double amplitude = (0.26 + length * 0.005) * packet * (0.3 + slack * 0.7);
        double phase = t * 20.0 - age * 2.4;
        double tremor = 0.011 * (1.0 - slack) * Math.sin(t * 11.0 + age * 0.7);
        return hand.lerp(anchor, t)
            .add(side.scale(Math.sin(phase) * amplitude + tremor))
            .add(up.scale(Math.cos(phase * 0.85) * amplitude * 0.5))
            .add(0.0, -sag, 0.0);
    }

    private static void drawFibre(
        Matrix4f matrix,
        VertexConsumer consumer,
        List<Vec3> core,
        Vec3 side,
        Vec3 up,
        float extend,
        float age,
        float slack,
        double turns,
        double phase,
        double viewScale
    ) {
        double radius = 0.055 * viewScale * (0.65 + slack * 0.55);
        List<Vec3> fibre = new ArrayList<>(core.size());

        for (int segment = 0; segment < core.size(); segment++) {
            double t = extend * segment / 32.0F;
            double theta = t * turns * Math.PI * 2.0 + age * 0.35 + phase;
            fibre.add(core.get(segment).add(side.scale(Math.cos(theta) * radius)).add(up.scale(Math.sin(theta) * radius)));
        }

        drawRibbon(matrix, consumer, fibre, 0.009 * viewScale, 0.55F);
    }

    private static void drawRibbon(Matrix4f matrix, VertexConsumer consumer, List<Vec3> points, double halfWidth, float alpha) {
        for (int segment = 0; segment < points.size() - 1; segment++) {
            Vec3 start = points.get(segment);
            Vec3 end = points.get(segment + 1);
            Vec3 delta = end.subtract(start);
            if (!(delta.lengthSqr() < 1.0E-9)) {
                Vec3 perpendicular = delta.normalize().cross(start.normalize());
                if (!(perpendicular.lengthSqr() < 1.0E-9)) {
                    perpendicular = perpendicular.normalize().scale(halfWidth);
                    vertex(matrix, consumer, start.subtract(perpendicular), alpha);
                    vertex(matrix, consumer, end.subtract(perpendicular), alpha);
                    vertex(matrix, consumer, end.add(perpendicular), alpha);
                    vertex(matrix, consumer, start.add(perpendicular), alpha);
                }
            }
        }
    }

    private static void drawImpact(Matrix4f matrix, VertexConsumer consumer, Vec3 anchor, Vec3 side, Vec3 up, float progress, double viewScale) {
        float fade = 1.0F - progress;
        double reach = (0.16 + progress * 0.3) * viewScale;
        double width = 0.012 * viewScale * fade;

        for (int spoke = 0; spoke < 5; spoke++) {
            double theta = spoke * Math.PI * 2.0 / 5.0 + progress * 0.6;
            Vec3 outward = side.scale(Math.cos(theta)).add(up.scale(Math.sin(theta)));
            drawRibbon(matrix, consumer, List.of(anchor, anchor.add(outward.scale(reach))), width, fade * 0.7F);
        }
    }

    private static void vertex(Matrix4f matrix, VertexConsumer consumer, Vec3 point, float alpha) {
        consumer.addVertex(matrix, (float)point.x, (float)point.y, (float)point.z).setColor(0.93F, 0.97F, 1.0F, alpha);
    }

    private static void clear() {
        STRANDS.clear();
        BANK.clear();
        PITCH.clear();
        CAPTURED_HANDS.clear();
        clientTick = 0;
    }

    private record StrandState(Vec3 anchor, int lastUpdateTick, int startTick, WebShooterArm arm, boolean inverted) {
    }
}
