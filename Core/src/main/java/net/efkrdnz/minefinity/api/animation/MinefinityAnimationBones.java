package net.efkrdnz.minefinity.api.animation;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationBones {
    public static final ResourceLocation PLAYER_BIPED_RIG = id("player_biped");
    public static final ResourceLocation ROOT = id("root");
    public static final ResourceLocation HEAD = id("head");
    public static final ResourceLocation BODY = id("body");
    public static final ResourceLocation LEFT_ARM = id("left_arm");
    public static final ResourceLocation RIGHT_ARM = id("right_arm");
    public static final ResourceLocation LEFT_LEG = id("left_leg");
    public static final ResourceLocation RIGHT_LEG = id("right_leg");
    public static final List<ResourceLocation> PLAYER_BIPED_BONES = List.of(ROOT, HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG);

    private MinefinityAnimationBones() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_core", path);
    }
}
