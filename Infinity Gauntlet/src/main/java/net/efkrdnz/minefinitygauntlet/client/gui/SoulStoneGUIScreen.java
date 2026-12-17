package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SoulStoneGUIButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SoulStoneGUIMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public class SoulStoneGUIScreen extends AbstractContainerScreen<SoulStoneGUIMenu> {
    private static final HashMap<String, Object> guistate = SoulStoneGUIMenu.guistate;
    private static final int ROWS = 10;
    private static final int LIST_Y = 18;
    private static final int ACTION_WIDTH = 50;
    private final Level world;
    private final int x;
    private final int y;
    private final int z;
    private final Player entity;
    private final List<String> entityNames = new ArrayList<>();
    private final Button[] releaseButtons = new Button[10];
    Button btnScrollUp;
    Button btnScrollDown;
    private int scrollOffset;

    public SoulStoneGUIScreen(SoulStoneGUIMenu container, Inventory inventory, Component text) {
        super(container, inventory, text);
        this.world = container.world;
        this.x = container.x;
        this.y = container.y;
        this.z = container.z;
        this.entity = container.entity;
        this.imageWidth = 176;
        this.imageHeight = 202;
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        return new HashMap<>();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.updateEntityList();
        this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, Math.max(0, this.entityNames.size() - 10)));

        for (int row = 0; row < 10; row++) {
            this.releaseButtons[row].active = this.scrollOffset + row < this.entityNames.size();
        }

        this.btnScrollUp.active = this.scrollOffset > 0;
        this.btnScrollDown.active = this.scrollOffset < Math.max(0, this.entityNames.size() - 10);
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int gx, int gy) {
        GauntletGuiRenderer.renderPanel(
            guiGraphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, StoneTheme.SOUL, Component.literal("Captured Entities")
        );
        int left = this.leftPos + 6;
        int right = this.leftPos + this.imageWidth - 6;
        int listBottom = this.topPos + 18 + 160;
        GauntletGuiRenderer.drawWell(guiGraphics, left - 1, this.topPos + 18 - 1, right + 1, listBottom, StoneTheme.SOUL);
        int nameWidth = right - 50 - 4 - (left + 5);

        for (int row = 0; row < 10; row++) {
            int rowY = this.topPos + 18 + row * 16;
            int index = this.scrollOffset + row;
            boolean filled = index < this.entityNames.size();
            GauntletGuiRenderer.drawRow(guiGraphics, left, rowY, right, rowY + 16 - 1, StoneTheme.SOUL, false, false);
            guiGraphics.drawString(
                this.font,
                filled ? this.font.plainSubstrByWidth(this.entityNames.get(index), nameWidth) : "-",
                left + 5,
                rowY + 4,
                filled ? -1581356 : -10525067,
                false
            );
        }

        int total = this.entityNames.size();
        String pageInfo = total == 0
            ? "No entities"
            : this.scrollOffset + 1 + "-" + (this.scrollOffset + Math.min(10, total - this.scrollOffset)) + "/" + total;
        guiGraphics.drawString(this.font, pageInfo, left, listBottom + 6, -18852, false);
    }

    @Override
    public boolean keyPressed(int key, int b, int c) {
        if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else {
            return super.keyPressed(key, b, c);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Math.max(0, Math.min(this.scrollOffset - (int)Math.signum(scrollY), Math.max(0, this.entityNames.size() - 10)));
        if (next != this.scrollOffset) {
            this.scrollOffset = next;
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    public void init() {
        super.init();
        this.scrollOffset = 0;
        this.updateEntityList();
        int right = this.leftPos + this.imageWidth - 6;

        for (int row = 0; row < 10; row++) {
            int slotIndex = row;
            Button release = Button.builder(Component.literal("Release"), e -> this.press(this.scrollOffset + slotIndex))
                .bounds(right - 50, this.topPos + 18 + row * 16 + 1, 50, 13)
                .build();
            this.releaseButtons[row] = release;
            guistate.put("button:release_" + row, release);
            this.addRenderableWidget(release);
        }

        int footerY = this.topPos + 18 + 160 + 3;
        this.btnScrollUp = Button.builder(Component.literal("Up"), e -> this.scrollOffset = Math.max(0, this.scrollOffset - 1))
            .bounds(right - 56, footerY, 26, 14)
            .build();
        guistate.put("button:btnScrollUp", this.btnScrollUp);
        this.addRenderableWidget(this.btnScrollUp);
        this.btnScrollDown = Button.builder(
                Component.literal("Down"), e -> this.scrollOffset = Math.min(Math.max(0, this.entityNames.size() - 10), this.scrollOffset + 1)
            )
            .bounds(right - 28, footerY, 28, 14)
            .build();
        guistate.put("button:btnScrollDown", this.btnScrollDown);
        this.addRenderableWidget(this.btnScrollDown);
    }

    private void press(int index) {
        HashMap<String, String> state = getEditBoxAndCheckBoxValues();
        PacketDistributor.sendToServer(new SoulStoneGUIButtonMessage(index, this.x, this.y, this.z, state));
        SoulStoneGUIButtonMessage.handleButtonAction(this.entity, index, this.x, this.y, this.z, state);
    }

    private void updateEntityList() {
        this.entityNames.clear();
        CompoundTag playerData = this.entity.getPersistentData();
        ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);

        for (int i = 0; i < capturedList.size(); i++) {
            String entityId = capturedList.getCompound(i).getString("id");
            String name = "Unknown";
            if (!entityId.isEmpty()) {
                try {
                    EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(entityId));
                    if (type != null) {
                        name = type.getDescription().getString();
                    }
                } catch (Exception exception) {
                    name = "Unknown";
                }
            }

            this.entityNames.add(name);
        }
    }
}
