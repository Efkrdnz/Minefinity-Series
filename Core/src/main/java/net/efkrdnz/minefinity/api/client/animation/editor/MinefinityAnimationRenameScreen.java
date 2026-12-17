package net.efkrdnz.minefinity.api.client.animation.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

final class MinefinityAnimationRenameScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PANEL_WIDTH = 430;
    private static final int PANEL_HEIGHT = 176;
    private final MinefinityAnimationLoadScreen parent;
    private final MinefinityAnimationLoadOperations operations;
    private final MinefinityAnimationLibrary.Entry entry;
    private EditBox idBox;
    private EditBox nameBox;
    private Component status = Component.translatable("screen.minefinity_core.animation_rename.ready");
    private int statusColor = -5589049;
    private ResourceLocation armedReplacementId;
    private String armedReplacementName;

    MinefinityAnimationRenameScreen(MinefinityAnimationLoadScreen parent, MinefinityAnimationLoadOperations operations, MinefinityAnimationLibrary.Entry entry) {
        super(Component.translatable("screen.minefinity_core.animation_rename.title"));
        this.parent = Objects.requireNonNull(parent, "parent");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.entry = Objects.requireNonNull(entry, "entry");
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(430, this.width - 20);
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - 176) / 2;
        this.idBox = new EditBox(this.font, left + 12, top + 45, panelWidth - 24, 20, Component.translatable("screen.minefinity_core.animation_rename.id"));
        this.idBox.setMaxLength(255);
        this.idBox.setValue(this.entry.id().toString());
        this.idBox.setResponder(ignored -> this.disarmReplacement());
        this.addRenderableWidget(this.idBox);
        this.nameBox = new EditBox(this.font, left + 12, top + 88, panelWidth - 24, 20, Component.translatable("screen.minefinity_core.animation_rename.name"));
        this.nameBox.setMaxLength(128);
        this.nameBox.setValue(this.entry.clip().displayName());
        this.nameBox.setResponder(ignored -> this.disarmReplacement());
        this.addRenderableWidget(this.nameBox);
        int buttonWidth = (panelWidth - 28) / 2;
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_rename.confirm"), ignored -> this.confirmRename())
                .bounds(left + 12, top + 141, buttonWidth, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.cancel"), ignored -> this.returnToLoadScreen())
                .bounds(left + 16 + buttonWidth, top + 141, buttonWidth, 20)
                .build()
        );
        this.setInitialFocus(this.idBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 1711276032);
        int panelWidth = Math.min(430, this.width - 20);
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - 176) / 2;
        graphics.fill(left, top, left + panelWidth, top + 176, -266855904);
        graphics.fill(left, top, left + panelWidth, top + 1, -11890462);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, top + 10, -10902);
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_rename.id"), left + 12, top + 33, -3878689, false);
        graphics.drawString(this.font, Component.translatable("screen.minefinity_core.animation_rename.name"), left + 12, top + 76, -3878689, false);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, top + 118, this.statusColor);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        this.returnToLoadScreen();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private void confirmRename() {
        try {
            ResourceLocation newId = MinefinityAnimationLoadOperations.parseAnimationId(this.idBox.getValue());
            String displayName = this.nameBox.getValue();
            boolean replacementArmed = newId.equals(this.armedReplacementId) && displayName.equals(this.armedReplacementName);
            MinefinityAnimationLibrary.ConflictPolicy policy = replacementArmed
                ? MinefinityAnimationLibrary.ConflictPolicy.REPLACE
                : MinefinityAnimationLibrary.ConflictPolicy.FAIL;

            MinefinityAnimationLoadOperations.ChangeResult result;
            try {
                result = this.operations.rename(this.entry.id(), newId, displayName, policy);
            } catch (FileAlreadyExistsException exception) {
                this.armedReplacementId = newId;
                this.armedReplacementName = displayName;
                this.setStatus("screen.minefinity_core.animation_rename.replace_confirm", -14739, newId);
                return;
            }

            this.parent.acceptRenamed(result);
            if (this.minecraft != null) {
                this.minecraft.setScreen(this.parent);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not rename Minefinity animation {}", this.entry.id(), exception);
            this.setStatus("screen.minefinity_core.animation_rename.failed", -38037, usefulMessage(exception));
        }
    }

    private void disarmReplacement() {
        this.armedReplacementId = null;
        this.armedReplacementName = null;
    }

    private void returnToLoadScreen() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private void setStatus(String key, int color, Object... arguments) {
        this.status = MinefinityAnimationEditorText.translatable(key, arguments);
        this.statusColor = color;
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        return message != null && !message.isBlank() ? message : exception.getClass().getSimpleName();
    }
}
