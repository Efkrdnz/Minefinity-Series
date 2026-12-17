package net.efkrdnz.minefinityironman.client.gui.weapon;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WeaponGuiRenderer {
    static final int PANEL_WIDTH = 286;
    static final int HEADER = 20;
    static final int MARGIN = 8;
    static final int ROW = 24;
    static final int CYAN = -11147265;
    static final int GOLD = -19635;
    static final int RED = -1881260;
    static final int TEXT = -854534;
    static final int MUTED = -7563094;

    private WeaponGuiRenderer() {
    }

    static void renderBackground(GuiGraphics graphics) {
        graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(), -1307963368, -805042678);

        for (int y = 3; y < graphics.guiHeight(); y += 6) {
            graphics.fill(0, y, graphics.guiWidth(), y + 1, 268435456);
        }
    }

    static void renderWidgets(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (Renderable renderable : screen.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    static void renderPanel(GuiGraphics graphics, Font font, int left, int top, int width, int height, Component title) {
        int right = left + width;
        int bottom = top + height;
        graphics.fill(left, top, right, bottom, -234156008);
        graphics.fillGradient(left + 1, top + 1, right - 1, top + 20, -530770146, -802483944);
        graphics.fill(left + 1, top + 20, right - 1, top + 20 + 1, -19635);
        graphics.fill(left + 1, top + 20 + 1, right - 1, top + 20 + 3, 1431035379);
        drawBorder(graphics, left, top, right, bottom, -4702649);
        graphics.fill(left + 5, top + 5, left + 7, top + 20 - 4, -19635);
        graphics.drawString(font, title, left + 11, top + 6, -5694, false);
    }

    static void drawSection(GuiGraphics graphics, Font font, String label, int x, int y) {
        graphics.drawString(font, label, x, y, -7563094, false);
    }

    static void drawWell(GuiGraphics graphics, int left, int top, int right, int bottom, int accent) {
        graphics.fill(left, top, right, bottom, -1073280239);
        drawBorder(graphics, left, top, right, bottom, withAlpha(accent, 75));
    }

    static void drawStatusPill(GuiGraphics graphics, Font font, String text, int right, int y, int color) {
        int width = font.width(text) + 10;
        graphics.fill(right - width, y, right, y + 13, withAlpha(color, 35));
        drawBorder(graphics, right - width, y, right, y + 13, withAlpha(color, 145));
        graphics.drawString(font, text, right - width + 5, y + 3, color, false);
    }

    static void drawLoadBar(GuiGraphics graphics, Font font, int left, int top, int width, float load) {
        float safeLoad = Mth.clamp(load, 0.0F, 100.0F);
        int color = safeLoad >= 85.0F ? -1881260 : (safeLoad >= 60.0F ? -19635 : -11147265);
        graphics.fill(left, top, left + width, top + 3, -14669514);
        graphics.fill(left, top, left + Math.round(width * safeLoad / 100.0F), top + 3, color);
        String label = "ARC LOAD " + Math.round(safeLoad) + "%";
        graphics.drawString(font, label, left, top - 10, color, false);
    }

    static void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top + 1, left + 1, bottom - 1, color);
        graphics.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    static int withAlpha(int color, int alpha) {
        return Mth.clamp(alpha, 0, 255) << 24 | color & 16777215;
    }

    static int mix(int first, int second, float amount) {
        float safeAmount = Mth.clamp(amount, 0.0F, 1.0F);
        int red = Math.round(Mth.lerp(safeAmount, first >> 16 & 0xFF, second >> 16 & 0xFF));
        int green = Math.round(Mth.lerp(safeAmount, first >> 8 & 0xFF, second >> 8 & 0xFF));
        int blue = Math.round(Mth.lerp(safeAmount, first & 0xFF, second & 0xFF));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
