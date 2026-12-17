package net.efkrdnz.minefinitygauntlet.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.io.IOException;
import net.minecraft.client.Minecraft;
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
import org.lwjgl.opengl.GL30;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public class BlackHoleClientShader {
    public static ShaderInstance BLACKHOLE_SHADER;
    public static RenderType BLACKHOLE_RENDER_TYPE;
    private static TextureTarget SCENE_COPY;
    private static int lastW = -1;
    private static int lastH = -1;
    private static boolean printedLoadOk = false;
    private static boolean printedLoadFail = false;

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                new ShaderInstance(
                    event.getResourceProvider(), ResourceLocation.parse("minefinity_gauntlet:blackhole_billboard"), DefaultVertexFormat.POSITION_TEX
                ),
                shader -> {
                    BLACKHOLE_SHADER = shader;
                    BLACKHOLE_RENDER_TYPE = RenderType.create(
                        "blackhole_billboard",
                        DefaultVertexFormat.POSITION_TEX,
                        Mode.QUADS,
                        256,
                        false,
                        true,
                        CompositeState.builder()
                            .setShaderState(new ShaderStateShard(() -> BLACKHOLE_SHADER))
                            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                            .setCullState(RenderStateShard.NO_CULL)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setOutputState(RenderStateShard.MAIN_TARGET)
                            .createCompositeState(true)
                    );
                    if (!printedLoadOk) {
                        printedLoadOk = true;
                    }
                }
            );
        } catch (IOException e) {
            BLACKHOLE_SHADER = null;
            BLACKHOLE_RENDER_TYPE = null;
            if (!printedLoadFail) {
                printedLoadFail = true;
                e.printStackTrace();
            }
        } catch (Exception e) {
            BLACKHOLE_SHADER = null;
            BLACKHOLE_RENDER_TYPE = null;
            if (!printedLoadFail) {
                printedLoadFail = true;
                e.printStackTrace();
            }
        }
    }

    public static boolean beginFrameCapture(float timeSeconds) {
        if (BLACKHOLE_SHADER != null && BLACKHOLE_RENDER_TYPE != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return false;
            }

            RenderTarget main = mc.getMainRenderTarget();
            int w = main.width;
            int h = main.height;
            if (w > 0 && h > 0) {
                ensureSceneCopy(w, h);
                copyMainToSceneCopy(main, SCENE_COPY, w, h);

                try {
                    BLACKHOLE_SHADER.setSampler("SceneSampler", SCENE_COPY.getColorTextureId());
                } catch (Exception var10) {
                }

                Uniform outSizeU = BLACKHOLE_SHADER.getUniform("OutSize");
                if (outSizeU != null) {
                    outSizeU.set((float)w, (float)h);
                }

                Uniform timeU = BLACKHOLE_SHADER.getUniform("Time");
                if (timeU != null) {
                    timeU.set(timeSeconds);
                }

                Uniform strU = BLACKHOLE_SHADER.getUniform("Strength");
                if (strU != null) {
                    strU.set(1.0F);
                }

                Uniform flipU = BLACKHOLE_SHADER.getUniform("FlipY");
                if (flipU != null) {
                    flipU.set(1.0F);
                }

                Uniform sU = BLACKHOLE_SHADER.getUniform("EffectScale");
                if (sU != null) {
                    sU.set(1.6F);
                }

                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static void ensureSceneCopy(int w, int h) {
        if (SCENE_COPY == null || w != lastW || h != lastH) {
            lastW = w;
            lastH = h;
            if (SCENE_COPY != null) {
                try {
                    SCENE_COPY.destroyBuffers();
                } catch (Exception var4) {
                }
            }

            SCENE_COPY = new TextureTarget(w, h, false, false);

            try {
                SCENE_COPY.setFilterMode(9729);
            } catch (Exception var3) {
            }
        }
    }

    private static void copyMainToSceneCopy(RenderTarget from, RenderTarget to, int w, int h) {
        GL30.glBindFramebuffer(36008, from.frameBufferId);
        GL30.glBindFramebuffer(36009, to.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, 16384, 9728);
        GL30.glBindFramebuffer(36008, 0);
        GL30.glBindFramebuffer(36009, 0);
        from.bindWrite(true);
    }
}
