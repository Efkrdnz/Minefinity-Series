package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.FindTpGUIButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.FindTpGUIMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public class FindTpGUIScreen extends AbstractContainerScreen<FindTpGUIMenu> {
    private static final HashMap<String, Object> guistate = FindTpGUIMenu.guistate;
    private static final int FIELD_Y = 18;
    private static final int FIELD_PITCH = 18;
    private static final int LABEL_WIDTH = 46;
    private final Level world;
    private final int x;
    private final int y;
    private final int z;
    private final Player entity;
    EditBox rad;
    EditBox type;
    EditBox dur;
    Button button_empty;

    public FindTpGUIScreen(FindTpGUIMenu container, Inventory inventory, Component text) {
        super(container, inventory, text);
        this.world = container.world;
        this.x = container.x;
        this.y = container.y;
        this.z = container.z;
        this.entity = container.entity;
        this.imageWidth = 176;
        this.imageHeight = 110;
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        HashMap<String, String> textstate = new HashMap<>();
        if (Minecraft.getInstance().screen instanceof FindTpGUIScreen sc) {
            textstate.put("textin:rad", sc.rad.getValue());
            textstate.put("textin:type", sc.type.getValue());
            textstate.put("textin:dur", sc.dur.getValue());
        }

        return textstate;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.rad.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.type.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.dur.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int gx, int gy) {
        GauntletGuiRenderer.renderPanel(
            guiGraphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, StoneTheme.TRACKER, Component.literal("Entity Portal")
        );
        int labelLeft = this.leftPos + 6;
        int fieldLeft = labelLeft + 46;
        int fieldWidth = this.imageWidth - 12 - 46;
        String[] keys = new String[]{
            "gui.minefinity_gauntlet.find_tp_gui.rad", "gui.minefinity_gauntlet.find_tp_gui.type", "gui.minefinity_gauntlet.find_tp_gui.dur"
        };

        for (int i = 0; i < 3; i++) {
            int rowY = this.topPos + 18 + i * 18;
            guiGraphics.drawString(this.font, Component.translatable(keys[i]), labelLeft, rowY + 4, -7432277, false);
            GauntletGuiRenderer.drawInput(guiGraphics, fieldLeft, rowY, fieldWidth, 14, StoneTheme.TRACKER);
        }

        guiGraphics.drawString(this.font, Component.literal("Radius in blocks, duration in seconds."), labelLeft, this.topPos + 74, -9472118, false);
    }

    @Override
    public boolean keyPressed(int key, int b, int c) {
        if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else if (key == 257 || key == 335) {
            this.button_empty.onPress();
            return true;
        } else if (this.rad.isFocused()) {
            return this.rad.keyPressed(key, b, c);
        } else if (this.type.isFocused()) {
            return this.type.keyPressed(key, b, c);
        } else {
            return this.dur.isFocused() ? this.dur.keyPressed(key, b, c) : super.keyPressed(key, b, c);
        }
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        String radValue = this.rad.getValue();
        String typeValue = this.type.getValue();
        String durValue = this.dur.getValue();
        super.resize(minecraft, width, height);
        this.rad.setValue(radValue);
        this.type.setValue(typeValue);
        this.dur.setValue(durValue);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    public void init() {
        super.init();
        int fieldLeft = this.leftPos + 6 + 46;
        int fieldWidth = this.imageWidth - 12 - 46;
        this.rad = this.field(fieldLeft, this.topPos + 18, fieldWidth, "16");
        guistate.put("text:rad", this.rad);
        this.addWidget(this.rad);
        this.type = this.field(fieldLeft, this.topPos + 18 + 18, fieldWidth, "minecraft:cow");
        guistate.put("text:type", this.type);
        this.addWidget(this.type);
        this.dur = this.field(fieldLeft, this.topPos + 18 + 36, fieldWidth, "10");
        guistate.put("text:dur", this.dur);
        this.addWidget(this.dur);
        this.button_empty = Button.builder(Component.literal("Create Portal"), e -> {
                PacketDistributor.sendToServer(new FindTpGUIButtonMessage(0, this.x, this.y, this.z, getEditBoxAndCheckBoxValues()));
                FindTpGUIButtonMessage.handleButtonAction(this.entity, 0, this.x, this.y, this.z, getEditBoxAndCheckBoxValues());
            })
            .bounds(this.leftPos + (this.imageWidth - 100) / 2, this.topPos + 86, 100, 18)
            .tooltip(Tooltip.create(Component.translatable("gui.minefinity_gauntlet.find_tp_gui.tooltip_confirm_the_portal")))
            .build();
        guistate.put("button:button_empty", this.button_empty);
        this.addRenderableWidget(this.button_empty);
    }

    private EditBox field(int x, int y, int width, final String example) {
        EditBox box = new EditBox(this.font, x + 4, y + 1, width - 8, 12, Component.literal(example)) {
            @Override
            public void insertText(String text) {
                super.insertText(text);
                this.setSuggestion(this.getValue().isEmpty() ? example : null);
            }

            @Override
            public void moveCursorTo(int pos, boolean flag) {
                super.moveCursorTo(pos, flag);
                this.setSuggestion(this.getValue().isEmpty() ? example : null);
            }
        };
        box.setMaxLength(32767);
        box.setBordered(false);
        box.setSuggestion(example);
        return box;
    }
}
