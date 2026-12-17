package net.efkrdnz.minefinitygauntlet.client.gui.shader;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.io.IOException;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.RenderStateShard.ShaderStateShard;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class GauntletGuiShader {
    private static ShaderInstance shader;
    private static RenderType renderType;

    private GauntletGuiShader() {
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                new ShaderInstance(event.getResourceProvider(), ResourceLocation.parse("minefinity_gauntlet:gauntlet_gui"), DefaultVertexFormat.POSITION_COLOR),
                loaded -> {
                    shader = loaded;
                    renderType = RenderType.create(
                        "minefinity_gauntlet_gui",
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
        } catch (IOException exception) {
            shader = null;
            renderType = null;
            exception.printStackTrace();
        }
    }

    public static ShaderInstance shader() {
        return shader;
    }

    public static RenderType renderType() {
        return renderType;
    }

    public static boolean available() {
        return shader != null && renderType != null;
    }
}
