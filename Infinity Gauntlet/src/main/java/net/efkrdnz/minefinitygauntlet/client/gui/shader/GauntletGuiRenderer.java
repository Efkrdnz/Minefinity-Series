package net.efkrdnz.minefinitygauntlet.client.gui.shader;

import com.mojang.blaze3d.shaders.Uniform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class GauntletGuiRenderer {
    public static final int HEADER = 14;
    public static final int MARGIN = 6;
    public static final int ROW = 16;
    private static final int BODY = -267579626;
    private static final int WELL = -536475632;
    private static StoneTheme activeTheme = StoneTheme.INFINITY;

    private GauntletGuiRenderer() {
    }

    public static StoneTheme activeTheme() {
        return activeTheme;
    }

    public static void renderUnblurredBackground(GuiGraphics graphics) {
        graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(), -1341124328, -938997491);
    }

    public static void renderWidgets(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (Renderable renderable : screen.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    public static void renderPanel(GuiGraphics graphics, int left, int top, int width, int height, StoneTheme theme, Component title) {
        activeTheme = theme;
        int right = left + width;
        int bottom = top + height;
        graphics.fill(left, top, right, bottom, -267579626);
        graphics.fill(left + 1, top + 1, right - 1, top + 14, withAlpha(theme.secondary(), 68));
        graphics.fill(left + 1, top + 14, right - 1, top + 14 + 1, withAlpha(theme.primary(), 165));
        drawBorder(graphics, left, top, right, bottom, withAlpha(theme.primary(), 195));
        graphics.drawString(Minecraft.getInstance().font, title, left + 6, top + 3, -986118, false);
    }

    public static void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top + 1, left + 1, bottom - 1, color);
        graphics.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    public static void drawWell(GuiGraphics graphics, int left, int top, int right, int bottom, StoneTheme theme) {
        graphics.fill(left, top, right, bottom, -536475632);
        drawBorder(graphics, left, top, right, bottom, withAlpha(theme.primary(), 85));
    }

    public static void drawInput(GuiGraphics graphics, int x, int y, int width, int height, StoneTheme theme) {
        drawWell(graphics, x, y, x + width, y + height, theme);
    }

    public static void drawRow(GuiGraphics graphics, int left, int top, int right, int bottom, StoneTheme theme, boolean hovered, boolean current) {
        graphics.fill(left, top, right, bottom, hovered ? withAlpha(theme.secondary(), 110) : (current ? withAlpha(theme.secondary(), 70) : 1075124774));
        graphics.fill(left, top, left + 1, bottom, withAlpha(theme.primary(), current ? 255 : (hovered ? 200 : 90)));
    }

    public static void drawNodeCard(GuiGraphics graphics, int x, int y, int width, int height, StoneTheme theme, boolean selected, boolean ghost) {
        int alpha = ghost ? 145 : 235;
        graphics.fill(x, y, x + width, y + height, alpha << 24 | 1053985);
        graphics.fill(x + 1, y + 1, x + width - 1, y + 7, withAlpha(theme.secondary(), ghost ? 55 : (selected ? 125 : 75)));
        drawBorder(graphics, x, y, x + width, y + height, withAlpha(theme.primary(), ghost ? 135 : (selected ? 255 : 155)));
    }

    public static void drawPort(GuiGraphics graphics, int centerX, int centerY, StoneTheme theme, boolean active) {
        int radius = active ? 3 : 2;
        graphics.fill(centerX - radius, centerY - radius, centerX + radius + 1, centerY + radius + 1, withAlpha(theme.primary(), active ? 255 : 185));
    }

    public static void drawOrthogonalConnector(GuiGraphics graphics, int fromX, int fromY, int toX, int toY, int color) {
        int midY = fromY + (toY - fromY) / 2;
        fillLine(graphics, fromX, fromY, fromX, midY, color);
        fillLine(graphics, fromX, midY, toX, midY, color);
        fillLine(graphics, toX, midY, toX, toY, color);
    }

    public static void drawDropIndicator(GuiGraphics graphics, int x, int y, int width, int color) {
        graphics.fill(x, y - 1, x + width, y + 1, color);
        graphics.fill(x - 2, y - 3, x + 2, y + 3, color);
        graphics.fill(x + width - 2, y - 3, x + width + 2, y + 3, color);
    }

    public static void drawCanvasGrid(GuiGraphics graphics, int left, int top, int right, int bottom, int step, int color) {
        int safeStep = Math.max(4, step);
        int firstX = Math.floorDiv(left, safeStep) * safeStep;
        int firstY = Math.floorDiv(top, safeStep) * safeStep;

        for (int x = firstX; x <= right; x += safeStep) {
            graphics.fill(x, top, x + 1, bottom, color);
        }

        for (int y = firstY; y <= bottom; y += safeStep) {
            graphics.fill(left, y, right, y + 1, color);
        }
    }

    public static void drawScrollBar(GuiGraphics graphics, int x, int top, int bottom, StoneTheme theme, int total, int visible, int offset) {
        graphics.fill(x, top, x + 2, bottom, 1428959812);
        if (total > visible) {
            int track = Math.max(1, bottom - top);
            int thumb = Math.max(8, track * visible / total);
            int thumbTop = top + (track - thumb) * offset / (total - visible);
            graphics.fill(x, thumbTop, x + 2, thumbTop + thumb, withAlpha(theme.primary(), 220));
        }
    }

    public static void drawHorizontalScrollBar(GuiGraphics graphics, int left, int right, int y, StoneTheme theme, double visibleFraction, double position) {
        graphics.fill(left, y, right, y + 2, 1428959812);
        int track = Math.max(1, right - left);
        int thumb = Mth.clamp((int)Math.round(track * Mth.clamp(visibleFraction, 0.0, 1.0)), 8, track);
        int thumbLeft = left + (int)Math.round((track - thumb) * Mth.clamp(position, 0.0, 1.0));
        graphics.fill(thumbLeft, y, thumbLeft + thumb, y + 2, withAlpha(theme.primary(), 220));
    }

    private static void fillLine(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        graphics.fill(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2) + 1, Math.max(y1, y2) + 1, color);
    }

    public static void drawHudPill(GuiGraphics graphics, Component text, StoneTheme theme) {
        activeTheme = theme;
        Font font = Minecraft.getInstance().font;
        int width = font.width(text) + 16;
        int left = (graphics.guiWidth() - width) / 2;
        int top = graphics.guiHeight() - 40;
        graphics.fill(left, top, left + width, top + 12, -1341584622);
        drawBorder(graphics, left, top, left + width, top + 12, withAlpha(theme.primary(), 170));
        graphics.fill(left + 4, top + 4, left + 8, top + 8, 0xFF000000 | theme.primary());
        graphics.drawString(font, text, left + 12, top + 2, -1, false);
    }

    public static void renderBarrier(GuiGraphics graphics, float partialTick) {
        activeTheme = StoneTheme.SOUL;
        renderShader(graphics, graphics.guiWidth() / 2, graphics.guiHeight() / 2, partialTick, StoneTheme.SOUL, 0.72F);
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int pulse = 45 + (int)(Math.sin(System.currentTimeMillis() % 5000L / 5000.0 * Math.PI * 2.0) * 16.0);
        graphics.fillGradient(0, 0, w, h / 5, withAlpha(StoneTheme.SOUL.primary(), pulse + 35), 0);
        graphics.fillGradient(0, h, w, h - h / 5, withAlpha(StoneTheme.SOUL.primary(), pulse + 45), 0);
        graphics.fill(0, 0, 3, h, withAlpha(StoneTheme.SOUL.primary(), pulse + 50));
        graphics.fill(w - 3, 0, w, h, withAlpha(StoneTheme.SOUL.primary(), pulse + 50));
    }

    public static int withAlpha(int rgb, int alpha) {
        return Mth.clamp(alpha, 0, 255) << 24 | rgb & 16777215;
    }

    private static void renderShader(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, StoneTheme theme, float alpha) {
        if (!GauntletGuiShader.available()) {
            graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(), 1611270932, -2013134072);
        } else {
            Minecraft minecraft = Minecraft.getInstance();
            ShaderInstance shader = GauntletGuiShader.shader();
            float renderWidth = minecraft.getMainRenderTarget().width;
            float renderHeight = minecraft.getMainRenderTarget().height;
            float scaledMouseX = mouseX * renderWidth / Math.max(1.0F, graphics.guiWidth());
            float scaledMouseY = (graphics.guiHeight() - mouseY) * renderHeight / Math.max(1.0F, graphics.guiHeight());
            set(shader, "ScreenSize", renderWidth, renderHeight);
            set(shader, "Mouse", scaledMouseX, scaledMouseY);
            set(shader, "Time", (float)(System.currentTimeMillis() % 120000L) / 1000.0F + partialTick / 20.0F);
            set(shader, "PrimaryColor", theme.red(), theme.green(), theme.blue());
            set(shader, "SecondaryColor", theme.secondaryRed(), theme.secondaryGreen(), theme.secondaryBlue());
            set(shader, "Mode", theme.mode());
            set(shader, "Alpha", alpha);
            graphics.flush();
            graphics.fill(GauntletGuiShader.renderType(), 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0, -1);
            graphics.flush();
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

    private static void set(ShaderInstance shader, String name, float x, float y, float z) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y, z);
        }
    }
}
