package net.efkrdnz.minefinity.api.client.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTransform;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Quaternionf;

public final class MinefinityPlayerModelPoseApplier {
    private static final float MODEL_PIXELS_PER_BLOCK = 16.0F;
    private static final float DEGREES_TO_RADIANS = (float) (Math.PI / 180.0);

    private MinefinityPlayerModelPoseApplier() {
    }

    public static MinefinityPlayerModelPoseApplier.AppliedPose apply(PlayerModel<?> model, MinefinityAnimationPose pose) {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(pose, "pose");
        List<ModelPart> parts = List.of(
            model.head,
            model.hat,
            model.body,
            model.jacket,
            model.leftArm,
            model.leftSleeve,
            model.rightArm,
            model.rightSleeve,
            model.leftLeg,
            model.leftPants,
            model.rightLeg,
            model.rightPants
        );
        List<MinefinityPlayerModelPoseApplier.PartSnapshot> snapshots = new ArrayList<>(parts.size());

        for (ModelPart part : parts) {
            snapshots.add(new MinefinityPlayerModelPoseApplier.PartSnapshot(part, part.storePose()));
        }

        MinefinityPlayerModelPoseApplier.AppliedPose appliedPose = new MinefinityPlayerModelPoseApplier.AppliedPose(snapshots);

        try {
            applyBone(pose.transform(MinefinityAnimationBones.HEAD), model.head, model.hat);
            applyBone(pose.transform(MinefinityAnimationBones.BODY), model.body, model.jacket);
            applyBone(pose.transform(MinefinityAnimationBones.LEFT_ARM), model.leftArm, model.leftSleeve);
            applyBone(pose.transform(MinefinityAnimationBones.RIGHT_ARM), model.rightArm, model.rightSleeve);
            applyBone(pose.transform(MinefinityAnimationBones.LEFT_LEG), model.leftLeg, model.leftPants);
            applyBone(pose.transform(MinefinityAnimationBones.RIGHT_LEG), model.rightLeg, model.rightPants);
            return appliedPose;
        } catch (RuntimeException | Error exception) {
            appliedPose.restore();
            throw exception;
        }
    }

    public static void applyRootTransform(PoseStack poseStack, MinefinityAnimationPose pose) {
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(pose, "pose");
        MinefinityAnimationTransform transform = pose.transform(MinefinityAnimationBones.ROOT);
        poseStack.translate(transform.x() / 16.0F, transform.y() / 16.0F, transform.z() / 16.0F);
        if (transform.pitch() != 0.0F || transform.yaw() != 0.0F || transform.roll() != 0.0F) {
            poseStack.mulPose(
                new Quaternionf()
                    .rotationZYX(
                        transform.roll() * (float) (Math.PI / 180.0),
                        transform.yaw() * (float) (Math.PI / 180.0),
                        transform.pitch() * (float) (Math.PI / 180.0)
                    )
            );
        }
    }

    private static void applyBone(MinefinityAnimationTransform transform, ModelPart... parts) {
        float pitch = transform.pitch() * (float) (Math.PI / 180.0);
        float yaw = transform.yaw() * (float) (Math.PI / 180.0);
        float roll = transform.roll() * (float) (Math.PI / 180.0);

        for (ModelPart part : parts) {
            part.x = part.x + transform.x();
            part.y = part.y + transform.y();
            part.z = part.z + transform.z();
            part.xRot += pitch;
            part.yRot += yaw;
            part.zRot += roll;
        }
    }

    public static final class AppliedPose implements AutoCloseable {
        private final List<MinefinityPlayerModelPoseApplier.PartSnapshot> snapshots;
        private boolean restored;

        private AppliedPose(List<MinefinityPlayerModelPoseApplier.PartSnapshot> snapshots) {
            this.snapshots = List.copyOf(snapshots);
        }

        public boolean isRestored() {
            return this.restored;
        }

        public void restore() {
            if (!this.restored) {
                for (MinefinityPlayerModelPoseApplier.PartSnapshot snapshot : this.snapshots) {
                    snapshot.part().loadPose(snapshot.pose());
                }

                this.restored = true;
            }
        }

        @Override
        public void close() {
            this.restore();
        }
    }

    private record PartSnapshot(ModelPart part, PartPose pose) {
    }
}
