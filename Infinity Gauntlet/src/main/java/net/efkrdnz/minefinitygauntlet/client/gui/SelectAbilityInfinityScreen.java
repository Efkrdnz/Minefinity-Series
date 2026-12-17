package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.AbilityFavorites;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbility;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbilityCatalog;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.AbilityFavoriteMessage;
import net.efkrdnz.minefinitygauntlet.network.AbilitySelectionHandler;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityInfinityButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityInfinityMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityInfinityScreen extends AbstractContainerScreen<SelectAbilityInfinityMenu> {
    private static final int TAB_Y = 17;
    private static final int TAB_HEIGHT = 16;
    private static final int LIST_Y = 36;
    private static final int BOTTOM_PAD = 7;
    private static final int MAX_ROWS = 8;
    private static final List<StoneAbility> ALL_POWERS = StoneAbilityCatalog.abilitiesFor(StoneType.INFINITY);
    private final int x;
    private final int y;
    private final int z;
    private final Player entity;
    private final List<SelectAbilityInfinityScreen.InfinityPowerRow> powerButtons = new ArrayList<>();
    private List<StoneAbility> displayedPowers = ALL_POWERS;
    private SelectAbilityInfinityScreen.PowerView powerView = SelectAbilityInfinityScreen.PowerView.ALL;
    private int scrollIndex;
    private int visibleRows;
    private int[] favoritesSnapshot = new int[0];

    public SelectAbilityInfinityScreen(SelectAbilityInfinityMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.x = menu.x;
        this.y = menu.y;
        this.z = menu.z;
        this.entity = menu.entity;
        this.imageWidth = 176;
        this.imageHeight = 36 + Math.min(8, ALL_POWERS.size()) * 16 + 7;
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        return new HashMap<>();
    }

    @Override
    public void init() {
        this.displayedPowers = this.powersForView();
        int fits = Math.max(2, (this.height - 24 - 36 - 7) / 16);
        int capacity = Math.min(8, fits);
        this.visibleRows = Math.min(capacity, Math.max(2, this.displayedPowers.size()));
        this.imageWidth = 176;
        this.imageHeight = 36 + this.visibleRows * 16 + 7;
        super.init();
        this.powerButtons.clear();
        this.scrollIndex = Mth.clamp(this.scrollIndex, 0, this.maxScroll());
        int left = this.leftPos + 6;
        int inner = this.imageWidth - 12;
        int allWidth = 48;
        this.addRenderableWidget(
            new SelectAbilityInfinityScreen.PowerViewTab(
                left, this.topPos + 17, allWidth, 16, Component.literal("All"), SelectAbilityInfinityScreen.PowerView.ALL
            )
        );
        this.addRenderableWidget(
            new SelectAbilityInfinityScreen.PowerViewTab(
                left + allWidth + 2,
                this.topPos + 17,
                inner - allWidth - 2,
                16,
                Component.literal("★ Favorites"),
                SelectAbilityInfinityScreen.PowerView.FAVORITES
            )
        );
        int width = this.imageWidth - 12 - 5;

        for (StoneAbility power : this.displayedPowers) {
            SelectAbilityInfinityScreen.InfinityPowerRow row = new SelectAbilityInfinityScreen.InfinityPowerRow(left, this.topPos + 36, width, 15, power);
            this.powerButtons.add(row);
            this.addRenderableWidget(row);
        }

        this.favoritesSnapshot = this.favoritesSnapshot();
        this.layoutRows();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int[] currentFavorites = this.favoritesSnapshot();
        if (!Arrays.equals(currentFavorites, this.favoritesSnapshot)) {
            this.favoritesSnapshot = currentFavorites;
            if (this.powerView == SelectAbilityInfinityScreen.PowerView.FAVORITES) {
                this.rebuildWidgets();
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        GauntletGuiRenderer.renderPanel(
            graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, StoneTheme.INFINITY, Component.literal("Infinity")
        );
        GauntletGuiRenderer.drawWell(
            graphics,
            this.leftPos + 6 - 1,
            this.topPos + 36 - 1,
            this.leftPos + this.imageWidth - 6 + 1,
            this.topPos + this.imageHeight - 7 + 1,
            StoneTheme.INFINITY
        );
        GauntletGuiRenderer.drawScrollBar(
            graphics,
            this.leftPos + this.imageWidth - 6 - 2,
            this.topPos + 36,
            this.topPos + this.imageHeight - 7,
            StoneTheme.INFINITY,
            this.displayedPowers.size(),
            this.visibleRows,
            this.scrollIndex
        );
        if (this.powerView == SelectAbilityInfinityScreen.PowerView.FAVORITES && this.displayedPowers.isEmpty()) {
            int centerX = this.leftPos + this.imageWidth / 2;
            graphics.drawCenteredString(this.font, Component.literal("No favorite powers"), centerX, this.topPos + 36 + 7, -3419426);
            graphics.drawCenteredString(this.font, Component.literal("Right-click a power to add it"), centerX, this.topPos + 36 + 19, -9208948);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Mth.clamp(this.scrollIndex - (int)Math.signum(scrollY), 0, this.maxScroll());
        if (next != this.scrollIndex) {
            this.scrollIndex = next;
            this.layoutRows();
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == 264 && this.scrollIndex < this.maxScroll()) {
            this.scrollIndex++;
            this.layoutRows();
            return true;
        } else if (key == 265 && this.scrollIndex > 0) {
            this.scrollIndex--;
            this.layoutRows();
            return true;
        } else if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else {
            return super.keyPressed(key, scanCode, modifiers);
        }
    }

    private void dispatch(int actionId) {
        HashMap<String, String> state = getEditBoxAndCheckBoxValues();
        PacketDistributor.sendToServer(new SelectAbilityInfinityButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilityInfinityButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }

    private void selectFavorite(StoneAbility power) {
        if (GauntletStones.canUseStone(this.entity, power.stone().id())) {
            PacketDistributor.sendToServer(new AbilityFavoriteMessage(1, power.stone().id(), power.powerId()));
            AbilitySelectionHandler.select(this.entity, StoneType.require(power.stone().id()), power.powerId());
        }
    }

    private void toggleFavorite(StoneAbility power) {
        AbilityFavorites.toggle(this.entity, power.stone().id(), power.powerId());
        PacketDistributor.sendToServer(new AbilityFavoriteMessage(0, power.stone().id(), power.powerId()));
    }

    private List<StoneAbility> powersForView() {
        return this.powerView == SelectAbilityInfinityScreen.PowerView.ALL ? ALL_POWERS : AbilityFavorites.abilities(this.entity);
    }

    private int[] favoritesSnapshot() {
        return (int[])this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).abilityFavorites.clone();
    }

    private void setPowerView(SelectAbilityInfinityScreen.PowerView view) {
        if (this.powerView != view) {
            this.powerView = view;
            this.scrollIndex = 0;
            this.rebuildWidgets();
        }
    }

    private void layoutRows() {
        for (int index = 0; index < this.powerButtons.size(); index++) {
            SelectAbilityInfinityScreen.InfinityPowerRow row = this.powerButtons.get(index);
            boolean visible = index >= this.scrollIndex && index < this.scrollIndex + this.visibleRows;
            row.visible = visible;
            row.active = visible;
            if (visible) {
                row.setY(this.topPos + 36 + (index - this.scrollIndex) * 16);
            }
        }
    }

    private int maxScroll() {
        return Math.max(0, this.displayedPowers.size() - this.visibleRows);
    }

    private static StoneTheme themeFor(StoneType stone) {
        return switch (stone) {
            case SPACE -> StoneTheme.SPACE;
            case POWER -> StoneTheme.POWER;
            case REALITY -> StoneTheme.REALITY;
            case TIME -> StoneTheme.TIME;
            case SOUL -> StoneTheme.SOUL;
            case MIND -> StoneTheme.MIND;
            case INFINITY -> StoneTheme.INFINITY;
        };
    }

    private final class InfinityPowerRow extends AbstractButton {
        private final StoneAbility power;

        private InfinityPowerRow(int x, int y, int width, int height, StoneAbility power) {
            super(x, y, width, height, Component.literal(power.name()));
            this.power = power;
            this.setTooltip(Tooltip.create(Component.literal(power.tooltipText())));
        }

        @Override
        public void onPress() {
            if (this.available()) {
                if (SelectAbilityInfinityScreen.this.powerView == SelectAbilityInfinityScreen.PowerView.FAVORITES) {
                    SelectAbilityInfinityScreen.this.selectFavorite(this.power);
                } else {
                    int actionId = this.power.powerId() == 1 ? 0 : 1000 + this.power.powerId();
                    SelectAbilityInfinityScreen.this.dispatch(actionId);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!this.visible || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }

            if (button == 1) {
                boolean favorite = AbilityFavorites.isFavorite(SelectAbilityInfinityScreen.this.entity, this.power.stone().id(), this.power.powerId());
                if (!favorite && !this.available()) {
                    return true;
                }

                SelectAbilityInfinityScreen.this.toggleFavorite(this.power);
                this.playDownSound(Minecraft.getInstance().getSoundManager());
                return true;
            } else {
                return button == 0 && !this.available() ? true : super.mouseClicked(mouseX, mouseY, button);
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            MinefinityGauntletModVariables.PlayerVariables vars = SelectAbilityInfinityScreen.this.entity
                .getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            boolean selected = (int)Math.round(vars.SelectedStone) == this.power.stone().id() && (int)Math.round(vars.SelectedPower) == this.power.powerId();
            boolean favorite = AbilityFavorites.isFavorite(SelectAbilityInfinityScreen.this.entity, this.power.stone().id(), this.power.powerId());
            boolean available = this.available();
            String interaction = !available
                ? (favorite ? "Locked until this stone is installed. Right-click to remove favorite." : "Locked until this stone is installed.")
                : (
                    selected
                        ? "Currently selected. Right-click to " + (favorite ? "remove favorite." : "add favorite.")
                        : (favorite ? "Click to select. Right-click to remove favorite." : "Click to select. Right-click to add favorite.")
                );
            this.setTooltip(Tooltip.create(Component.literal(this.power.stone().displayName() + " Stone\n" + this.power.tooltipText() + "\n\n" + interaction)));
            StoneTheme rowTheme = SelectAbilityInfinityScreen.themeFor(this.power.stone());
            GauntletGuiRenderer.drawRow(
                graphics, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, rowTheme, this.isHoveredOrFocused(), selected
            );
            Font font = Minecraft.getInstance().font;
            String status = !available ? "locked" : (selected ? "active" : "");
            String star = favorite ? "★" : "☆";
            int starWidth = font.width(star);
            int statusWidth = status.isEmpty() ? 0 : font.width(status) + 5;
            int reservedWidth = starWidth + 5 + statusWidth;
            String rowName = SelectAbilityInfinityScreen.this.powerView == SelectAbilityInfinityScreen.PowerView.FAVORITES
                ? this.power.stone().displayName() + " • " + this.power.name()
                : this.power.name();
            String name = font.plainSubstrByWidth(rowName, this.width - 10 - reservedWidth);
            int textColor = !available ? -9472379 : (selected ? -1 : -3419426);
            graphics.drawString(font, name, this.getX() + 5, this.getY() + 4, textColor, false);
            int starX = this.getX() + this.width - starWidth - 4;
            graphics.drawString(font, star, starX, this.getY() + 4, favorite ? -10662 : -9866876, false);
            if (!status.isEmpty()) {
                graphics.drawString(
                    font,
                    status,
                    starX - font.width(status) - 4,
                    this.getY() + 4,
                    available ? GauntletGuiRenderer.withAlpha(rowTheme.primary(), 255) : -9472379,
                    false
                );
            }
        }

        private boolean available() {
            return GauntletStones.canUseStone(SelectAbilityInfinityScreen.this.entity, this.power.stone().id());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private enum PowerView {
        ALL,
        FAVORITES;
    }

    private final class PowerViewTab extends AbstractButton {
        private final SelectAbilityInfinityScreen.PowerView view;

        private PowerViewTab(int x, int y, int width, int height, Component message, SelectAbilityInfinityScreen.PowerView view) {
            super(x, y, width, height, message);
            this.view = view;
            this.setTooltip(
                Tooltip.create(
                    view == SelectAbilityInfinityScreen.PowerView.ALL
                        ? Component.literal("Show every Infinity power.")
                        : Component.literal("Show favorite powers from every installed stone.")
                )
            );
        }

        @Override
        public void onPress() {
            SelectAbilityInfinityScreen.this.setPowerView(this.view);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean current = SelectAbilityInfinityScreen.this.powerView == this.view;
            int body = current ? GauntletGuiRenderer.withAlpha(StoneTheme.INFINITY.secondary(), 145) : (this.isHoveredOrFocused() ? -1609032406 : 1880101920);
            int border = current ? -1 : GauntletGuiRenderer.withAlpha(StoneTheme.INFINITY.primary(), this.isHoveredOrFocused() ? 210 : 95);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, body);
            GauntletGuiRenderer.drawBorder(graphics, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, border);
            int color = this.view == SelectAbilityInfinityScreen.PowerView.FAVORITES ? -10662 : -986118;
            graphics.drawCenteredString(Minecraft.getInstance().font, this.getMessage(), this.getX() + this.width / 2, this.getY() + 4, color);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
