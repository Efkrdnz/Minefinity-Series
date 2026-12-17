package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import net.efkrdnz.minefinitygauntlet.entity.ErasureProjectileEntity;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

public final class ErasureProjectileRenderer extends EntityRenderer<ErasureProjectileEntity> {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);

    public ErasureProjectileRenderer(Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    public void render(ErasureProjectileEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        Vec3 axis = entity.getDeltaMovement();
        if (axis.lengthSqr() < 1.0E-6) {
            axis = new Vec3(0.0, 0.0, 1.0);
        } else {
            axis = axis.normalize();
        }

        Vec3 side = axis.cross(WORLD_UP);
        if (side.lengthSqr() < 1.0E-6) {
            side = new Vec3(1.0, 0.0, 0.0);
        } else {
            side = side.normalize();
        }

        Vec3 up = side.cross(axis).normalize();
        float age = entity.tickCount + partialTick;
        boolean time = entity.style() == EntityErasureNetwork.Style.TIME;
        int[] outer = time ? new int[]{18, 255, 88} : new int[]{255, 34, 18};
        int[] core = time ? new int[]{180, 255, 190} : new int[]{255, 174, 116};
        VertexConsumer vertices = buffers.getBuffer(RenderType.lightning());
        Pose pose = poseStack.last();

        for (int ribbon = 0; ribbon < 5; ribbon++) {
            double phase = age * (0.2 + ribbon * 0.017) + ribbon * 1.873;
            Vec3 radial = side.scale(Math.cos(phase)).add(up.scale(Math.sin(phase)));

            for (int segment = 0; segment < 6; segment++) {
                double from = segment * 0.27;
                double to = (segment + 1) * 0.27;
                double noise0 = hash(entity.getId(), ribbon, segment) - 0.5;
                double noise1 = hash(entity.getId(), ribbon, segment + 1) - 0.5;
                Vec3 center0 = axis.scale(-from).add(up.scale(noise0 * 0.17)).add(side.scale(noise1 * 0.11));
                Vec3 center1 = axis.scale(-to).add(up.scale(noise1 * 0.19)).add(side.scale(noise0 * -0.13));
                double width0 = (0.21 - segment * 0.022) * (0.7 + 0.55 * hash(ribbon, segment, entity.getId()));
                double width1 = Math.max(0.025, width0 - 0.025);
                quad(
                    vertices,
                    pose,
                    center0.add(radial.scale(width0)),
                    center0.add(radial.scale(-width0)),
                    center1.add(radial.scale(-width1)),
                    center1.add(radial.scale(width1)),
                    outer[0],
                    outer[1],
                    outer[2],
                    Math.max(28, 155 - segment * 20)
                );
            }
        }

        for (int shard = 0; shard < 9; shard++) {
            double phase = age * (0.13 + shard * 0.006) + shard * 2.311;
            double distance = (hash(entity.getId(), shard, 91) - 0.5) * 0.35;
            Vec3 radial = side.scale(Math.cos(phase)).add(up.scale(Math.sin(phase)));
            Vec3 tangent = side.scale(-Math.sin(phase)).add(up.scale(Math.cos(phase)));
            Vec3 center = radial.scale(distance).add(axis.scale((hash(shard, 17, entity.getId()) - 0.5) * 0.42));
            double longRadius = 0.18 + hash(shard, entity.getId(), 7) * 0.23;
            double shortRadius = 0.035 + hash(31, shard, entity.getId()) * 0.085;
            quad(
                vertices,
                pose,
                center.add(tangent.scale(longRadius)),
                center.add(radial.scale(shortRadius)),
                center.add(tangent.scale(-longRadius)),
                center.add(radial.scale(-shortRadius)),
                core[0],
                core[1],
                core[2],
                150 + shard % 3 * 34
            );
        }
    }

    private static void quad(VertexConsumer vertices, Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int red, int green, int blue, int alpha) {
        vertex(vertices, pose, a, red, green, blue, alpha);
        vertex(vertices, pose, b, red, green, blue, alpha);
        vertex(vertices, pose, c, red, green, blue, alpha);
        vertex(vertices, pose, d, red, green, blue, alpha);
    }

    private static void vertex(VertexConsumer vertices, Pose pose, Vec3 value, int red, int green, int blue, int alpha) {
        vertices.addVertex(pose, (float)value.x, (float)value.y, (float)value.z).setColor(red, green, blue, alpha);
    }

    private static double hash(int x, int y, int z) {
        long value = x * -7046029254386353131L ^ y * -4417276706812531889L ^ z * 1609587929392839161L;
        value ^= value >>> 30;
        value *= -4658895280553007687L;
        value ^= value >>> 27;
        return (value & 16777215L) / 1.6777216E7;
    }

    public ResourceLocation getTextureLocation(ErasureProjectileEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
