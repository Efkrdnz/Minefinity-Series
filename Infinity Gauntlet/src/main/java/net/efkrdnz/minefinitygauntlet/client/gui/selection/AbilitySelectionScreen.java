package net.efkrdnz.minefinitygauntlet.client.gui.selection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;

public abstract class AbilitySelectionScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private static final int PANEL_WIDTH = 176;
    private static final int TAB_Y = 17;
    private static final int TAB_HEIGHT = 20;
    private static final int SLOT_Y = 41;
    private static final int SLOT_HEIGHT = 18;
    private static final int STATUS_Y = 62;
    private static final int LIST_Y = 73;
    private static final int BOTTOM_PAD = 6;
    private static final int MAX_ROWS = 8;
    private static final int FAVORITE_GOLD = -11174;
    private static final String FAVORITE_STAR = "★";
    protected final Player entity;
    private final StoneTheme theme;
    private final int stoneId;
    private final Component heading;
    private final List<AbilitySelectionScreen.AbilityEntry> abilities;
    private final int[] slotActions;
    private final List<AbilitySelectionScreen.StoneTab> tabs;
    private final List<AbilitySelectionScreen<T>.AbilityRowButton> abilityButtons = new ArrayList<>();
    private final Map<Integer, AbilitySelectionScreen<T>.AbilityRowButton> abilityButtonsById = new HashMap<>();
    private boolean favoritesView;
    private int favoritesFingerprint;
    private int scrollIndex;
    private int visibleRows;

    protected AbilitySelectionScreen(
        T menu,
        Inventory inventory,
        Component title,
        Player entity,
        StoneTheme theme,
        int stoneId,
        Component heading,
        List<AbilitySelectionScreen.AbilityEntry> abilities,
        int[] slotActions,
        List<AbilitySelectionScreen.StoneTab> tabs
    ) {
        super(menu, inventory, title);
        this.entity = entity;
        this.theme = theme;
        this.stoneId = stoneId;
        this.heading = heading;
        this.abilities = abilities.stream()
            .map(
                ability -> (AbilitySelectionScreen.AbilityEntry)(ability.stoneId() >= 0
                    ? ability
                    : new AbilitySelectionScreen.AbilityEntry(stoneId, ability.actionId(), ability.powerId(), ability.name(), ability.description()))
            )
            .toList();
        this.slotActions = (int[])slotActions.clone();
        this.tabs = List.copyOf(tabs);
        this.imageWidth = 176;
        this.imageHeight = 73 + Math.min(8, abilities.size()) * 16 + 6;
    }

    protected abstract void dispatchAction(int var1);

    @Override
    public void init() {
        int fits = Math.max(2, (this.height - 24 - 73 - 6) / 16);
        this.visibleRows = Math.min(this.abilities.size(), Math.min(8, fits));
        this.imageWidth = 176;
        this.imageHeight = 73 + this.visibleRows * 16 + 6;
        super.init();
        this.abilityButtons.clear();
        this.abilityButtonsById.clear();
        this.favoritesFingerprint = Arrays.hashCode(this.variables().abilityFavorites);
        int inner = this.imageWidth - 12;
        int left = this.leftPos + 6;
        List<AbilitySelectionScreen.StoneTab> availableTabs = this.tabs.stream().filter(tab -> GauntletStones.canUseStone(this.entity, tab.stoneId())).toList();
        int tabCount = Math.max(1, availableTabs.size() + 1);
        int tabWidth = Math.min(24, (inner - Math.max(0, tabCount - 1) * 2) / tabCount);
        int tabLeft = left + (inner - (tabWidth * tabCount + Math.max(0, tabCount - 1) * 2)) / 2;

        for (int i = 0; i < availableTabs.size(); i++) {
            this.addRenderableWidget(
                new AbilitySelectionScreen.StoneTabButton(tabLeft + i * (tabWidth + 2), this.topPos + 17, tabWidth, 20, availableTabs.get(i))
            );
        }

        this.addRenderableWidget(new AbilitySelectionScreen.FavoritesTabButton(tabLeft + availableTabs.size() * (tabWidth + 2), this.topPos + 17, tabWidth, 20));
        int slotWidth = (inner - 15) / 6;
        int slotLeft = left + (inner - (slotWidth * 6 + 15)) / 2;

        for (int slot = 1; slot <= 6; slot++) {
            this.addRenderableWidget(
                new AbilitySelectionScreen.LoadoutSlotButton(
                    slotLeft + (slot - 1) * (slotWidth + 3), this.topPos + 41, slotWidth, 18, slot, this.slotActions[slot - 1]
                )
            );
        }

        for (AbilitySelectionScreen.AbilityEntry ability : this.abilities) {
            this.addAbilityButton(left, inner, ability);
        }

        for (StoneAbility definition : StoneAbilityCatalog.all()) {
            int key = AbilityFavorites.encode(definition.stone().id(), definition.powerId());
            if (!this.abilityButtonsById.containsKey(key)) {
                this.addAbilityButton(left, inner, entryFor(definition));
            }
        }

        this.layoutRows();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        GauntletGuiRenderer.renderPanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, this.theme, this.heading);
        int left = this.leftPos + 6;
        int right = this.leftPos + this.imageWidth - 6;
        graphics.drawString(
            this.font, Component.literal(this.favoritesView ? "Favorites" : "Powers"), left, this.topPos + 62, this.favoritesView ? -11174 : -7432277, false
        );
        int pending = this.pendingSlot();
        if (pending > 0) {
            String hint = "Assigning to slot " + pending;
            graphics.drawString(
                this.font, hint, right - this.font.width(hint), this.topPos + 62, GauntletGuiRenderer.withAlpha(this.theme.primary(), 255), false
            );
        }

        GauntletGuiRenderer.drawWell(graphics, left - 1, this.topPos + 73 - 1, right + 1, this.topPos + this.imageHeight - 6 + 1, this.theme);
        int rowCount = this.displayedRows().size();
        GauntletGuiRenderer.drawScrollBar(
            graphics, right - 2, this.topPos + 73, this.topPos + this.imageHeight - 6, this.theme, rowCount, this.visibleRows, this.scrollIndex
        );
        if (this.favoritesView && rowCount == 0) {
            int centerX = (left + right) / 2;
            int centerY = this.topPos + 73 + Math.max(8, (this.imageHeight - 73 - 6) / 2 - 9);
            graphics.drawCenteredString(this.font, "No favorite powers", centerX, centerY, -5656385);
            graphics.drawCenteredString(this.font, "Right-click a power to add one", centerX, centerY + 11, -9472120);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.getFocused() instanceof AbstractButton row && !row.visible) {
            this.setFocused(null);
        }

        int fingerprint = Arrays.hashCode(this.variables().abilityFavorites);
        if (fingerprint != this.favoritesFingerprint) {
            this.favoritesFingerprint = fingerprint;
            this.scrollIndex = Mth.clamp(this.scrollIndex, 0, this.maxScroll());
            this.layoutRows();
        }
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

    private void addAbilityButton(int left, int inner, AbilitySelectionScreen.AbilityEntry ability) {
        AbilitySelectionScreen<T>.AbilityRowButton button = new AbilitySelectionScreen.AbilityRowButton(left, this.topPos + 73, inner - 5, 15, ability);
        this.abilityButtons.add(button);
        this.abilityButtonsById.put(AbilityFavorites.encode(ability.stoneId(), ability.powerId()), button);
        this.addRenderableWidget(button);
    }

    private void setFavoritesView(boolean favoritesView) {
        if (this.favoritesView != favoritesView) {
            this.favoritesView = favoritesView;
            this.scrollIndex = 0;
            this.layoutRows();
        }
    }

    private List<AbilitySelectionScreen<T>.AbilityRowButton> displayedRows() {
        return !this.favoritesView
            ? this.abilities
                .stream()
                .map(ability -> this.abilityButtonsById.get(AbilityFavorites.encode(ability.stoneId(), ability.powerId())))
                .filter(Objects::nonNull)
                .toList()
            : AbilityFavorites.abilities(this.entity)
                .stream()
                .map(ability -> this.abilityButtonsById.get(AbilityFavorites.encode(ability.stone().id(), ability.powerId())))
                .filter(Objects::nonNull)
                .toList();
    }

    private void layoutRows() {
        for (AbilitySelectionScreen<T>.AbilityRowButton button : this.abilityButtons) {
            button.visible = false;
            button.active = false;
        }

        List<AbilitySelectionScreen<T>.AbilityRowButton> rows = this.displayedRows();
        this.scrollIndex = Mth.clamp(this.scrollIndex, 0, Math.max(0, rows.size() - this.visibleRows));

        for (int i = this.scrollIndex; i < Math.min(rows.size(), this.scrollIndex + this.visibleRows); i++) {
            AbilitySelectionScreen<T>.AbilityRowButton button = rows.get(i);
            button.visible = true;
            button.active = true;
            button.setY(this.topPos + 73 + (i - this.scrollIndex) * 16);
        }
    }

    private int maxScroll() {
        return Math.max(0, this.displayedRows().size() - this.visibleRows);
    }

    private MinefinityGauntletModVariables.PlayerVariables variables() {
        return this.entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
    }

    private int pendingSlot() {
        return Mth.clamp((int)Math.round(this.variables().apending), 0, 6);
    }

    private int slotStone(int slot) {
        MinefinityGauntletModVariables.PlayerVariables vars = this.variables();

        return (int)Math.round(switch (slot) {
            case 1 -> vars.s1s;
            case 2 -> vars.s2s;
            case 3 -> vars.s3s;
            case 4 -> vars.s4s;
            case 5 -> vars.s5s;
            default -> vars.s6s;
        });
    }

    private int slotPower(int slot) {
        MinefinityGauntletModVariables.PlayerVariables vars = this.variables();

        return (int)Math.round(switch (slot) {
            case 1 -> vars.s1p;
            case 2 -> vars.s2p;
            case 3 -> vars.s3p;
            case 4 -> vars.s4p;
            case 5 -> vars.s5p;
            default -> vars.s6p;
        });
    }

    private String slotsContaining(AbilitySelectionScreen.AbilityEntry ability) {
        StringBuilder slots = new StringBuilder();

        for (int slot = 1; slot <= 6; slot++) {
            if (this.slotStone(slot) == ability.stoneId() && this.slotPower(slot) == ability.powerId()) {
                if (!slots.isEmpty()) {
                    slots.append(',');
                }

                slots.append(slot);
            }
        }

        return slots.toString();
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

    private static String stoneName(int stone) {
        return switch (stone) {
            case 0 -> "Space";
            case 1 -> "Power";
            case 2 -> "Reality";
            case 3 -> "Time";
            case 4 -> "Soul";
            case 5 -> "Mind";
            case 6 -> "Infinity";
            default -> "Empty";
        };
    }

    private static ResourceLocation stoneIcon(int stone) {
        return ResourceLocation.parse("minefinity_gauntlet:textures/screens/" + switch (stone) {
            case 0 -> "button_space.png";
            case 1 -> "button_powerstone.png";
            case 2 -> "button_realitystone.png";
            case 3 -> "button_timestone.png";
            case 4 -> "button_soulstone.png";
            case 5 -> "button_mindstone.png";
            default -> "button_infinity.png";
        });
    }

    private static String abilityName(int stone, int power) {
        return power <= 0
            ? "Empty"
            : StoneType.byId(stone).flatMap(type -> StoneAbilityCatalog.find(type, power)).map(StoneAbility::name).orElse("Unknown Power");
    }

    protected static List<AbilitySelectionScreen.AbilityEntry> catalogAbilities(StoneType stone, int... legacyActionIds) {
        return StoneAbilityCatalog.abilitiesFor(stone).stream().map(definition -> {
            int powerId = definition.powerId();
            int actionId = powerId <= legacyActionIds.length ? legacyActionIds[powerId - 1] : 1000 + powerId;
            String details = definition.description() + "\n\n" + definition.control().label() + ": " + definition.controlHint();
            return new AbilitySelectionScreen.AbilityEntry(stone.id(), actionId, powerId, Component.literal(definition.name()), Component.literal(details));
        }).toList();
    }

    protected static AbilitySelectionScreen.AbilityEntry ability(int actionId, int powerId, String name, String description) {
        return new AbilitySelectionScreen.AbilityEntry(-1, actionId, powerId, Component.literal(name), Component.literal(description));
    }

    protected static AbilitySelectionScreen.AbilityEntry ability(int stoneId, int actionId, int powerId, String name, String description) {
        return new AbilitySelectionScreen.AbilityEntry(stoneId, actionId, powerId, Component.literal(name), Component.literal(description));
    }

    private static AbilitySelectionScreen.AbilityEntry entryFor(StoneAbility definition) {
        String details = definition.description() + "\n\n" + definition.control().label() + ": " + definition.controlHint();
        return new AbilitySelectionScreen.AbilityEntry(
            definition.stone().id(), 1000 + definition.powerId(), definition.powerId(), Component.literal(definition.name()), Component.literal(details)
        );
    }

    protected static AbilitySelectionScreen.StoneTab tab(int stoneId, int actionId) {
        return new AbilitySelectionScreen.StoneTab(stoneId, actionId);
    }

    protected record AbilityEntry(int stoneId, int actionId, int powerId, Component name, Component description) {
    }

    private final class AbilityRowButton extends AbilitySelectionScreen.DrawnButton {
        private final AbilitySelectionScreen.AbilityEntry ability;

        private AbilityRowButton(int x, int y, int width, int height, AbilitySelectionScreen.AbilityEntry ability) {
            super(x, y, width, height, ability.name());
            this.ability = ability;
            this.setTooltip(Tooltip.create(ability.name().copy().append("\n").append(ability.description())));
        }

        @Override
        public void onPress() {
            if (!AbilitySelectionScreen.this.favoritesView) {
                AbilitySelectionScreen.this.dispatchAction(this.ability.actionId());
            } else if (GauntletStones.canUseStone(AbilitySelectionScreen.this.entity, this.ability.stoneId())) {
                PacketDistributor.sendToServer(new AbilityFavoriteMessage(1, this.ability.stoneId(), this.ability.powerId()));
                AbilitySelectionHandler.select(AbilitySelectionScreen.this.entity, StoneType.require(this.ability.stoneId()), this.ability.powerId());
            }
        }

        @Override
        protected boolean isValidClickButton(int button) {
            return button == 0 || button == 1;
        }

        @Override
        public void onClick(double mouseX, double mouseY, int button) {
            if (button == 1) {
                boolean favorite = AbilityFavorites.isFavorite(AbilitySelectionScreen.this.entity, this.ability.stoneId(), this.ability.powerId());
                if (favorite || GauntletStones.canUseStone(AbilitySelectionScreen.this.entity, this.ability.stoneId())) {
                    AbilityFavorites.toggle(AbilitySelectionScreen.this.entity, this.ability.stoneId(), this.ability.powerId());
                    PacketDistributor.sendToServer(new AbilityFavoriteMessage(0, this.ability.stoneId(), this.ability.powerId()));
                    AbilitySelectionScreen.this.favoritesFingerprint = Arrays.hashCode(AbilitySelectionScreen.this.variables().abilityFavorites);
                    AbilitySelectionScreen.this.scrollIndex = Mth.clamp(AbilitySelectionScreen.this.scrollIndex, 0, AbilitySelectionScreen.this.maxScroll());
                    AbilitySelectionScreen.this.layoutRows();
                }
            } else {
                this.onPress();
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            MinefinityGauntletModVariables.PlayerVariables vars = AbilitySelectionScreen.this.variables();
            int pending = AbilitySelectionScreen.this.pendingSlot();
            boolean available = GauntletStones.canUseStone(AbilitySelectionScreen.this.entity, this.ability.stoneId());
            boolean locked = AbilitySelectionScreen.this.favoritesView && !available;
            boolean favorite = AbilityFavorites.isFavorite(AbilitySelectionScreen.this.entity, this.ability.stoneId(), this.ability.powerId());
            boolean inPendingSlot = pending > 0
                && AbilitySelectionScreen.this.slotStone(pending) == this.ability.stoneId()
                && AbilitySelectionScreen.this.slotPower(pending) == this.ability.powerId();
            boolean selected = pending == 0
                && (int)Math.round(vars.SelectedStone) == this.ability.stoneId()
                && (int)Math.round(vars.SelectedPower) == this.ability.powerId();
            String clickHint = locked
                ? "Locked: install the " + AbilitySelectionScreen.stoneName(this.ability.stoneId()) + " Stone to use this power."
                : (
                    pending > 0
                        ? "Click to assign this power to quick slot " + pending + "."
                        : (selected ? "Currently selected." : "Click to select this power.")
                );
            MutableComponent tooltip = (AbilitySelectionScreen.this.favoritesView
                    ? Component.literal(AbilitySelectionScreen.stoneName(this.ability.stoneId()) + " Stone • ").append(this.ability.name())
                    : this.ability.name().copy())
                .append("\n")
                .append(this.ability.description())
                .append("\n\n")
                .append(clickHint)
                .append("\nRight-click to ")
                .append(favorite ? "remove from Favorites." : "add to Favorites.");
            this.setTooltip(Tooltip.create(tooltip));
            String assigned = AbilitySelectionScreen.this.slotsContaining(this.ability);
            String status = locked ? "locked" : (pending > 0 ? (inPendingSlot ? "set" : "→ " + pending) : (selected ? "active" : assigned));
            StoneTheme rowTheme = AbilitySelectionScreen.this.favoritesView
                ? AbilitySelectionScreen.themeFor(this.ability.stoneId())
                : AbilitySelectionScreen.this.theme;
            GauntletGuiRenderer.drawRow(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                rowTheme,
                this.isHoveredOrFocused(),
                selected || inPendingSlot
            );
            if (locked) {
                graphics.fill(this.getX() + 1, this.getY(), this.getX() + this.width, this.getY() + this.height, 2014318612);
            }

            Font font = Minecraft.getInstance().font;
            int statusX = status.isEmpty() ? this.getX() + this.width - 4 : this.getX() + this.width - font.width(status) - 4;
            int starX = statusX - font.width("★") - (status.isEmpty() ? 0 : 4);
            int nameX = this.getX() + (AbilitySelectionScreen.this.favoritesView ? 20 : 5);
            String name = font.plainSubstrByWidth(this.ability.name().getString(), Math.max(8, starX - nameX - 3));
            if (AbilitySelectionScreen.this.favoritesView) {
                graphics.blit(AbilitySelectionScreen.stoneIcon(this.ability.stoneId()), this.getX() + 3, this.getY(), 0.0F, 0.0F, 14, 14, 14, 14);
            }

            graphics.drawString(font, name, nameX, this.getY() + 4, locked ? -8946295 : (!selected && !inPendingSlot ? -3419426 : -1), false);
            if (favorite || this.isHoveredOrFocused()) {
                graphics.drawString(font, "★", starX, this.getY() + 4, favorite ? -11174 : -9673392, false);
            }

            if (!status.isEmpty()) {
                graphics.drawString(font, status, statusX, this.getY() + 4, locked ? -6585513 : GauntletGuiRenderer.withAlpha(rowTheme.primary(), 255), false);
            }
        }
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

    private final class FavoritesTabButton extends AbilitySelectionScreen.DrawnButton {
        private FavoritesTabButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.literal("Favorites"));
            this.setTooltip(Tooltip.create(Component.literal("Favorites\nAll starred powers across every Infinity Stone.")));
        }

        @Override
        public void onPress() {
            AbilitySelectionScreen.this.setFavoritesView(true);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.active = !AbilitySelectionScreen.this.favoritesView;
            int fill = AbilitySelectionScreen.this.favoritesView ? -1336196334 : (this.isHoveredOrFocused() ? -2007941866 : 1611666464);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, fill);
            GauntletGuiRenderer.drawBorder(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                AbilitySelectionScreen.this.favoritesView ? -11174 : (this.isHoveredOrFocused() ? -2247092 : -2004915402)
            );
            graphics.drawCenteredString(
                Minecraft.getInstance().font, "★", this.getX() + this.width / 2, this.getY() + 5, AbilitySelectionScreen.this.favoritesView ? -11174 : -4678312
            );
        }
    }

    private final class LoadoutSlotButton extends AbilitySelectionScreen.DrawnButton {
        private final int slot;
        private final int actionId;

        private LoadoutSlotButton(int x, int y, int width, int height, int slot, int actionId) {
            super(x, y, width, height, Component.literal("Quick slot " + slot));
            this.slot = slot;
            this.actionId = actionId;
        }

        @Override
        public void onPress() {
            AbilitySelectionScreen.this.dispatchAction(AbilitySelectionScreen.this.pendingSlot() == this.slot ? -2 : this.actionId);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int power = AbilitySelectionScreen.this.slotPower(this.slot);
            int storedStone = AbilitySelectionScreen.this.slotStone(this.slot);
            boolean unavailable = power > 0 && !GauntletStones.canUseStone(AbilitySelectionScreen.this.entity, storedStone);
            boolean empty = power <= 0 || unavailable;
            StoneTheme slotTheme = empty ? StoneTheme.INFINITY : AbilitySelectionScreen.themeFor(storedStone);
            boolean target = AbilitySelectionScreen.this.pendingSlot() == this.slot;
            graphics.fill(
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                empty ? 1880101920 : GauntletGuiRenderer.withAlpha(slotTheme.secondary(), !this.isHoveredOrFocused() && !target ? 105 : 150)
            );
            GauntletGuiRenderer.drawBorder(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                target ? -1 : GauntletGuiRenderer.withAlpha(slotTheme.primary(), this.isHoveredOrFocused() ? 230 : (empty ? 80 : 190))
            );
            graphics.drawCenteredString(
                Minecraft.getInstance().font, String.valueOf(this.slot), this.getX() + this.width / 2, this.getY() + 2, empty ? -9208948 : -1
            );
            if (!empty) {
                graphics.fill(
                    this.getX() + 3,
                    this.getY() + this.height - 4,
                    this.getX() + this.width - 3,
                    this.getY() + this.height - 2,
                    GauntletGuiRenderer.withAlpha(slotTheme.primary(), 255)
                );
            }

            String detail = unavailable
                ? "Unavailable until its stone is installed"
                : (empty ? "Empty" : AbilitySelectionScreen.stoneName(storedStone) + " • " + AbilitySelectionScreen.abilityName(storedStone, power));
            StringBuilder tooltip = new StringBuilder("Quick slot ").append(this.slot).append('\n').append(detail);
            if (!empty) {
                StoneType.byId(storedStone)
                    .flatMap(type -> StoneAbilityCatalog.find(type, power))
                    .ifPresent(
                        definition -> tooltip.append('\n')
                            .append(definition.description())
                            .append("\n\n")
                            .append(definition.control().label())
                            .append(": ")
                            .append(definition.controlHint())
                    );
            }

            tooltip.append('\n').append(target ? "Click again to cancel assignment" : "Click to assign a power");
            this.setTooltip(Tooltip.create(Component.literal(tooltip.toString())));
        }
    }

    protected record StoneTab(int stoneId, int actionId) {
    }

    private final class StoneTabButton extends AbilitySelectionScreen.DrawnButton {
        private final AbilitySelectionScreen.StoneTab tab;

        private StoneTabButton(int x, int y, int width, int height, AbilitySelectionScreen.StoneTab tab) {
            super(x, y, width, height, Component.literal(AbilitySelectionScreen.stoneName(tab.stoneId())));
            this.tab = tab;
            this.setTooltip(Tooltip.create(Component.literal(AbilitySelectionScreen.stoneName(tab.stoneId()) + " Stone")));
        }

        @Override
        public void onPress() {
            if (this.tab.stoneId() == AbilitySelectionScreen.this.stoneId) {
                AbilitySelectionScreen.this.setFavoritesView(false);
            } else {
                AbilitySelectionScreen.this.dispatchAction(this.tab.actionId());
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            StoneTheme tabTheme = AbilitySelectionScreen.themeFor(this.tab.stoneId());
            boolean current = !AbilitySelectionScreen.this.favoritesView && this.tab.stoneId() == AbilitySelectionScreen.this.stoneId;
            this.active = !current;
            graphics.fill(
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                current
                    ? GauntletGuiRenderer.withAlpha(tabTheme.secondary(), 150)
                    : (this.isHoveredOrFocused() ? GauntletGuiRenderer.withAlpha(tabTheme.secondary(), 95) : 1611666464)
            );
            GauntletGuiRenderer.drawBorder(
                graphics,
                this.getX(),
                this.getY(),
                this.getX() + this.width,
                this.getY() + this.height,
                GauntletGuiRenderer.withAlpha(tabTheme.primary(), current ? 255 : (this.isHoveredOrFocused() ? 210 : 95))
            );
            graphics.blit(
                AbilitySelectionScreen.stoneIcon(this.tab.stoneId()), this.getX() + (this.width - 14) / 2, this.getY() + 3, 0.0F, 0.0F, 14, 14, 14, 14
            );
        }
    }
}
