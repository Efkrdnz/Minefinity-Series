package net.efkrdnz.minefinitygauntlet.beam;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class BeamOrigin {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);

    private BeamOrigin() {
    }

    public static HumanoidArm usedArm(LivingEntity entity) {
        return entity.getUsedItemHand() == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
    }

    public static Vec3 worldPalm(LivingEntity entity, Vec3 aimDirection, float partialTick) {
        Vec3 direction = aimDirection.normalize();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * (float) (Math.PI / 180.0);
        Vec3 bodyForward = new Vec3(-Mth.sin(bodyYaw), 0.0, Mth.cos(bodyYaw));
        Vec3 bodyRight = bodyForward.cross(WORLD_UP).normalize();
        double side = usedArm(entity) == HumanoidArm.RIGHT ? 1.0 : -1.0;
        Vec3 shoulder = entity.getEyePosition(partialTick).add(0.0, -0.3, 0.0).add(bodyRight.scale(side * 0.335));
        return shoulder.add(direction.scale(0.64)).add(bodyRight.scale(side * 0.025));
    }

    public static Vec3 viewRight(Vec3 direction) {
        Vec3 right = direction.normalize().cross(WORLD_UP);
        return right.lengthSqr() < 1.0E-7 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
    }

    public static Vec3 viewUp(Vec3 direction) {
        return viewRight(direction).cross(direction.normalize()).normalize();
    }
}
