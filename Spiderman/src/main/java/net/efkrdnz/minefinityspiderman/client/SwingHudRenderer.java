package net.efkrdnz.minefinityspiderman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class SwingHudRenderer {
    private static float swingSide;
    private static float cameraRoll;

    private SwingHudRenderer() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        float targetSide = minecraft.player == null ? 0.0F : WebStrandRenderer.getLocalSwingSide();
        swingSide = Mth.lerp(0.22F, swingSide, targetSide);
        if (Math.abs(swingSide) < 0.025F) {
            swingSide = 0.0F;
        }

        float targetRoll = WebStrandRenderer.isLocalSwingActive() ? -swingSide * 11.0F : 0.0F;
        cameraRoll = Mth.lerp(0.18F, cameraRoll, targetRoll);
        if (Math.abs(cameraRoll) < 0.05F) {
            cameraRoll = 0.0F;
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ComputeCameraAngles event) {
        event.setRoll(event.getRoll() + cameraRoll);
    }

    @SubscribeEvent
    public static void onRenderGuiLayer(Pre event) {
        if (VanillaGuiLayers.CROSSHAIR.equals(event.getName()) && SwingClientController.shouldShowAimCrosshair()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !minecraft.options.hideGui) {
            GuiGraphics graphics = event.getGuiGraphics();
            int width = minecraft.getWindow().getGuiScaledWidth();
            int height = minecraft.getWindow().getGuiScaledHeight();
            if (Math.abs(swingSide) > 0.03F) {
                drawSideTint(graphics, width, height, swingSide);
            }

            if (SwingClientController.shouldShowAimCrosshair()) {
                drawWebCrosshair(graphics, width / 2, height / 2, SwingClientController.isSwingActive());
            }
        }
    }

    private static void drawWebCrosshair(GuiGraphics graphics, int centerX, int centerY, boolean active) {
        int mainColor = active ? -293797889 : -859964417;
        int shadowColor = 1711276032;
        int gap = 3;
        int length = active ? 5 : 4;
        graphics.fill(centerX, centerY - gap - length + 1, centerX + 2, centerY - gap + 1, shadowColor);
        graphics.fill(centerX, centerY + gap + 1, centerX + 2, centerY + gap + length + 1, shadowColor);
        graphics.fill(centerX - gap - length + 1, centerY, centerX - gap + 1, centerY + 2, shadowColor);
        graphics.fill(centerX + gap + 1, centerY, centerX + gap + length + 1, centerY + 2, shadowColor);
        graphics.fill(centerX - 1, centerY - gap - length, centerX + 1, centerY - gap, mainColor);
        graphics.fill(centerX - 1, centerY + gap, centerX + 1, centerY + gap + length, mainColor);
        graphics.fill(centerX - gap - length, centerY - 1, centerX - gap, centerY + 1, mainColor);
        graphics.fill(centerX + gap, centerY - 1, centerX + gap + length, centerY + 1, mainColor);
    }

    private static void drawSideTint(GuiGraphics graphics, int screenWidth, int screenHeight, float side) {
        boolean right = side > 0.0F;
        float strength = Math.min(1.0F, Math.abs(side));
        int width = Math.max(18, (int)(screenWidth * 0.18F));
        int baseAlpha = (int)(72.0F * strength);

        for (int bandIndex = 0; bandIndex < 6; bandIndex++) {
            float band = 1.0F - bandIndex / 6.0F;
            int alpha = (int)(baseAlpha * band * band);
            if (alpha > 0) {
                int color = alpha << 24 | 3725567;
                int bandWidth = width / 6 + 1;
                if (right) {
                    int x2 = screenWidth - width * bandIndex / 6;
                    graphics.fill(x2 - bandWidth, 0, x2, screenHeight, color);
                } else {
                    int x1 = width * bandIndex / 6;
                    graphics.fill(x1, 0, x1 + bandWidth, screenHeight, color);
                }
            }
        }
    }
}
