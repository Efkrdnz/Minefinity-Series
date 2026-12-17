package net.efkrdnz.minefinity.api.animation;

import java.util.Arrays;
import net.minecraft.resources.ResourceLocation;

public enum MinefinityAnimationLoopMode {
    ONCE("once"),
    LOOP("loop"),
    HOLD("hold");

    private final ResourceLocation id;

    MinefinityAnimationLoopMode(String path) {
        this.id = ResourceLocation.fromNamespaceAndPath("minefinity_core", path);
    }

    public ResourceLocation id() {
        return this.id;
    }

    public static MinefinityAnimationLoopMode fromId(ResourceLocation id) {
        return Arrays.stream(values())
            .filter(mode -> mode.id.equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown animation loop mode: " + id));
    }
}
