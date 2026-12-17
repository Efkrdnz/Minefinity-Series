package net.efkrdnz.minefinityironman.client.gui.weapon;

import java.util.Locale;
import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityironman.client.suit.IronManClientState;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponLoadoutActionPayload;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class WeaponLoadoutScreen extends Screen {
    private static final int PANEL_HEIGHT = 168;
    private static final int CARD_HEIGHT = 42;
    private int left;
    private int top;

    public WeaponLoadoutScreen() {
        super(Component.literal("Attack Mode"));
    }

    @Override
    protected void init() {
        this.left = (this.width - 286) / 2;
        this.top = (this.height - 168) / 2;
        int innerLeft = this.left + 8;
        int innerWidth = 270;
        int gap = 6;
        int cardWidth = (innerWidth - gap) / 2;
        int index = 0;

        for (WeaponGroup group : WeaponGroup.values()) {
            int x = innerLeft + index % 2 * (cardWidth + gap);
            int y = this.top + 45 + index / 2 * (42 + gap);
            WeaponButton button = new WeaponButton(
                x,
                y,
                cardWidth,
                42,
                Component.literal(group.displayName()),
                Component.literal(shortDescription(group)),
                group.color(),
                () -> state() != null && state().weaponGroup() == group,
                () -> this.selectGroup(group)
            );
            button.setTooltip(
                Tooltip.create(Component.literal(group.displayName() + "\n" + group.description() + "\n\nClick to make this the active weapon family."))
            );
            this.addRenderableWidget(button);
            index++;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        WeaponGuiRenderer.renderBackground(graphics);
        WeaponGuiRenderer.renderPanel(graphics, this.font, this.left, this.top, 286, 168, this.title);
        SuitStatePayload state = state();
        WeaponGuiRenderer.drawSection(graphics, this.font, "R • select an attack mode", this.left + 8, this.top + 28);
        if (state != null) {
            String readiness = "L " + cooldownLabel(state, WeaponTrigger.LEFT) + " | R " + cooldownLabel(state, WeaponTrigger.RIGHT);
            WeaponGuiRenderer.drawStatusPill(
                graphics, this.font, readiness, this.left + 286 - 8, this.top + 25, state.weaponCooldownTicks() <= 0 ? -11147265 : -19635
            );
            int footerTop = this.top + 142;
            WeaponGuiRenderer.drawWell(graphics, this.left + 8, footerTop, this.left + 286 - 8, this.top + 168 - 7, state.weaponGroup().color());
            String leftWeapon = "L  " + state.leftWeapon().displayName();
            String rightWeapon = "R  " + state.rightWeapon().displayName();
            graphics.drawString(this.font, leftWeapon, this.left + 14, footerTop + 5, -854534, false);
            graphics.drawString(this.font, rightWeapon, this.left + 286 - 14 - this.font.width(rightWeapon), footerTop + 5, -854534, false);
        }

        WeaponGuiRenderer.renderWidgets(this, graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || !IronManWeaponAccess.canUse(this.minecraft.player)) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (MinefinityKeyMappings.POWER_SELECTOR.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    private void selectGroup(WeaponGroup group) {
        PacketDistributor.sendToServer(new WeaponLoadoutActionPayload(WeaponLoadoutActionPayload.Action.SELECT_GROUP, group.id(), 0));
        this.onClose();
    }

    private static SuitStatePayload state() {
        return IronManClientState.localState();
    }

    private static String shortDescription(WeaponGroup group) {
        return switch (group) {
            case ORDNANCE -> "Guided or crosshair-fired";
            case ENERGY -> "Palm and reactor emitters";
            case GRENADES -> "Concussion and EMP";
            case MELEE -> "Powered close combat";
        };
    }

    private static String cooldownLabel(SuitStatePayload state, WeaponTrigger trigger) {
        int ticks = state.weaponCooldownTicks(trigger);
        return ticks <= 0 ? "READY" : String.format(Locale.ROOT, "%.1fs", ticks / 20.0F);
    }
}
