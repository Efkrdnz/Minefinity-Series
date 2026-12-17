package net.efkrdnz.minefinityironman.client.gui.weapon;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WeaponButton extends AbstractButton {
    private final int accent;
    private final BooleanSupplier selected;
    private final Runnable press;
    private final Component detail;
    private float hoverAmount;
    private float selectedAmount;

    WeaponButton(int x, int y, int width, int height, Component label, int accent, BooleanSupplier selected, Runnable press) {
        this(x, y, width, height, label, Component.empty(), accent, selected, press);
    }

    WeaponButton(int x, int y, int width, int height, Component label, Component detail, int accent, BooleanSupplier selected, Runnable press) {
        super(x, y, width, height, label);
        this.accent = accent;
        this.selected = selected;
        this.press = press;
        this.detail = detail;
    }

    @Override
    public void onPress() {
        this.press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean chosen = this.selected.getAsBoolean();
        this.hoverAmount = approach(this.hoverAmount, this.isHoveredOrFocused() ? 1.0F : 0.0F, 0.2F + Math.min(0.15F, partialTick * 0.01F));
        this.selectedAmount = approach(this.selectedAmount, chosen ? 1.0F : 0.0F, 0.18F);
        int base = WeaponGuiRenderer.mix(-15656926, -14208191, this.hoverAmount);
        int tinted = WeaponGuiRenderer.mix(base, this.accent, this.selectedAmount * 0.35F);
        int fill = !this.active ? -1341320937 : WeaponGuiRenderer.withAlpha(tinted, 205 + Math.round(this.hoverAmount * 28.0F));
        int pulse = chosen ? 205 + (int)(Math.sin(System.nanoTime() / 2.4E8) * 28.0) : 100 + Math.round(this.hoverAmount * 105.0F);
        int border = !this.active ? -12761519 : WeaponGuiRenderer.withAlpha(this.accent, pulse);
        graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, fill);
        WeaponGuiRenderer.drawBorder(graphics, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, border);
        int stripe = Math.max(1, Math.round(2.0F + this.hoverAmount + this.selectedAmount * 2.0F));
        graphics.fill(
            this.getX() + 1,
            this.getY() + 1,
            this.getX() + 1 + stripe,
            this.getY() + this.height - 1,
            WeaponGuiRenderer.withAlpha(this.accent, this.active ? 115 + Math.round(125.0F * Math.max(this.hoverAmount, this.selectedAmount)) : 45)
        );
        Font font = Minecraft.getInstance().font;
        int color = this.active ? -854534 : -9932419;
        if (this.height >= 28 && !this.detail.getString().isEmpty()) {
            int textLeft = this.getX() + 9;
            String label = font.plainSubstrByWidth(this.getMessage().getString(), Math.max(8, this.width - 15));
            String sublabel = font.plainSubstrByWidth(this.detail.getString(), Math.max(8, this.width - 15));
            graphics.drawString(font, label, textLeft, this.getY() + 7, color, false);
            graphics.drawString(font, sublabel, textLeft, this.getY() + this.height - 12, this.active ? -7760215 : -11182487, false);
        } else {
            graphics.drawCenteredString(font, this.getMessage(), this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, color);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }

    private static float approach(float current, float target, float speed) {
        return Mth.lerp(Mth.clamp(speed, 0.0F, 1.0F), current, target);
    }
}
