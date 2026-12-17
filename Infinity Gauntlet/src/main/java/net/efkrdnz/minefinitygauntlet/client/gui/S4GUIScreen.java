package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.S4GUIButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.S4GUIMenu;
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

public class S4GUIScreen extends AbstractContainerScreen<S4GUIMenu> {
    private static final HashMap<String, Object> guistate = S4GUIMenu.guistate;
    private static final int FIELD_Y = 18;
    private static final int FIELD_PITCH = 18;
    private static final int LABEL_WIDTH = 14;
    private final Level world;
    private final int x;
    private final int y;
    private final int z;
    private final Player entity;
    EditBox tppx;
    EditBox tppy;
    EditBox tppz;
    Button button_empty;

    public S4GUIScreen(S4GUIMenu container, Inventory inventory, Component text) {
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
        if (Minecraft.getInstance().screen instanceof S4GUIScreen sc) {
            textstate.put("textin:tppx", sc.tppx.getValue());
            textstate.put("textin:tppy", sc.tppy.getValue());
            textstate.put("textin:tppz", sc.tppz.getValue());
        }

        return textstate;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.tppx.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.tppy.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.tppz.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int gx, int gy) {
        GauntletGuiRenderer.renderPanel(
            guiGraphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, StoneTheme.SPACE, Component.literal("Coordinate Portal")
        );
        int labelLeft = this.leftPos + 6;
        int fieldLeft = labelLeft + 14;
        int fieldWidth = this.imageWidth - 12 - 14;
        String[] labels = new String[]{"X", "Y", "Z"};

        for (int i = 0; i < 3; i++) {
            int rowY = this.topPos + 18 + i * 18;
            guiGraphics.drawString(this.font, labels[i], labelLeft, rowY + 4, -7432277, false);
            GauntletGuiRenderer.drawInput(guiGraphics, fieldLeft, rowY, fieldWidth, 14, StoneTheme.SPACE);
        }

        guiGraphics.drawString(this.font, Component.literal("Coordinates step in 0.1 blocks."), labelLeft, this.topPos + 74, -9472118, false);
    }

    @Override
    public boolean keyPressed(int key, int b, int c) {
        if (key == 256) {
            this.minecraft.player.closeContainer();
            return true;
        } else if (key == 257 || key == 335) {
            this.button_empty.onPress();
            return true;
        } else if (this.tppx.isFocused()) {
            return this.tppx.keyPressed(key, b, c);
        } else if (this.tppy.isFocused()) {
            return this.tppy.keyPressed(key, b, c);
        } else {
            return this.tppz.isFocused() ? this.tppz.keyPressed(key, b, c) : super.keyPressed(key, b, c);
        }
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        String tppxValue = this.tppx.getValue();
        String tppyValue = this.tppy.getValue();
        String tppzValue = this.tppz.getValue();
        super.resize(minecraft, width, height);
        this.tppx.setValue(tppxValue);
        this.tppy.setValue(tppyValue);
        this.tppz.setValue(tppzValue);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    public void init() {
        super.init();
        int fieldLeft = this.leftPos + 6 + 14;
        int fieldWidth = this.imageWidth - 12 - 14;
        this.tppx = this.field(fieldLeft, this.topPos + 18, fieldWidth, "gui.minefinity_gauntlet.s_4_gui.tppx");
        guistate.put("text:tppx", this.tppx);
        this.addWidget(this.tppx);
        this.tppy = this.field(fieldLeft, this.topPos + 18 + 18, fieldWidth, "gui.minefinity_gauntlet.s_4_gui.tppy");
        guistate.put("text:tppy", this.tppy);
        this.addWidget(this.tppy);
        this.tppz = this.field(fieldLeft, this.topPos + 18 + 36, fieldWidth, "gui.minefinity_gauntlet.s_4_gui.tppz");
        guistate.put("text:tppz", this.tppz);
        this.addWidget(this.tppz);
        this.button_empty = Button.builder(Component.literal("Create Portal"), e -> {
                PacketDistributor.sendToServer(new S4GUIButtonMessage(0, this.x, this.y, this.z, getEditBoxAndCheckBoxValues()));
                S4GUIButtonMessage.handleButtonAction(this.entity, 0, this.x, this.y, this.z, getEditBoxAndCheckBoxValues());
            })
            .bounds(this.leftPos + (this.imageWidth - 100) / 2, this.topPos + 86, 100, 18)
            .tooltip(Tooltip.create(Component.translatable("gui.minefinity_gauntlet.s_4_gui.tooltip_confirm_the_portal")))
            .build();
        guistate.put("button:button_empty", this.button_empty);
        this.addRenderableWidget(this.button_empty);
    }

    private EditBox field(int x, int y, int width, final String translationKey) {
        EditBox box = new EditBox(this.font, x + 4, y + 1, width - 8, 12, Component.translatable(translationKey)) {
            @Override
            public void insertText(String text) {
                super.insertText(text);
                this.setSuggestion(this.getValue().isEmpty() ? Component.translatable(translationKey).getString() : null);
            }

            @Override
            public void moveCursorTo(int pos, boolean flag) {
                super.moveCursorTo(pos, flag);
                this.setSuggestion(this.getValue().isEmpty() ? Component.translatable(translationKey).getString() : null);
            }
        };
        box.setMaxLength(32767);
        box.setBordered(false);
        box.setSuggestion(Component.translatable(translationKey).getString());
        return box;
    }
}
