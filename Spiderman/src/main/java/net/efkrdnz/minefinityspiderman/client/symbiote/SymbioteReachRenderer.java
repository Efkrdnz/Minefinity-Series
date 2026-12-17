package net.efkrdnz.minefinityspiderman.client.symbiote;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.efkrdnz.minefinityspiderman.client.PosedHands;
import net.efkrdnz.minefinityspiderman.client.WebSilkRenderer;
import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.network.SymbioteReachPayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Minecraft;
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

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class SymbioteReachRenderer {
    private static final float REACH_TICKS = 3.0F;
    private static final float RETRACT_TICKS = 5.0F;
    private static final double ARM_WIDTH = 0.175;
    private static final double FIRST_PERSON_WIDTH = 0.42;
    private static final Map<Integer, SymbioteReachRenderer.Reach> REACHES = new HashMap<>();
    private static int clientTick;

    private SymbioteReachRenderer() {
    }

    public static void accept(SymbioteReachPayload payload) {
        if (Minecraft.getInstance().level != null) {
            REACHES.put(payload.playerId(), new SymbioteReachRenderer.Reach(payload.arm(), new Vec3(payload.x(), payload.y(), payload.z()), clientTick));
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        if (Minecraft.getInstance().level == null) {
            REACHES.clear();
        } else {
            clientTick++;
            REACHES.entrySet().removeIf(entry -> clientTick - entry.getValue().startTick > 8.0F);
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        REACHES.clear();
        clientTick = 0;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES && !REACHES.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
                Vec3 cameraPosition = event.getCamera().getPosition();
                Matrix4f matrix = event.getPoseStack().last().pose();
                BufferSource buffers = minecraft.renderBuffers().bufferSource();
                VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
                boolean rendered = false;

                for (Entry<Integer, SymbioteReachRenderer.Reach> entry : REACHES.entrySet()) {
                    if (minecraft.level.getEntity(entry.getKey()) instanceof Player player) {
                        SymbioteReachRenderer.Reach reach = entry.getValue();
                        float age = clientTick - reach.startTick + partialTick;
                        float extent = age <= 3.0F ? Mth.clamp(age / 3.0F, 0.0F, 1.0F) : 1.0F - Mth.clamp((age - 3.0F) / 5.0F, 0.0F, 1.0F);
                        if (!(extent <= 0.01F)) {
                            boolean firstPerson = minecraft.player != null && player.getId() == minecraft.player.getId() && !event.getCamera().isDetached();
                            Vec3 hand;
                            if (firstPerson) {
                                hand = WebStrandRenderer.firstPersonHand(event.getCamera(), reach.arm).subtract(cameraPosition);
                            } else {
                                Vec3 posed = PosedHands.of(player, reach.arm);
                                hand = posed != null
                                    ? posed
                                    : WebStrandRenderer.swingHandPosition(player, reach.arm, reach.point, partialTick).subtract(cameraPosition);
                            }

                            Vec3 tip = hand.lerp(reach.point.subtract(cameraPosition), extent);
                            Vec3 span = tip.subtract(hand);
                            double length = span.length();
                            if (!(length < 0.05)) {
                                Vec3 direction = span.scale(1.0 / length);
                                Vec3 side = direction.cross(new Vec3(0.0, 1.0, 0.0));
                                if (side.lengthSqr() < 1.0E-6) {
                                    side = direction.cross(new Vec3(1.0, 0.0, 0.0));
                                }

                                side = side.normalize();
                                Vec3 up = side.cross(direction).normalize();
                                float whip = age <= 3.0F ? 1.0F - extent : 0.0F;
                                double width = 0.175 * (firstPerson ? 0.42 : 1.0);
                                double scale = firstPerson ? 1.0 : WebSilkRenderer.viewScale(hand.lerp(tip, 0.5));
                                WebSilkRenderer.drawReach(matrix, consumer, hand, tip, side, up, age, scale, width, whip);
                                rendered = true;
                            }
                        }
                    }
                }

                if (rendered) {
                    buffers.endBatch(RenderType.debugQuads());
                }
            }
        }
    }

    private record Reach(WebShooterArm arm, Vec3 point, int startTick) {
    }
}
