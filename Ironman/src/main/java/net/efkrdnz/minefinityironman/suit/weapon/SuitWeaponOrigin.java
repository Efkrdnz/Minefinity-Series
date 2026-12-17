package net.efkrdnz.minefinityironman.suit.weapon;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class SuitWeaponOrigin {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);

    private SuitWeaponOrigin() {
    }

    public static Vec3 worldPalm(LivingEntity entity, Vec3 aimDirection, float partialTick) {
        return worldPalm(entity, entity.getMainArm() == HumanoidArm.RIGHT, aimDirection, partialTick);
    }

    public static Vec3 worldPalm(LivingEntity entity, boolean rightSide, Vec3 aimDirection, float partialTick) {
        Vec3 direction = normalized(aimDirection, entity.getLookAngle());
        Vec3 right = bodyRight(entity, partialTick);
        double side = rightSide ? 1.0 : -1.0;
        Vec3 shoulder = entity.getEyePosition(partialTick).add(0.0, -0.31, 0.0).add(right.scale(side * 0.335));
        return shoulder.add(direction.scale(0.63)).add(right.scale(side * 0.025));
    }

    public static Vec3 worldArcReactor(LivingEntity entity, Vec3 aimDirection, float partialTick) {
        Vec3 direction = normalized(aimDirection, entity.getLookAngle());
        return entity.getEyePosition(partialTick).add(0.0, -0.58, 0.0).add(direction.scale(0.18));
    }

    public static Vec3 worldShoulder(LivingEntity entity, boolean rightSide, Vec3 aimDirection, float partialTick) {
        Vec3 direction = normalized(aimDirection, entity.getLookAngle());
        Vec3 right = bodyRight(entity, partialTick);
        double side = rightSide ? 1.0 : -1.0;
        return entity.getEyePosition(partialTick).add(0.0, -0.18, 0.0).add(right.scale(side * 0.39)).add(direction.scale(0.08));
    }

    public static Vec3 viewRight(Vec3 direction) {
        Vec3 right = normalized(direction, new Vec3(0.0, 0.0, 1.0)).cross(WORLD_UP);
        return right.lengthSqr() < 1.0E-7 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
    }

    public static Vec3 viewUp(Vec3 direction) {
        Vec3 normalized = normalized(direction, new Vec3(0.0, 0.0, 1.0));
        return viewRight(normalized).cross(normalized).normalize();
    }

    private static Vec3 bodyRight(LivingEntity entity, float partialTick) {
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * (float) (Math.PI / 180.0);
        Vec3 bodyForward = new Vec3(-Mth.sin(bodyYaw), 0.0, Mth.cos(bodyYaw));
        return bodyForward.cross(WORLD_UP).normalize();
    }

    private static Vec3 normalized(Vec3 direction, Vec3 fallback) {
        return direction.lengthSqr() > 1.0E-7 ? direction.normalize() : fallback.normalize();
    }
}
