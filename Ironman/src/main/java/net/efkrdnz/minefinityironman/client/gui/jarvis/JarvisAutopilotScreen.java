package net.efkrdnz.minefinityironman.client.gui.jarvis;

import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationPayload;
import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationResultPayload;
import net.efkrdnz.minefinityironman.network.jarvis.OpenAutopilotScreenPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class JarvisAutopilotScreen extends Screen {
    private static final int MAX_PANEL_WIDTH = 392;
    private static final int MAX_PANEL_HEIGHT = 300;
    private static final int ROW_HEIGHT = 22;
    private static final int CYAN = -11147265;
    private static final int GOLD = -19635;
    private static final int RED = -39312;
    private static final int TEXT = -854534;
    private static final int MUTED = -7563094;
    private final OpenAutopilotScreenPayload payload;
    private EditBox xField;
    private EditBox yField;
    private EditBox zField;
    private Button paceButton;
    private Button confirmButton;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int listTop;
    private int listBottom;
    private int scrollOffset;
    private boolean maximumSpeed;
    private boolean awaitingResult;
    private String status = "Select a saved place or enter destination coordinates.";
    private boolean statusError;

    public JarvisAutopilotScreen(OpenAutopilotScreenPayload payload) {
        super(Component.literal("JARVIS Autopilot"));
        this.payload = payload;
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(392, this.width - 20);
        this.panelHeight = Math.min(300, this.height - 16);
        this.left = (this.width - this.panelWidth) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        int innerLeft = this.left + 10;
        int innerWidth = this.panelWidth - 20;
        int fieldGap = 4;
        int fieldWidth = (innerWidth - fieldGap * 2) / 3;
        int fieldY = this.top + 52;
        this.xField = this.coordinateField(innerLeft, fieldY, fieldWidth, "X", this.payload.currentX());
        this.yField = this.coordinateField(innerLeft + fieldWidth + fieldGap, fieldY, fieldWidth, "Y", this.payload.currentY());
        this.zField = this.coordinateField(innerLeft + (fieldWidth + fieldGap) * 2, fieldY, fieldWidth, "Z", this.payload.currentZ());
        int controlsY = this.top + 78;
        int paceWidth = Math.min(132, Math.max(104, innerWidth / 3));
        this.paceButton = this.addRenderableWidget(
            Button.builder(this.paceLabel(), button -> this.togglePace()).bounds(innerLeft, controlsY, paceWidth, 20).build()
        );
        int cancelWidth = 58;
        int confirmWidth = 76;
        this.confirmButton = this.addRenderableWidget(
            Button.builder(Component.literal("CONFIRM"), button -> this.confirm())
                .bounds(this.left + this.panelWidth - 10 - cancelWidth - confirmWidth - 4, controlsY, confirmWidth, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("CANCEL"), button -> this.onClose())
                .bounds(this.left + this.panelWidth - 10 - cancelWidth, controlsY, cancelWidth, 20)
                .build()
        );
        this.listTop = this.top + 119;
        this.listBottom = this.top + this.panelHeight - 27;
        this.clampScroll();
    }

    private EditBox coordinateField(int x, int y, int width, String axis, int value) {
        EditBox field = new EditBox(this.font, x, y, width, 20, Component.literal(axis + " coordinate"));
        field.setMaxLength(9);
        field.setFilter(candidate -> candidate.matches("-?\\d{0,8}"));
        field.setValue(Integer.toString(value));
        return this.addRenderableWidget(field);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackgroundChrome(graphics);
        int right = this.left + this.panelWidth;
        int bottom = this.top + this.panelHeight;
        graphics.fill(this.left, this.top, right, bottom, -234156008);
        graphics.fillGradient(this.left + 1, this.top + 1, right - 1, this.top + 22, -530770146, -802483944);
        drawBorder(graphics, this.left, this.top, right, bottom, -4702649);
        graphics.fill(this.left + 1, this.top + 22, right - 1, this.top + 23, -19635);
        graphics.drawString(this.font, "JARVIS // AUTOPILOT DESTINATION", this.left + 10, this.top + 7, -5694, false);
        String dimension = this.payload.dimension().toString();
        graphics.drawString(this.font, "DIMENSION  " + dimension, this.left + 10, this.top + 29, -11147265, false);
        graphics.drawString(this.font, "X", this.xField.getX() + 2, this.top + 42, -7563094, false);
        graphics.drawString(this.font, "Y", this.yField.getX() + 2, this.top + 42, -7563094, false);
        graphics.drawString(this.font, "Z", this.zField.getX() + 2, this.top + 42, -7563094, false);
        graphics.drawString(this.font, "SAVED DESTINATIONS IN THIS DIMENSION", this.left + 10, this.top + 106, -7563094, false);
        String count = Integer.toString(this.payload.destinations().size());
        graphics.drawString(
            this.font, count, right - 10 - this.font.width(count), this.top + 106, this.payload.destinations().isEmpty() ? -7563094 : -11147265, false
        );
        this.renderDestinations(graphics, mouseX, mouseY);
        String visibleStatus = this.font.plainSubstrByWidth(this.status, this.panelWidth - 20);
        graphics.drawString(this.font, visibleStatus, this.left + 10, bottom - 18, this.statusError ? -39312 : -7563094, false);

        for (Renderable renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderBackgroundChrome(GuiGraphics graphics) {
        graphics.fillGradient(0, 0, this.width, this.height, -1307963368, -805042678);

        for (int y = 3; y < this.height; y += 6) {
            graphics.fill(0, y, this.width, y + 1, 268435456);
        }
    }

    private void renderDestinations(GuiGraphics graphics, int mouseX, int mouseY) {
        int listLeft = this.left + 10;
        int listRight = this.left + this.panelWidth - 10;
        graphics.fill(listLeft, this.listTop, listRight, this.listBottom, -1341781488);
        drawBorder(graphics, listLeft, this.listTop, listRight, this.listBottom, 1715789813);
        if (this.payload.destinations().isEmpty()) {
            graphics.drawCenteredString(this.font, "NO SAVED PLACES IN THIS DIMENSION", (listLeft + listRight) / 2, this.listTop + 12, -7563094);
        } else {
            int visibleRows = this.visibleRows();
            graphics.enableScissor(listLeft + 1, this.listTop + 1, listRight - 1, this.listBottom - 1);

            for (int row = 0; row < visibleRows; row++) {
                int index = this.scrollOffset + row;
                if (index >= this.payload.destinations().size()) {
                    break;
                }

                OpenAutopilotScreenPayload.SavedDestination destination = this.payload.destinations().get(index);
                int rowTop = this.listTop + 1 + row * 22;
                boolean hovered = mouseX >= listLeft + 1 && mouseX < listRight - 1 && mouseY >= rowTop && mouseY < rowTop + 22;
                if (hovered) {
                    graphics.fill(listLeft + 1, rowTop, listRight - 1, rowTop + 22, 1430244069);
                }

                int accent = destination.home() ? -19635 : -11147265;
                graphics.fill(listLeft + 3, rowTop + 4, listLeft + 5, rowTop + 22 - 4, accent);
                String coordinates = destination.x() + "  " + destination.y() + "  " + destination.z();
                int coordinatesWidth = this.font.width(coordinates);
                int nameWidth = Math.max(12, listRight - listLeft - coordinatesWidth - 24);
                String name = this.font.plainSubstrByWidth(destination.name(), nameWidth);
                graphics.drawString(this.font, name, listLeft + 9, rowTop + 7, -854534, false);
                graphics.drawString(this.font, coordinates, listRight - coordinatesWidth - 6, rowTop + 7, accent, false);
            }

            graphics.disableScissor();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= this.left + 10 && mouseX < this.left + this.panelWidth - 10 && mouseY >= this.listTop && mouseY < this.listBottom) {
            int row = (int)((mouseY - this.listTop - 1.0) / 22.0);
            int index = this.scrollOffset + Math.max(0, row);
            if (index < this.payload.destinations().size()) {
                this.select(this.payload.destinations().get(index));
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.left + 10 && mouseX < this.left + this.panelWidth - 10 && mouseY >= this.listTop && mouseY < this.listBottom && scrollY != 0.0) {
            this.scrollOffset = this.scrollOffset - (int)Math.signum(scrollY);
            this.clampScroll();
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode != 257 && keyCode != 335) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        this.confirm();
        return true;
    }

    @Override
    public void tick() {
        if (this.minecraft.player != null && this.minecraft.level != null) {
            if (!this.minecraft.level.dimension().location().equals(this.payload.dimension())) {
                this.status = "Dimension changed. Close this screen and ask JARVIS again.";
                this.statusError = true;
                this.setInputEnabled(false);
            }
        } else {
            this.onClose();
        }
    }

    public void acceptResult(AutopilotDestinationResultPayload result) {
        this.awaitingResult = false;
        if (result.started()) {
            this.minecraft.setScreen(null);
        } else {
            this.status = result.message().isBlank() ? "Autopilot rejected that destination." : result.message();
            this.statusError = true;
            this.setInputEnabled(true);
        }
    }

    private void select(OpenAutopilotScreenPayload.SavedDestination destination) {
        if (!this.awaitingResult) {
            this.xField.setValue(Integer.toString(destination.x()));
            this.yField.setValue(Integer.toString(destination.y()));
            this.zField.setValue(Integer.toString(destination.z()));
            this.status = destination.name() + " selected. Confirm to engage autopilot.";
            this.statusError = false;
        }
    }

    private void togglePace() {
        if (!this.awaitingResult) {
            this.maximumSpeed = !this.maximumSpeed;
            this.paceButton.setMessage(this.paceLabel());
            this.status = this.maximumSpeed
                ? "Maximum-speed cruise selected. Leggings and reactor headroom are required."
                : "Normal autopilot cruise selected.";
            this.statusError = false;
        }
    }

    private Component paceLabel() {
        return Component.literal(this.maximumSpeed ? "PACE: MAX SPEED" : "PACE: NORMAL");
    }

    private void confirm() {
        if (!this.awaitingResult) {
            try {
                int x = Integer.parseInt(this.xField.getValue());
                int y = Integer.parseInt(this.yField.getValue());
                int z = Integer.parseInt(this.zField.getValue());
                this.awaitingResult = true;
                this.statusError = false;
                this.status = "JARVIS is validating the route...";
                this.setInputEnabled(false);
                PacketDistributor.sendToServer(new AutopilotDestinationPayload(this.payload.dimension(), x, y, z, this.maximumSpeed));
            } catch (NumberFormatException exception) {
                this.status = "Enter a valid whole number for X, Y, and Z.";
                this.statusError = true;
            }
        }
    }

    private void setInputEnabled(boolean enabled) {
        this.xField.setEditable(enabled);
        this.yField.setEditable(enabled);
        this.zField.setEditable(enabled);
        this.paceButton.active = enabled;
        this.confirmButton.active = enabled;
    }

    private int visibleRows() {
        return Math.max(1, (this.listBottom - this.listTop - 2) / 22);
    }

    private void clampScroll() {
        int maximum = Math.max(0, this.payload.destinations().size() - this.visibleRows());
        this.scrollOffset = Math.clamp(this.scrollOffset, 0, maximum);
    }

    private static void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top + 1, left + 1, bottom - 1, color);
        graphics.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
