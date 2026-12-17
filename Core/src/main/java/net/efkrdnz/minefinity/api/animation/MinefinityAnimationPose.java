package net.efkrdnz.minefinity.api.animation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationPose {
    public static final MinefinityAnimationPose EMPTY = new MinefinityAnimationPose(Map.of());
    private final Map<ResourceLocation, MinefinityAnimationTransform> transforms;

    public MinefinityAnimationPose(Map<ResourceLocation, MinefinityAnimationTransform> transforms) {
        Objects.requireNonNull(transforms, "transforms");
        Map<ResourceLocation, MinefinityAnimationTransform> copy = new LinkedHashMap<>();
        transforms.forEach(
            (boneId, transform) -> copy.put(
                Objects.requireNonNull(boneId, "transforms cannot contain a null bone ID"),
                Objects.requireNonNull(transform, "transforms cannot contain a null transform")
            )
        );
        this.transforms = Map.copyOf(copy);
    }

    public MinefinityAnimationTransform transform(ResourceLocation boneId) {
        return this.transforms.getOrDefault(Objects.requireNonNull(boneId, "boneId"), MinefinityAnimationTransform.ZERO);
    }

    public Map<ResourceLocation, MinefinityAnimationTransform> transforms() {
        return this.transforms;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof MinefinityAnimationPose pose && this.transforms.equals(pose.transforms);
    }

    @Override
    public int hashCode() {
        return this.transforms.hashCode();
    }

    @Override
    public String toString() {
        return "MinefinityAnimationPose" + this.transforms;
    }
}
