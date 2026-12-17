package net.efkrdnz.minefinitygauntlet.client.gui.shader;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.CreateNarration;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class Button extends net.minecraft.client.gui.components.Button {
    protected Button(net.minecraft.client.gui.components.Button.Builder builder) {
        super(builder);
    }

    public static Button.Builder builder(Component message, OnPress onPress) {
        return new Button.Builder(message, onPress);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        StoneTheme theme = GauntletGuiRenderer.activeTheme();
        int left = this.getX();
        int top = this.getY();
        int right = left + this.getWidth();
        int bottom = top + this.getHeight();
        boolean highlighted = this.isHoveredOrFocused();
        int alphaValue = Mth.ceil(this.alpha * 255.0F);
        int border = this.active
            ? GauntletGuiRenderer.withAlpha(theme.primary(), Math.min(alphaValue, highlighted ? 235 : 130))
            : GauntletGuiRenderer.withAlpha(5264991, Math.min(alphaValue, 145));
        int body = !this.active ? -1610020337 : (highlighted ? GauntletGuiRenderer.withAlpha(theme.secondary(), Math.min(alphaValue, 120)) : -1207169256);
        graphics.fill(left, top, right, bottom, body);
        GauntletGuiRenderer.drawBorder(graphics, left, top, right, bottom, border);
        if (this.isFocused()) {
            GauntletGuiRenderer.drawBorder(graphics, left - 1, top - 1, right + 1, bottom + 1, -1);
        }

        int textColor = this.active ? (highlighted ? -1 : -2696219) : -9670016;
        this.renderScrollingString(graphics, Minecraft.getInstance().font, 3, textColor);
    }

    public static class Builder extends net.minecraft.client.gui.components.Button.Builder {
        public Builder(Component message, OnPress onPress) {
            super(message, onPress);
        }

        public Button.Builder pos(int x, int y) {
            super.pos(x, y);
            return this;
        }

        public Button.Builder width(int width) {
            super.width(width);
            return this;
        }

        public Button.Builder size(int width, int height) {
            super.size(width, height);
            return this;
        }

        public Button.Builder bounds(int x, int y, int width, int height) {
            super.bounds(x, y, width, height);
            return this;
        }

        public Button.Builder tooltip(@Nullable Tooltip tooltip) {
            super.tooltip(tooltip);
            return this;
        }

        public Button.Builder createNarration(CreateNarration createNarration) {
            super.createNarration(createNarration);
            return this;
        }

        public Button build() {
            return (Button)super.build(Button::new);
        }
    }
}
