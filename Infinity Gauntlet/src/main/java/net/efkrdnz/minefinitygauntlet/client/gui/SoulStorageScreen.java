package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SoulStorageButtonMessage;
import net.efkrdnz.minefinitygauntlet.network.SoulStorageSyncMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStorageMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SoulStorageScreen extends AbstractContainerScreen<SoulStorageMenu> {
    private static final HashMap<String, Object> guistate = SoulStorageMenu.guistate;
    private static final int ROWS = 10;
    private static final int LIST_Y = 18;
    private static final int ACTION_WIDTH = 50;
    private final int x;
    private final int y;
    private final int z;
    private final Button[] summonButtons = new Button[10];
    private List<String> entityIds = List.of();
    private SoulStorageSyncMessage.ClientSnapshot appliedSnapshot;
    private int scrollOffset;
    private boolean syncPending = true;
    Button button_empty;
    Button button_empty1;

    public SoulStorageScreen(SoulStorageMenu container, Inventory inventory, Component text) {
        super(container, inventory, text);
        this.x = container.x;
        this.y = container.y;
        this.z = container.z;
        this.imageWidth = 176;
        this.imageHeight = 202;
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        return new HashMap<>();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.applySnapshot();

        for (int row = 0; row < 10; row++) {
            this.summonButtons[row].active = !this.syncPending && this.scrollOffset + row < this.entityIds.size();
        }

        this.button_empty.active = !this.syncPending && this.scrollOffset > 0;
        this.button_empty1.active = !this.syncPending && this.scrollOffset < this.maxScrollOffset();
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int gx, int gy) {
        GauntletGuiRenderer.renderPanel(
            guiGraphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, StoneTheme.SOUL, Component.literal("Soul Storage")
        );
        int left = this.leftPos + 6;
        int right = this.leftPos + this.imageWidth - 6;
        int listBottom = this.topPos + 18 + 160;
        GauntletGuiRenderer.drawWell(guiGraphics, left - 1, this.topPos + 18 - 1, right + 1, listBottom, StoneTheme.SOUL);
        int nameWidth = right - 50 - 4 - (left + 5);

        for (int row = 0; row < 10; row++) {
            int rowY = this.topPos + 18 + row * 16;
            String name = this.nameAt(row);
            GauntletGuiRenderer.drawRow(guiGraphics, left, rowY, right, rowY + 16 - 1, StoneTheme.SOUL, false, false);
            guiGraphics.drawString(
                this.font,
                name.isEmpty() ? "-" : this.font.plainSubstrByWidth(name, nameWidth),
                left + 5,
                rowY + 4,
                name.isEmpty() ? -10525067 : -1581356,
                false
            );
        }

        int total = this.entityIds.size();
        String pageInfo = total == 0
            ? (this.syncPending ? "Loading..." : "No entities")
            : this.scrollOffset + 1 + "-" + (this.scrollOffset + Math.min(10, total - this.scrollOffset)) + "/" + total;
        guiGraphics.drawString(this.font, pageInfo, left, listBottom + 6, -18852, false);
    }

    @Override
    public boolean keyPressed(int key, int b, int c) {
        if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else if ((key == 265 || key == 266) && this.button_empty != null) {
            this.button_empty.onPress();
            return true;
        } else if ((key == 264 || key == 267) && this.button_empty1 != null) {
            this.button_empty1.onPress();
            return true;
        } else {
            return super.keyPressed(key, b, c);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0.0 && this.button_empty != null && this.button_empty.active) {
            this.button_empty.onPress();
        } else {
            if (!(scrollY < 0.0) || this.button_empty1 == null || !this.button_empty1.active) {
                return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            }

            this.button_empty1.onPress();
        }

        return true;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    public void init() {
        super.init();
        SoulStorageSyncMessage.clearClientSnapshot();
        this.entityIds = List.of();
        this.appliedSnapshot = null;
        this.scrollOffset = 0;
        this.syncPending = true;
        int right = this.leftPos + this.imageWidth - 6;

        for (int row = 0; row < 10; row++) {
            int buttonId = row;
            Button summon = Button.builder(
                    Component.translatable("gui.minefinity_gauntlet.soul_storage.button_summon" + (row == 0 ? "" : row)), e -> this.press(buttonId)
                )
                .bounds(right - 50, this.topPos + 18 + row * 16 + 1, 50, 13)
                .build();
            this.summonButtons[row] = summon;
            guistate.put("button:button_summon" + (row == 0 ? "" : row), summon);
            this.addRenderableWidget(summon);
        }

        int footerY = this.topPos + 18 + 160 + 3;
        this.button_empty = Button.builder(Component.translatable("gui.minefinity_gauntlet.soul_storage.button_empty"), e -> this.press(10))
            .bounds(right - 56, footerY, 26, 14)
            .build();
        guistate.put("button:button_empty", this.button_empty);
        this.addRenderableWidget(this.button_empty);
        this.button_empty1 = Button.builder(Component.translatable("gui.minefinity_gauntlet.soul_storage.button_empty1"), e -> this.press(11))
            .bounds(right - 28, footerY, 28, 14)
            .build();
        guistate.put("button:button_empty1", this.button_empty1);
        this.addRenderableWidget(this.button_empty1);
        PacketDistributor.sendToServer(SoulStorageSyncMessage.request(this.menu.containerId));
    }

    private String nameAt(int row) {
        int index = this.scrollOffset + row;
        if (index >= 0 && index < this.entityIds.size()) {
            String entityId = this.entityIds.get(index);
            if (entityId.isEmpty()) {
                return "Unknown";
            }

            try {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(entityId));
                return type == null ? entityId : type.getDescription().getString();
            } catch (Exception exception) {
                return entityId;
            }
        } else {
            return "";
        }
    }

    private void press(int buttonId) {
        if (!this.syncPending) {
            if (buttonId == 10) {
                this.scrollOffset = Math.max(0, this.scrollOffset - 1);
            } else if (buttonId == 11) {
                this.scrollOffset = Math.min(this.maxScrollOffset(), this.scrollOffset + 1);
            }

            this.syncPending = true;
            HashMap<String, String> state = getEditBoxAndCheckBoxValues();
            PacketDistributor.sendToServer(new SoulStorageButtonMessage(buttonId, this.x, this.y, this.z, state));
        }
    }

    private void applySnapshot() {
        SoulStorageSyncMessage.ClientSnapshot snapshot = SoulStorageSyncMessage.clientSnapshot(this.menu.containerId);
        if (snapshot != this.appliedSnapshot) {
            this.appliedSnapshot = snapshot;
            this.entityIds = snapshot.entityIds();
            this.scrollOffset = Math.max(0, Math.min(snapshot.scrollOffset(), this.maxScrollOffset()));
            this.syncPending = snapshot.containerId() != this.menu.containerId;
        }
    }

    private int maxScrollOffset() {
        return Math.max(0, this.entityIds.size() - 10);
    }
}
