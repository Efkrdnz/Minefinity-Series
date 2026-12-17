package net.efkrdnz.minefinitygauntlet.mixins;

import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.efkrdnz.minefinitygauntlet.beam.BeamOrigin;
import net.efkrdnz.minefinitygauntlet.client.beam.BeamRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class BeamPlayerModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void minefinityGauntlet$aimBeamArm(
        T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo callback
    ) {
        HumanoidArm usedArm = entity.isUsingItem() && BeamAbilityType.isAnyActive(entity) ? BeamOrigin.usedArm(entity) : BeamRenderer.infinityArm(entity);
        if (usedArm != null) {
            PlayerModel<?> model = (PlayerModel<?>)(Object)this;
            ModelPart arm = usedArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            ModelPart sleeve = usedArm == HumanoidArm.RIGHT ? model.rightSleeve : model.leftSleeve;
            float side = usedArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            float recoil = Mth.sin(ageInTicks * 0.72F) * 0.014F;
            arm.xRot = (float) (-Math.PI / 2) + model.head.xRot * 0.96F + recoil;
            arm.yRot = model.head.yRot - side * 0.045F;
            arm.zRot = side * 0.025F;
            sleeve.copyFrom(arm);
        }
    }
}
