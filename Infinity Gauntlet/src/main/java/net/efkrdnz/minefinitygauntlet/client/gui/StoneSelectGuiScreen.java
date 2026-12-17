package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.AbilityFavorites;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbility;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.AbilityFavoriteMessage;
import net.efkrdnz.minefinitygauntlet.network.AbilitySelectionHandler;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.network.StoneSelectGuiButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.StoneSelectGuiMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class StoneSelectGuiScreen extends AbstractContainerScreen<StoneSelectGuiMenu> {
    private static final int LIST_Y = 17;
    private static final int FAVORITE_BOTTOM_PAD = 7;
    private static final int MAX_FAVORITE_ROWS = 8;
    private static final int MIN_FAVORITE_PANEL_ROWS = 3;
    private static final int VIEW_TOGGLE_WIDTH = 58;
    private static final List<StoneSelectGuiScreen.StoneChoice> CHOICES = List.of(
        new StoneSelectGuiScreen.StoneChoice(0, 3, "Space", "Movement and gravity", StoneTheme.SPACE, "button_space.png"),
        new StoneSelectGuiScreen.StoneChoice(1, 1, "Power", "Force and destruction", StoneTheme.POWER, "button_powerstone.png"),
        new StoneSelectGuiScreen.StoneChoice(2, 2, "Reality", "Matter and alteration", StoneTheme.REALITY, "button_realitystone.png"),
        new StoneSelectGuiScreen.StoneChoice(3, 4, "Time", "Speed and stasis", StoneTheme.TIME, "button_timestone.png"),
        new StoneSelectGuiScreen.StoneChoice(4, 5, "Soul", "Life and spirits", StoneTheme.SOUL, "button_soulstone.png"),
        new StoneSelectGuiScreen.StoneChoice(5, 0, "Mind", "Knowledge and control", StoneTheme.MIND, "button_mindstone.png"),
        new StoneSelectGuiScreen.StoneChoice(6, 6, "Infinity", "Combined mastery of every stone", StoneTheme.INFINITY, "button_infinity.png")
    );
    private final int x;
    private final int y;
    private final int z;
    private final Player entity;
    private final List<StoneSelectGuiScreen.FavoriteAbilityRow> favoriteRows = new ArrayList<>();
    private int displayedMask;
    private int displayedFavoritesHash;
    private int favoriteScrollIndex;
    private int favoriteVisibleRows;
    private boolean favoritesView;

    public StoneSelectGuiScreen(StoneSelectGuiMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.x = menu.x;
        this.y = menu.y;
        this.z = menu.z;
        this.entity = menu.entity;
        this.imageWidth = 176;
        this.displayedMask = GauntletStones.installedMask(GauntletAccess.heldGauntlet(this.entity));
        this.displayedFavoritesHash = this.favoritesHash();
        this.imageHeight = heightFor(this.displayedMask);
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        return new HashMap<>();
    }

    @Override
    public void init() {
        this.displayedMask = GauntletStones.installedMask(GauntletAccess.heldGauntlet(this.entity));
        this.displayedFavoritesHash = this.favoritesHash();
        List<StoneAbility> favorites = AbilityFavorites.abilities(this.entity);
        if (this.favoritesView) {
            int fits = Math.max(2, (this.height - 24 - 17 - 7) / 16);
            int capacity = Math.min(8, fits);
            this.favoriteVisibleRows = Math.min(favorites.size(), capacity);
            int panelRows = Math.min(capacity, Math.max(3, this.favoriteVisibleRows));
            this.imageHeight = 17 + panelRows * 16 + 7;
        } else {
            this.favoriteVisibleRows = 0;
            this.imageHeight = heightFor(this.displayedMask);
        }

        super.init();
        this.favoriteRows.clear();
        this.addRenderableWidget(new StoneSelectGuiScreen.ViewToggleButton(this.leftPos + this.imageWidth - 6 - 58, this.topPos + 2, 58, 10));
        int left = this.leftPos + 6;
        int width = this.imageWidth - 12;
        if (this.favoritesView) {
            this.favoriteScrollIndex = Mth.clamp(this.favoriteScrollIndex, 0, this.maxFavoriteScroll(favorites.size()));

            for (StoneAbility ability : favorites) {
                StoneSelectGuiScreen.FavoriteAbilityRow row = new StoneSelectGuiScreen.FavoriteAbilityRow(left, this.topPos + 17, width - 5, 15, ability);
                this.favoriteRows.add(row);
                this.addRenderableWidget(row);
            }

            this.layoutFavoriteRows();
        } else {
            List<StoneSelectGuiScreen.StoneChoice> choices = visibleChoices(this.displayedMask);

            for (int i = 0; i < choices.size(); i++) {
                this.addRenderableWidget(new StoneSelectGuiScreen.StoneRow(left, this.topPos + 17 + i * 18, width, 17, choices.get(i)));
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int mask = GauntletStones.installedMask(GauntletAccess.heldGauntlet(this.entity));
        int favoritesHash = this.favoritesHash();
        if (mask != this.displayedMask || this.favoritesView && favoritesHash != this.displayedFavoritesHash) {
            this.rebuildWidgets();
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int selected = (int)Math.round(this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone);
        StoneTheme theme = themeFor(selected);
        GauntletGuiRenderer.renderPanel(
            graphics,
            this.leftPos,
            this.topPos,
            this.imageWidth,
            this.imageHeight,
            theme,
            Component.literal(this.favoritesView ? "Favorite Powers" : "Select Stone")
        );
        if (this.favoritesView) {
            int listBottom = this.topPos + this.imageHeight - 7;
            GauntletGuiRenderer.drawWell(graphics, this.leftPos + 6 - 1, this.topPos + 17 - 1, this.leftPos + this.imageWidth - 6 + 1, listBottom + 1, theme);
            GauntletGuiRenderer.drawScrollBar(
                graphics,
                this.leftPos + this.imageWidth - 6 - 2,
                this.topPos + 17,
                listBottom,
                theme,
                this.favoriteRows.size(),
                this.favoriteVisibleRows,
                this.favoriteScrollIndex
            );
            if (this.favoriteRows.isEmpty()) {
                Font font = Minecraft.getInstance().font;
                int center = this.leftPos + this.imageWidth / 2;
                graphics.drawCenteredString(font, "No favorite powers yet", center, this.topPos + 17 + 11, -3419426);
                graphics.drawCenteredString(font, "Right-click a power in the V menu", center, this.topPos + 17 + 25, -9142896);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.favoritesView) {
            int next = Mth.clamp(this.favoriteScrollIndex - (int)Math.signum(scrollY), 0, this.maxFavoriteScroll(this.favoriteRows.size()));
            if (next != this.favoriteScrollIndex) {
                this.favoriteScrollIndex = next;
                this.layoutFavoriteRows();
                return true;
            }
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (this.favoritesView && key == 264 && this.favoriteScrollIndex < this.maxFavoriteScroll(this.favoriteRows.size())) {
            this.favoriteScrollIndex++;
            this.layoutFavoriteRows();
            return true;
        } else if (this.favoritesView && key == 265 && this.favoriteScrollIndex > 0) {
            this.favoriteScrollIndex--;
            this.layoutFavoriteRows();
            return true;
        } else if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else {
            return super.keyPressed(key, scanCode, modifiers);
        }
    }

    private void select(int actionId) {
        HashMap<String, String> state = getEditBoxAndCheckBoxValues();
        PacketDistributor.sendToServer(new StoneSelectGuiButtonMessage(actionId, this.x, this.y, this.z, state));
    }

    private void selectFavorite(StoneAbility ability) {
        if (GauntletStones.canUseStone(this.entity, ability.stone().id())) {
            PacketDistributor.sendToServer(new AbilityFavoriteMessage(1, ability.stone().id(), ability.powerId()));
            AbilitySelectionHandler.select(this.entity, StoneType.require(ability.stone().id()), ability.powerId());
        }
    }

    private void toggleFavorite(StoneAbility ability) {
        if (AbilityFavorites.toggle(this.entity, ability.stone().id(), ability.powerId())) {
            PacketDistributor.sendToServer(new AbilityFavoriteMessage(0, ability.stone().id(), ability.powerId()));
        }
    }

    private int favoritesHash() {
        int[] favorites = this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).abilityFavorites;
        return favorites == null ? 0 : Arrays.hashCode(favorites);
    }

    private void layoutFavoriteRows() {
        for (int index = 0; index < this.favoriteRows.size(); index++) {
            StoneSelectGuiScreen.FavoriteAbilityRow row = this.favoriteRows.get(index);
            boolean visible = index >= this.favoriteScrollIndex && index < this.favoriteScrollIndex + this.favoriteVisibleRows;
            row.visible = visible;
            row.active = visible;
            if (visible) {
                row.setY(this.topPos + 17 + (index - this.favoriteScrollIndex) * 16);
            }
        }
    }

    private int maxFavoriteScroll(int total) {
        return Math.max(0, total - this.favoriteVisibleRows);
    }

    private static List<StoneSelectGuiScreen.StoneChoice> visibleChoices(int mask) {
        return mask == 63 ? CHOICES : CHOICES.subList(0, 6);
    }

    private static int heightFor(int mask) {
        return 17 + visibleChoices(mask).size() * 18 + 8;
    }

    private static StoneTheme themeFor(int stone) {
        return switch (stone) {
            case 0 -> StoneTheme.SPACE;
            case 1 -> StoneTheme.POWER;
            case 2 -> StoneTheme.REALITY;
            case 3 -> StoneTheme.TIME;
            case 4 -> StoneTheme.SOUL;
            case 5 -> StoneTheme.MIND;
            default -> StoneTheme.INFINITY;
        };
    }

    private abstract static class DrawnButton extends AbstractButton {
        protected DrawnButton(int x, int y, int width, int height, Component message) {
            super(x, y, width, height, message);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class FavoriteAbilityRow extends StoneSelectGuiScreen.DrawnButton {
        private final StoneAbility ability;

        private FavoriteAbilityRow(int x, int y, int width, int height, StoneAbility ability) {
            super(x, y, width, height, Component.literal(ability.name()));
            this.ability = ability;
        }

        @Override
        protected boolean isValidClickButton(int button) {
            return button == 0 || button == 1;
        }

        @Override
        public void onClick(double mouseX, double mouseY, int button) {
            if (button == 1) {
                StoneSelectGuiScreen.this.toggleFavorite(this.ability);
            } else {
                this.onPress();
            }
        }

        @Override
        public void onPress() {
            StoneSelectGuiScreen.this.selectFavorite(this.ability);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int stoneId = this.ability.stone().id();
            StoneTheme theme = StoneSelectGuiScreen.themeFor(stoneId);
            boolean unlocked = GauntletStones.canUseStone(StoneSelectGuiScreen.this.entity, stoneId);
            MinefinityGauntletModVariables.PlayerVariables vars = StoneSelectGuiScreen.this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            boolean selected = unlocked && (int)Math.round(vars.SelectedStone) == stoneId && (int)Math.round(vars.SelectedPower) == this.ability.powerId();
            GauntletGuiRenderer.drawRow(
                graphics, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, theme, this.isHoveredOrFocused(), selected
            );
            if (!unlocked) {
                graphics.fill(this.getX() + 1, this.getY(), this.getX() + this.width, this.getY() + this.height, 1745883159);
            }

            StoneSelectGuiScreen.StoneChoice stone = StoneSelectGuiScreen.CHOICES.get(stoneId);
            graphics.blit(
                ResourceLocation.parse("minefinity_gauntlet:textures/screens/" + stone.texture()), this.getX() + 3, this.getY() + 1, 0.0F, 0.0F, 13, 13, 13, 13
            );
            Font font = Minecraft.getInstance().font;
            String status = unlocked ? (selected ? "active" : "★") : "locked ★";
            int statusWidth = font.width(status) + 7;
            String name = font.plainSubstrByWidth(this.ability.name(), this.width - 23 - statusWidth);
            graphics.drawString(font, name, this.getX() + 20, this.getY() + 4, unlocked ? (selected ? -1 : -3419426) : -9142896, false);
            graphics.drawString(
                font,
                status,
                this.getX() + this.width - font.width(status) - 4,
                this.getY() + 4,
                unlocked ? GauntletGuiRenderer.withAlpha(theme.primary(), 255) : -8946035,
                false
            );
            String availability = unlocked
                ? (selected ? "Currently selected." : "Left-click to select this power.")
                : (
                    this.ability.stone() == StoneType.INFINITY
                        ? "Locked: install all six Infinity Stones to select it."
                        : "Locked: install the " + this.ability.stone().displayName() + " Stone to select it."
                );
            this.setTooltip(
                Tooltip.create(
                    Component.literal(
                        this.ability.name()
                            + "\n"
                            + this.ability.stone().displayName()
                            + " Stone\n\n"
                            + this.ability.description()
                            + "\n\n"
                            + this.ability.control().label()
                            + ": "
                            + this.ability.controlHint()
                            + "\n\n"
                            + availability
                            + "\nRight-click to remove from favorites."
                    )
                )
            );
            this.setMessage(
                Component.literal(
                    this.ability.name()
                        + ", "
                        + this.ability.stone().displayName()
                        + " Stone, favorite, "
                        + (unlocked ? (selected ? "selected" : "available") : "locked")
                )
            );
        }
    }

    private record StoneChoice(int stoneId, int actionId, String name, String description, StoneTheme theme, String texture) {
    }

    private final class StoneRow extends StoneSelectGuiScreen.DrawnButton {
        private final StoneSelectGuiScreen.StoneChoice choice;

        private StoneRow(int x, int y, int width, int height, StoneSelectGuiScreen.StoneChoice choice) {
            super(x, y, width, height, Component.literal(choice.name() + " Stone"));
            this.choice = choice;
            this.setTooltip(Tooltip.create(Component.literal(choice.name() + " Stone\n" + choice.description())));
        }

        @Override
        public void onPress() {
            boolean installed = GauntletStones.hasStone(GauntletAccess.heldGauntlet(StoneSelectGuiScreen.this.entity), this.choice.stoneId());
            if (installed && Screen.hasShiftDown()) {
                StoneSelectGuiScreen.this.select(200 + this.choice.stoneId());
            } else if (this.choice.stoneId() != 6 && !installed) {
                if (GauntletStones.hasLooseStone(StoneSelectGuiScreen.this.entity, this.choice.stoneId())) {
                    StoneSelectGuiScreen.this.select(100 + this.choice.stoneId());
                }
            } else {
                StoneSelectGuiScreen.this.select(this.choice.actionId());
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean infinity = this.choice.stoneId() == 6;
            boolean installed = infinity || GauntletStones.hasStone(GauntletAccess.heldGauntlet(StoneSelectGuiScreen.this.entity), this.choice.stoneId());
            boolean carried = !infinity && GauntletStones.hasLooseStone(StoneSelectGuiScreen.this.entity, this.choice.stoneId());
            this.active = installed || carried;
            boolean selected = (int)Math.round(StoneSelectGuiScreen.this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone)
                == this.choice.stoneId();
            GauntletGuiRenderer.drawRow(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                this.choice.theme(),
                this.isHoveredOrFocused(),
                selected
            );
            graphics.blit(
                ResourceLocation.parse("minefinity_gauntlet:textures/screens/" + this.choice.texture()),
                this.getX() + 4,
                this.getY() + 2,
                0.0F,
                0.0F,
                13,
                13,
                13,
                13
            );
            Font font = Minecraft.getInstance().font;
            graphics.drawString(font, this.choice.name(), this.getX() + 22, this.getY() + 5, selected ? -1 : -3419426, false);
            String status = selected && installed ? "active" : (installed ? "installed" : (carried ? "equip" : "missing"));
            int color = !installed && !carried ? -9472379 : GauntletGuiRenderer.withAlpha(this.choice.theme().primary(), 255);
            graphics.drawString(font, status, this.getX() + this.width - font.width(status) - 5, this.getY() + 5, color, false);
            String action = infinity
                ? "All six stones are installed. Click to select Infinity powers."
                : (
                    installed
                        ? "Installed. Click to select its powers; Shift-click to remove and return the stone."
                        : (
                            carried
                                ? "Click to consume and install one carried " + this.choice.name() + " Stone."
                                : "Carry the " + this.choice.name() + " Stone to enable installation."
                        )
                );
            this.setTooltip(Tooltip.create(Component.literal(this.choice.name() + " Stone\n" + this.choice.description() + "\n\n" + action)));
        }
    }

    private final class ViewToggleButton extends StoneSelectGuiScreen.DrawnButton {
        private ViewToggleButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
        }

        @Override
        public void onPress() {
            StoneSelectGuiScreen.this.favoritesView = !StoneSelectGuiScreen.this.favoritesView;
            StoneSelectGuiScreen.this.favoriteScrollIndex = 0;
            StoneSelectGuiScreen.this.rebuildWidgets();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            StoneTheme theme = StoneSelectGuiScreen.themeFor(
                (int)Math.round(StoneSelectGuiScreen.this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone)
            );
            int background = this.isHoveredOrFocused()
                ? GauntletGuiRenderer.withAlpha(theme.secondary(), 145)
                : GauntletGuiRenderer.withAlpha(theme.secondary(), StoneSelectGuiScreen.this.favoritesView ? 100 : 55);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, background);
            GauntletGuiRenderer.drawBorder(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                GauntletGuiRenderer.withAlpha(theme.primary(), StoneSelectGuiScreen.this.favoritesView ? 235 : 145)
            );
            Font font = Minecraft.getInstance().font;
            String label = StoneSelectGuiScreen.this.favoritesView ? "Stones" : "★ Favorites";
            graphics.drawCenteredString(
                font,
                label,
                this.getX() + this.width / 2,
                this.getY() + 1,
                StoneSelectGuiScreen.this.favoritesView ? -1 : GauntletGuiRenderer.withAlpha(theme.primary(), 255)
            );
            this.setMessage(Component.literal(label));
            this.setTooltip(
                Tooltip.create(
                    Component.literal(
                        StoneSelectGuiScreen.this.favoritesView ? "Return to Infinity Stone selection." : "Show favorite powers from every stone."
                    )
                )
            );
        }
    }
}
