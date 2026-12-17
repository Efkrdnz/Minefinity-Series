package net.efkrdnz.minefinityironman.client.suit;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.io.IOException;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.RenderStateShard.ShaderStateShard;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

public final class HelmetVisionShader {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "helmet_vision");
    private static ShaderInstance shader;
    private static RenderType renderType;
    private static boolean renderFailureLogged;

    private HelmetVisionShader() {
    }

    public static void registerShaders(RegisterShadersEvent event) {
        shader = null;
        renderType = null;
        renderFailureLogged = false;

        try {
            event.registerShader(
                new ShaderInstance(event.getResourceProvider(), ID, DefaultVertexFormat.POSITION_COLOR),
                loaded -> {
                    shader = loaded;
                    renderType = RenderType.create(
                        "minefinity_ironman_helmet_vision",
                        DefaultVertexFormat.POSITION_COLOR,
                        Mode.QUADS,
                        256,
                        false,
                        true,
                        CompositeState.builder()
                            .setShaderState(new ShaderStateShard(() -> shader))
                            .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                            .setCullState(RenderStateShard.NO_CULL)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setOutputState(RenderStateShard.MAIN_TARGET)
                            .createCompositeState(false)
                    );
                }
            );
        } catch (IOException | RuntimeException exception) {
            MinefinityIronmanMod.LOGGER.warn("Could not load the Iron Man helmet shader; using the basic visor overlay instead", exception);
        }
    }

    public static boolean available() {
        return shader != null && renderType != null;
    }

    public static ShaderInstance shader() {
        return shader;
    }

    public static RenderType renderType() {
        return renderType;
    }

    public static void disableAfterRenderFailure(Throwable error) {
        shader = null;
        renderType = null;
        if (!renderFailureLogged) {
            renderFailureLogged = true;
            MinefinityIronmanMod.LOGGER.warn("Iron Man helmet shader failed while rendering; switched to the basic visor overlay", error);
        }
    }
}
