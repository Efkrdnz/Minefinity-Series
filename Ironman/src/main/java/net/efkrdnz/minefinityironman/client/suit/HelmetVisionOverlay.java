package net.efkrdnz.minefinityironman.client.suit;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Pre;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class HelmetVisionOverlay {
    private HelmetVisionOverlay() {
    }

    @SubscribeEvent
    public static void render(Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        SuitStatePayload state = IronManClientState.localState();
        if (active(minecraft, state)) {
            GuiGraphics graphics = event.getGuiGraphics();
            if (!HelmetVisionShader.available()) {
                renderFallback(graphics);
            } else {
                try {
                    renderShader(graphics, event.getPartialTick().getGameTimeDeltaPartialTick(false));
                } catch (RuntimeException error) {
                    HelmetVisionShader.disableAfterRenderFailure(error);
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                    renderFallback(graphics);
                }
            }
        }
    }

    private static boolean active(Minecraft minecraft, SuitStatePayload state) {
        return minecraft.player != null
            && minecraft.level != null
            && minecraft.options.getCameraType() == CameraType.FIRST_PERSON
            && state != null
            && state.helmetVision()
            && state.helmetClosed()
            && IronManSuitAccess.hasHelmet(minecraft.player);
    }

    private static void renderShader(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ShaderInstance shader = HelmetVisionShader.shader();
        float width = minecraft.getMainRenderTarget().width;
        float height = minecraft.getMainRenderTarget().height;
        set(shader, "ScreenSize", width, height);
        set(shader, "Time", (float)(Util.getMillis() % 600000L) / 1000.0F + partialTick / 20.0F);
        set(shader, "Intensity", 0.82F);
        graphics.flush();
        graphics.fill(HelmetVisionShader.renderType(), 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0, -1);
        graphics.flush();
    }

    private static void renderFallback(GuiGraphics graphics) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int edge = Math.max(14, Math.min(width, height) / 22);
        int rail = Math.max(3, width / 420);
        int arm = Math.max(18, Math.min(width, height) / 14);
        int inset = Math.max(6, edge / 3);
        graphics.fillGradient(0, 0, width, edge, -1308488942, 436952946);
        graphics.fillGradient(0, height - edge, width, height, 436952946, -1308488942);
        graphics.fillGradient(0, 0, edge, height, -1946023150, 133906);
        graphics.fillGradient(width - edge, 0, width, height, 133906, -1946023150);
        graphics.fill(0, height / 8, rail, height - height / 8, -869671937);
        graphics.fill(width - rail, height / 8, width, height - height / 8, -1494198982);
        int bracket = -533404417;

        for (int corner = 0; corner < 4; corner++) {
            boolean right = corner % 2 == 1;
            boolean bottom = corner >= 2;
            int x = right ? width - inset - arm : inset;
            int y = bottom ? height - inset - rail : inset;
            graphics.fill(x, y, x + arm, y + rail, bracket);
            int vx = right ? width - inset - rail : inset;
            int vy = bottom ? height - inset - arm : inset;
            graphics.fill(vx, vy, vx + rail, vy + arm, bracket);
        }

        for (int y = 3; y < height; y += 6) {
            graphics.fill(0, y, width, y + 1, 302045684);
        }
    }

    private static void set(ShaderInstance shader, String name, float value) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static void set(ShaderInstance shader, String name, float x, float y) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y);
        }
    }
}
