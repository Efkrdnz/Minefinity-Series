package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class PlayerTrackerScreen extends Screen {
    private static final int PANEL_WIDTH = 216;
    private static final int LIST_Y = 47;
    private static final int ROW_HEIGHT = 21;
    private static final int MAX_ROWS = 6;
    private final List<PlayerTrackerScreen.PlayerData> players = new ArrayList<>();
    private PlayerTrackerScreen.SortMode sortMode = PlayerTrackerScreen.SortMode.NAME;
    private boolean ascending = true;
    private int scrollOffset;
    private int refreshTicks;
    private int visibleRows = 6;
    private int panelLeft;
    private int panelTop;
    private int panelHeight;

    public PlayerTrackerScreen() {
        super(Component.literal("Player Tracker"));
    }

    @Override
    protected void init() {
        this.visibleRows = Mth.clamp((this.height - 40 - 47 - 18) / 21, 1, 6);
        this.panelHeight = 47 + this.visibleRows * 21 + 18;
        this.panelLeft = (this.width - 216) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        int left = this.panelLeft + 6;
        int inner = 204;
        int buttonWidth = (inner - 8) / 3;
        this.addRenderableWidget(
            Button.builder(Component.literal("Name"), button -> this.toggleSort(PlayerTrackerScreen.SortMode.NAME))
                .bounds(left, this.panelTop + 28, buttonWidth, 14)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("Health"), button -> this.toggleSort(PlayerTrackerScreen.SortMode.HEALTH))
                .bounds(left + buttonWidth + 4, this.panelTop + 28, buttonWidth, 14)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("Distance"), button -> this.toggleSort(PlayerTrackerScreen.SortMode.DISTANCE))
                .bounds(left + (buttonWidth + 4) * 2, this.panelTop + 28, buttonWidth, 14)
                .build()
        );
        this.refreshPlayers();
    }

    @Override
    public void tick() {
        if (!GauntletAccess.isHoldingGauntlet(Minecraft.getInstance().player)) {
            this.onClose();
        } else {
            if (++this.refreshTicks >= 10) {
                this.refreshTicks = 0;
                this.refreshPlayers();
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GauntletGuiRenderer.renderUnblurredBackground(graphics);
        GauntletGuiRenderer.renderPanel(graphics, this.panelLeft, this.panelTop, 216, this.panelHeight, StoneTheme.TRACKER, Component.literal("Player Tracker"));
        int left = this.panelLeft + 6;
        int right = this.panelLeft + 216 - 6;
        String dimension = this.players.isEmpty() ? "" : this.players.get(0).dimension();
        graphics.drawString(this.font, this.font.plainSubstrByWidth(dimension, 110), left, this.panelTop + 17, -9472118, false);
        String summary = this.players.size() + " tracked  " + this.sortMode.label + (this.ascending ? " asc" : " desc");
        graphics.drawString(this.font, summary, right - this.font.width(summary), this.panelTop + 17, -8271651, false);
        int listTop = this.panelTop + 47;
        int listBottom = listTop + this.visibleRows * 21;
        GauntletGuiRenderer.drawWell(graphics, left - 1, listTop - 1, right + 1, listBottom + 1, StoneTheme.TRACKER);
        this.clampScroll();
        graphics.enableScissor(left, listTop, right, listBottom);

        for (int visible = 0; visible < this.visibleRows; visible++) {
            int index = this.scrollOffset + visible;
            if (index >= this.players.size()) {
                break;
            }

            this.renderPlayer(graphics, this.players.get(index), left, listTop + visible * 21, right - left);
        }

        graphics.disableScissor();
        if (this.players.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.literal("No players in this dimension"), this.panelLeft + 108, listTop + 8, -9472118);
        }

        GauntletGuiRenderer.drawScrollBar(
            graphics, right - 2, listTop, listBottom, StoneTheme.TRACKER, this.players.size(), this.visibleRows, this.scrollOffset
        );
        graphics.drawString(this.font, Component.literal("N / H / D sort  -  Esc close"), left, listBottom + 6, -10525067, false);
        GauntletGuiRenderer.renderWidgets(this, graphics, mouseX, mouseY, partialTick);
    }

    private void renderPlayer(GuiGraphics graphics, PlayerTrackerScreen.PlayerData data, int x, int y, int width) {
        GauntletGuiRenderer.drawRow(graphics, x, y, x + width, y + 21 - 1, StoneTheme.TRACKER, false, data.local());
        String distance = String.format(Locale.ROOT, "%.0fm", data.distance());
        String vitals = String.format(Locale.ROOT, "%.0f/%.0f", data.health(), data.maxHealth()) + (data.armor() > 0 ? "  +" + data.armor() : "");
        String coordinates = String.format(Locale.ROOT, "%.0f %.0f %.0f", data.x(), data.y(), data.z());
        int nameWidth = width - 14 - this.font.width(distance);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(data.name(), nameWidth), x + 5, y + 3, data.local() ? -7671041 : -1840656, false);
        graphics.drawString(this.font, distance, x + width - this.font.width(distance) - 5, y + 3, -7608656, false);
        graphics.drawString(this.font, coordinates, x + 5, y + 12, -8682348, false);
        float ratio = data.maxHealth() <= 0.0F ? 0.0F : Mth.clamp(data.health() / data.maxHealth(), 0.0F, 1.0F);
        int healthColor = ratio > 0.6F ? -12327817 : (ratio > 0.3F ? -15283 : -44188);
        graphics.drawString(this.font, vitals, x + width - this.font.width(vitals) - 5, y + 12, healthColor, false);
    }

    private void refreshPlayers() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player localPlayer = minecraft.player;
        this.players.clear();
        if (level != null && localPlayer != null) {
            for (Player player : level.players()) {
                double dx = player.getX() - localPlayer.getX();
                double dy = player.getY() - localPlayer.getY();
                double dz = player.getZ() - localPlayer.getZ();
                this.players
                    .add(
                        new PlayerTrackerScreen.PlayerData(
                            player.getName().getString(),
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            player.getHealth(),
                            player.getMaxHealth(),
                            player.getArmorValue(),
                            level.dimension().location().toString(),
                            Math.sqrt(dx * dx + dy * dy + dz * dz),
                            player.getUUID().equals(localPlayer.getUUID())
                        )
                    );
            }

            this.sortPlayers();
        }
    }

    private void toggleSort(PlayerTrackerScreen.SortMode mode) {
        if (this.sortMode == mode) {
            this.ascending = !this.ascending;
        } else {
            this.sortMode = mode;
            this.ascending = true;
        }

        this.sortPlayers();
    }

    private void sortPlayers() {
        Comparator<PlayerTrackerScreen.PlayerData> comparator = switch (this.sortMode) {
            case NAME -> Comparator.comparing(PlayerTrackerScreen.PlayerData::name, String.CASE_INSENSITIVE_ORDER);
            case HEALTH -> Comparator.comparingDouble(PlayerTrackerScreen.PlayerData::health);
            case DISTANCE -> Comparator.comparingDouble(PlayerTrackerScreen.PlayerData::distance);
        };
        this.players.sort(this.ascending ? comparator : comparator.reversed());
    }

    private void clampScroll() {
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, this.players.size() - this.visibleRows));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrollOffset = this.scrollOffset - (int)Math.signum(scrollY);
        this.clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 78) {
            this.toggleSort(PlayerTrackerScreen.SortMode.NAME);
            return true;
        } else if (keyCode == 72) {
            this.toggleSort(PlayerTrackerScreen.SortMode.HEALTH);
            return true;
        } else if (keyCode == 68) {
            this.toggleSort(PlayerTrackerScreen.SortMode.DISTANCE);
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record PlayerData(
        String name, double x, double y, double z, float health, float maxHealth, int armor, String dimension, double distance, boolean local
    ) {
    }

    private enum SortMode {
        NAME("name"),
        HEALTH("health"),
        DISTANCE("distance");

        private final String label;

        SortMode(String label) {
            this.label = label;
        }
    }
}
