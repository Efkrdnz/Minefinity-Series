package net.efkrdnz.minefinity.api.client.animation.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackState;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.efkrdnz.minefinity.api.client.animation.MinefinityClientAnimationLibrary;
import net.efkrdnz.minefinity.api.client.animation.MinefinityRealtimeAnimationClock;
import net.efkrdnz.minefinity.api.client.animation.MinefinityScopedPlayerAnimationPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.slf4j.Logger;

public final class MinefinityAnimationLoadScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PANEL_WIDTH = 700;
    private static final int PANEL_HEIGHT = 380;
    private static final int LIST_WIDTH = 330;
    private static final int ENTRIES_PER_PAGE = 8;
    private static final DateTimeFormatter MODIFIED_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault());
    private final MinefinityThirdPersonAnimationEditorScreen parent;
    private final MinefinityAnimationLibrary library;
    private final MinefinityAnimationLoadOperations operations;
    private final MinefinityAnimationLoadModel model;
    private final List<MinefinityAnimationLoadScreen.EntryButton> entryButtons = new ArrayList<>();
    private Component status = Component.translatable("screen.minefinity_core.animation_load.ready");
    private int statusColor = -7350107;
    private EditBox searchBox;
    private Button loadButton;
    private Button exportButton;
    private Button renameButton;
    private Button deleteButton;
    private Button previewButton;
    private MinefinityAnimationLoadPreview preview;
    private ResourceLocation previewedId;
    private ResourceLocation pendingDeleteId;
    private ResourceLocation pendingLoadId;
    private float previewYawDegrees = -25.0F;
    private float previewPitchDegrees = 5.0F;
    private boolean rotatingPreview;
    private boolean pendingSearchRebuild;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int previewLeft;
    private int previewTop;
    private int previewRight;
    private int previewBottom;

    public MinefinityAnimationLoadScreen(MinefinityThirdPersonAnimationEditorScreen parent, MinefinityAnimationLibrary.Snapshot snapshot) {
        this(parent, snapshot, MinefinityClientAnimationLibrary.library());
    }

    @Internal
    public MinefinityAnimationLoadScreen(
        MinefinityThirdPersonAnimationEditorScreen parent, MinefinityAnimationLibrary.Snapshot snapshot, MinefinityAnimationLibrary library
    ) {
        super(Component.translatable("screen.minefinity_core.animation_load.title"));
        this.parent = Objects.requireNonNull(parent, "parent");
        this.library = Objects.requireNonNull(library, "library");
        this.operations = new MinefinityAnimationLoadOperations(library);
        this.model = new MinefinityAnimationLoadModel(snapshot, 8);
    }

    public static void open(MinefinityThirdPersonAnimationEditorScreen parent, MinefinityAnimationLibrary.Snapshot snapshot) {
        Minecraft.getInstance().setScreen(new MinefinityAnimationLoadScreen(parent, snapshot));
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(700, this.width - 20);
        this.panelHeight = Math.min(380, this.height - 16);
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        int listWidth = Math.min(330, this.panelWidth / 2);
        int contentLeft = this.panelLeft + 10;
        int contentTop = this.panelTop + 30;
        int contentRight = this.panelLeft + this.panelWidth - 10;
        this.previewLeft = this.panelLeft + listWidth + 8;
        this.previewTop = contentTop;
        this.previewRight = contentRight;
        this.previewBottom = this.panelTop + Math.min(228, this.panelHeight - 142);
        this.searchBox = new EditBox(
            this.font, contentLeft, contentTop, listWidth - 18, 20, Component.translatable("screen.minefinity_core.animation_load.search")
        );
        this.searchBox.setMaxLength(128);
        this.searchBox.setHint(Component.translatable("screen.minefinity_core.animation_load.search_hint"));
        this.searchBox.setValue(this.model.query());
        this.searchBox.setResponder(this::changeSearch);
        this.addRenderableWidget(this.searchBox);
        this.entryButtons.clear();
        List<MinefinityAnimationLibrary.Entry> visibleEntries = this.model.visibleEntries();

        for (int index = 0; index < visibleEntries.size(); index++) {
            MinefinityAnimationLibrary.Entry entry = visibleEntries.get(index);
            Button button = Button.builder(entryLabel(entry), ignored -> this.selectEntry(entry))
                .bounds(contentLeft, contentTop + 25 + index * 21, listWidth - 18, 19)
                .build();
            button.setTooltip(Tooltip.create(Component.literal(entry.id() + "\n" + entry.clip().displayName())));
            this.addRenderableWidget(button);
            this.entryButtons.add(new MinefinityAnimationLoadScreen.EntryButton(entry.id(), button));
        }

        int pagerY = this.panelTop + Math.min(229, this.panelHeight - 116);
        Button previous = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.previous"), ignored -> this.changePage(-1))
                .bounds(contentLeft, pagerY, 72, 19)
                .build()
        );
        previous.active = this.model.hasPreviousPage();
        Button next = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.next"), ignored -> this.changePage(1))
                .bounds(contentLeft + listWidth - 90, pagerY, 72, 19)
                .build()
        );
        next.active = this.model.hasNextPage();
        int actionY = this.panelTop + this.panelHeight - 52;
        int actionWidth = (this.panelWidth - 36) / 5;
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.import"), ignored -> this.importAnimation())
                .bounds(this.panelLeft + 10, actionY, actionWidth, 20)
                .build()
        );
        this.exportButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.export"), ignored -> this.exportAnimation())
                .bounds(this.panelLeft + 14 + actionWidth, actionY, actionWidth, 20)
                .build()
        );
        this.renameButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.rename"), ignored -> this.renameAnimation())
                .bounds(this.panelLeft + 18 + actionWidth * 2, actionY, actionWidth, 20)
                .build()
        );
        this.deleteButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.delete"), ignored -> this.deleteAnimation())
                .bounds(this.panelLeft + 22 + actionWidth * 3, actionY, actionWidth, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.reload"), ignored -> this.reloadLibrary())
                .bounds(this.panelLeft + 26 + actionWidth * 4, actionY, actionWidth, 20)
                .build()
        );
        int bottomY = this.panelTop + this.panelHeight - 28;
        this.loadButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.load"), ignored -> this.loadSelected())
                .bounds(this.panelLeft + 10, bottomY, (this.panelWidth - 24) / 2, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.cancel"), ignored -> this.returnToEditor())
                .bounds(this.panelLeft + 14 + (this.panelWidth - 24) / 2, bottomY, (this.panelWidth - 24) / 2, 20)
                .build()
        );
        int previewButtonY = actionY - 25;
        this.previewButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.minefinity_core.animation_load.preview_restart"), ignored -> this.togglePreview())
                .bounds(this.previewLeft, previewButtonY, Math.max(80, this.previewRight - this.previewLeft), 19)
                .build()
        );
        this.ensurePreview();
        this.updateButtons(this.previewState());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 1711276032);
        int panelRight = this.panelLeft + this.panelWidth;
        int panelBottom = this.panelTop + this.panelHeight;
        graphics.fill(this.panelLeft, this.panelTop, panelRight, panelBottom, -266855904);
        graphics.fill(this.panelLeft, this.panelTop, panelRight, this.panelTop + 1, -11890462);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.panelTop + 10, -10902);
        graphics.fill(this.previewLeft, this.previewTop, this.previewRight, this.previewBottom, -15789802);
        graphics.renderOutline(this.previewLeft, this.previewTop, this.previewRight - this.previewLeft, this.previewBottom - this.previewTop, -13288633);
        this.renderPlayerPreview(graphics);
        graphics.drawCenteredString(
            this.font,
            Component.translatable("screen.minefinity_core.animation_load.rotate_hint"),
            (this.previewLeft + this.previewRight) / 2,
            this.previewTop + 6,
            -7497560
        );
        Optional<MinefinityAnimationLibrary.Entry> selected = this.model.selectedEntry();
        int detailY = this.previewBottom + 7;
        if (selected.isPresent()) {
            MinefinityAnimationLibrary.Entry entry = selected.get();
            graphics.drawCenteredString(
                this.font,
                this.font.plainSubstrByWidth(entry.clip().displayName(), this.previewRight - this.previewLeft - 12),
                (this.previewLeft + this.previewRight) / 2,
                detailY,
                -1
            );
            graphics.drawCenteredString(this.font, Component.literal(entry.id().toString()), (this.previewLeft + this.previewRight) / 2, detailY + 13, -8800001);
            graphics.drawCenteredString(
                this.font,
                Component.translatable(
                    "screen.minefinity_core.animation_load.metadata",
                    entry.clip().keyframeCount(),
                    formatSeconds(entry.clip().durationMicros()),
                    entry.clip().framesPerSecond(),
                    entry.clip().loopMode().name().toLowerCase(Locale.ROOT)
                ),
                (this.previewLeft + this.previewRight) / 2,
                detailY + 26,
                -3878689
            );
            graphics.drawCenteredString(
                this.font,
                Component.translatable(
                    "screen.minefinity_core.animation_load.modified", MODIFIED_FORMAT.format(Instant.ofEpochMilli(entry.lastModifiedMillis()))
                ),
                (this.previewLeft + this.previewRight) / 2,
                detailY + 39,
                -7497560
            );
        } else {
            graphics.drawCenteredString(
                this.font,
                Component.translatable("screen.minefinity_core.animation_load.no_selection"),
                (this.previewLeft + this.previewRight) / 2,
                detailY + 15,
                -7497560
            );
        }

        int listWidth = Math.min(330, this.panelWidth / 2);
        graphics.drawCenteredString(
            this.font,
            Component.translatable(
                "screen.minefinity_core.animation_load.page", this.model.pageIndex() + 1, this.model.pageCount(), this.model.matchingEntries().size()
            ),
            this.panelLeft + listWidth / 2,
            this.panelTop + Math.min(234, this.panelHeight - 111),
            -5589049
        );
        graphics.drawCenteredString(
            this.font,
            Component.translatable("screen.minefinity_core.animation_load.problems", this.model.snapshot().problems().size()),
            this.panelLeft + listWidth / 2,
            this.panelTop + Math.min(250, this.panelHeight - 95),
            this.model.snapshot().problems().isEmpty() ? -7350107 : -14739
        );
        graphics.drawCenteredString(this.font, this.status, this.panelLeft + listWidth / 2, this.panelTop + this.panelHeight - 72, this.statusColor);
        MinefinityAnimationPlaybackState previewState = this.previewState();
        this.updateButtons(previewState);

        for (Renderable renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.pendingSearchRebuild) {
            this.pendingSearchRebuild = false;
            this.closePreview();
            this.rebuildWidgets();
            this.setInitialFocus(this.searchBox);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.isOverPreview(mouseX, mouseY)) {
            this.rotatingPreview = true;
            this.clearConfirmations();
            return true;
        } else if (button == 1 && this.isOverPreview(mouseX, mouseY)) {
            this.previewYawDegrees = -25.0F;
            this.previewPitchDegrees = 5.0F;
            return true;
        } else {
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && this.rotatingPreview) {
            this.previewYawDegrees = Mth.wrapDegrees(this.previewYawDegrees + (float)dragX * 1.5F);
            this.previewPitchDegrees = Mth.clamp(this.previewPitchDegrees - (float)dragY * 1.5F, -35.0F, 35.0F);
            return true;
        } else {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.rotatingPreview) {
            this.rotatingPreview = false;
            return true;
        } else {
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public void removed() {
        this.closePreview();
        super.removed();
    }

    @Override
    public void onClose() {
        this.returnToEditor();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private void changeSearch(String query) {
        this.model.setQuery(query);
        this.clearConfirmations();
        this.pendingSearchRebuild = true;
    }

    private void changePage(int delta) {
        if (this.model.changePage(delta)) {
            this.clearConfirmations();
            this.closePreview();
            this.rebuildWidgets();
        }
    }

    private void selectEntry(MinefinityAnimationLibrary.Entry entry) {
        this.model.select(entry.id());
        this.clearConfirmations();
        this.attachPreview(entry);
        this.setStatus("screen.minefinity_core.animation_load.selected", -7350107, entry.id());
        this.rebuildWidgets();
    }

    private void ensurePreview() {
        Optional<MinefinityAnimationLibrary.Entry> selected = this.model.selectedEntry();
        if (selected.isEmpty()) {
            this.closePreview();
        } else {
            if (this.preview == null || !selected.get().id().equals(this.previewedId)) {
                this.attachPreview(selected.get());
            }
        }
    }

    private void attachPreview(MinefinityAnimationLibrary.Entry entry) {
        this.closePreview();
        this.preview = new MinefinityAnimationLoadPreview(entry.clip());
        this.previewedId = entry.id();
    }

    private void togglePreview() {
        this.clearConfirmations();
        if (this.preview == null) {
            this.ensurePreview();
        } else {
            try {
                MinefinityAnimationPlaybackState state = this.preview.togglePlayback();
                this.setStatus(
                    state == MinefinityAnimationPlaybackState.PLAYING
                        ? "screen.minefinity_core.animation_load.preview_playing"
                        : "screen.minefinity_core.animation_load.preview_paused",
                    -7350107
                );
                this.updateButtons(state);
            } catch (RuntimeException exception) {
                LOGGER.error("Could not toggle the animation load preview", exception);
                this.closePreview();
                this.setStatus("screen.minefinity_core.animation_load.preview_failed", -38037, usefulMessage(exception));
            }
        }
    }

    private MinefinityAnimationPlaybackState previewState() {
        if (this.preview == null) {
            return MinefinityAnimationPlaybackState.STOPPED;
        }

        try {
            return this.preview.status(MinefinityRealtimeAnimationClock.currentFrame()).state();
        } catch (RuntimeException exception) {
            LOGGER.warn("Stopped a failed animation load preview", exception);
            this.closePreview();
            return MinefinityAnimationPlaybackState.STOPPED;
        }
    }

    private void closePreview() {
        this.preview = null;
        this.previewedId = null;
    }

    private void renderPlayerPreview(GuiGraphics graphics) {
        if (this.minecraft != null && this.minecraft.player != null && !this.model.selectedEntry().isEmpty() && this.preview != null) {
            int height = Math.max(1, this.previewBottom - this.previewTop);
            int scale = Math.max(24, Math.min(72, height / 2));

            try (MinefinityScopedPlayerAnimationPose.Scope ignored = MinefinityScopedPlayerAnimationPose.push(
                    this.minecraft.player.getUUID(), this.preview.pose(MinefinityRealtimeAnimationClock.currentFrame())
                )) {
                InventoryScreen.renderEntityInInventoryFollowsAngle(
                    graphics,
                    this.previewLeft + 4,
                    this.previewTop + 4,
                    this.previewRight - 4,
                    this.previewBottom - 4,
                    scale,
                    0.0625F,
                    this.previewYawDegrees / 20.0F,
                    this.previewPitchDegrees / 20.0F,
                    this.minecraft.player
                );
            }
        }
    }

    private boolean isOverPreview(double mouseX, double mouseY) {
        return mouseX >= this.previewLeft && mouseX < this.previewRight && mouseY >= this.previewTop && mouseY < this.previewBottom;
    }

    private void importAnimation() {
        this.clearConfirmations();
        Optional<Path> selected = MinefinityAnimationFileDialogs.chooseImport(
            Component.translatable("screen.minefinity_core.animation_load.import_title"), this.library.root()
        );
        if (!selected.isEmpty()) {
            try {
                MinefinityAnimationLoadOperations.ChangeResult result;
                try {
                    result = this.operations.importFile(selected.get(), MinefinityAnimationLibrary.ConflictPolicy.FAIL);
                } catch (FileAlreadyExistsException exception) {
                    boolean replace = MinefinityAnimationFileDialogs.confirmReplace(
                        Component.translatable("screen.minefinity_core.animation_load.replace_title"),
                        Component.translatable("screen.minefinity_core.animation_load.import_replace")
                    );
                    if (!replace) {
                        return;
                    }

                    result = this.operations.importFile(selected.get(), MinefinityAnimationLibrary.ConflictPolicy.REPLACE);
                }

                this.acceptChange(result, "screen.minefinity_core.animation_load.import_success");
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Could not import Minefinity animation {}", selected.get(), exception);
                this.setStatus("screen.minefinity_core.animation_load.import_failed", -38037, usefulMessage(exception));
            }
        }
    }

    private void exportAnimation() {
        this.clearConfirmations();
        Optional<MinefinityAnimationLibrary.Entry> selected = this.model.selectedEntry();
        if (!selected.isEmpty()) {
            MinefinityAnimationLibrary.Entry entry = selected.get();
            String filename = entry.id().getPath().replace('/', '_') + ".json";
            Optional<Path> destination = MinefinityAnimationFileDialogs.chooseExport(
                Component.translatable("screen.minefinity_core.animation_load.export_title"), this.library.root().resolve(filename)
            );
            if (!destination.isEmpty()) {
                try {
                    MinefinityAnimationLibrary.ConflictPolicy policy = MinefinityAnimationLibrary.ConflictPolicy.FAIL;
                    if (Files.exists(destination.get())) {
                        boolean replace = MinefinityAnimationFileDialogs.confirmReplace(
                            Component.translatable("screen.minefinity_core.animation_load.replace_title"),
                            MinefinityAnimationEditorText.translatable("screen.minefinity_core.animation_load.export_replace", destination.get().getFileName())
                        );
                        if (!replace) {
                            return;
                        }

                        policy = MinefinityAnimationLibrary.ConflictPolicy.REPLACE;
                    }

                    Path exported = this.operations.exportFile(entry.id(), destination.get(), policy);
                    this.setStatus("screen.minefinity_core.animation_load.export_success", -7350107, exported);
                } catch (IOException | RuntimeException exception) {
                    LOGGER.error("Could not export Minefinity animation {}", entry.id(), exception);
                    this.setStatus("screen.minefinity_core.animation_load.export_failed", -38037, usefulMessage(exception));
                }
            }
        }
    }

    private void renameAnimation() {
        this.clearConfirmations();
        this.model.selectedEntry().ifPresent(entry -> this.minecraft.setScreen(new MinefinityAnimationRenameScreen(this, this.operations, entry)));
    }

    private void deleteAnimation() {
        Optional<MinefinityAnimationLibrary.Entry> selected = this.model.selectedEntry();
        if (!selected.isEmpty()) {
            ResourceLocation id = selected.get().id();
            if (!id.equals(this.pendingDeleteId)) {
                this.pendingDeleteId = id;
                this.pendingLoadId = null;
                this.setStatus("screen.minefinity_core.animation_load.delete_confirm", -14739, id);
            } else {
                this.clearConfirmations();

                try {
                    MinefinityAnimationLoadOperations.DeleteResult result = this.operations.delete(id);
                    this.model.replaceSnapshot(result.snapshot(), null);
                    this.closePreview();
                    this.ensurePreview();
                    this.setStatus(
                        result.deleted() ? "screen.minefinity_core.animation_load.delete_success" : "screen.minefinity_core.animation_load.delete_missing",
                        result.deleted() ? -7350107 : -14739,
                        id
                    );
                    this.rebuildWidgets();
                } catch (IOException | RuntimeException exception) {
                    LOGGER.error("Could not delete Minefinity animation {}", id, exception);
                    this.setStatus("screen.minefinity_core.animation_load.delete_failed", -38037, usefulMessage(exception));
                }
            }
        }
    }

    private void reloadLibrary() {
        this.clearConfirmations();

        try {
            MinefinityAnimationLibrary.Snapshot snapshot = this.operations.reload();
            this.model.replaceSnapshot(snapshot, null);
            this.closePreview();
            this.ensurePreview();
            this.setStatus(
                "screen.minefinity_core.animation_load.reload_success",
                snapshot.problems().isEmpty() ? -7350107 : -14739,
                snapshot.entries().size(),
                snapshot.problems().size()
            );
            this.rebuildWidgets();
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not reload the Minefinity animation load screen", exception);
            this.setStatus("screen.minefinity_core.animation_load.reload_failed", -38037, usefulMessage(exception));
        }
    }

    private void loadSelected() {
        Optional<MinefinityAnimationLibrary.Entry> selected = this.model.selectedEntry();
        if (!selected.isEmpty()) {
            ResourceLocation selectedId = selected.get().id();
            if (this.parent.hasUnsavedDocument() && !selectedId.equals(this.pendingLoadId)) {
                this.pendingLoadId = selectedId;
                this.pendingDeleteId = null;
                this.setStatus("screen.minefinity_core.animation_load.load_confirm", -14739);
            } else {
                try {
                    MinefinityAnimationLibrary.Snapshot snapshot = this.operations.reload();
                    MinefinityAnimationLibrary.Entry latest = snapshot.find(selectedId)
                        .orElseThrow(() -> new IllegalArgumentException("Animation no longer exists: " + selectedId));
                    this.parent.acceptLibrarySnapshot(snapshot);
                    this.minecraft.setScreen(this.parent);
                    this.parent.acceptLoadedAnimation(latest);
                } catch (IOException | RuntimeException exception) {
                    LOGGER.error("Could not load Minefinity animation {}", selectedId, exception);
                    this.setStatus("screen.minefinity_core.animation_load.load_failed", -38037, usefulMessage(exception));
                }
            }
        }
    }

    private void returnToEditor() {
        this.parent.acceptLibrarySnapshot(this.model.snapshot());
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    void acceptRenamed(MinefinityAnimationLoadOperations.ChangeResult result) {
        this.model.setQuery("");
        this.model.replaceSnapshot(result.snapshot(), result.entry().id());
        this.closePreview();
        this.setStatus("screen.minefinity_core.animation_load.rename_success", -7350107, result.entry().id());
    }

    private void acceptChange(MinefinityAnimationLoadOperations.ChangeResult result, String successKey) {
        this.model.setQuery("");
        this.model.replaceSnapshot(result.snapshot(), result.entry().id());
        this.closePreview();
        this.ensurePreview();
        this.setStatus(successKey, -7350107, result.entry().id());
        this.rebuildWidgets();
    }

    private void updateButtons(MinefinityAnimationPlaybackState previewState) {
        boolean hasSelection = this.model.selectedEntry().isPresent();
        if (this.loadButton != null) {
            this.loadButton.active = hasSelection;
        }

        if (this.exportButton != null) {
            this.exportButton.active = hasSelection;
        }

        if (this.renameButton != null) {
            this.renameButton.active = hasSelection;
        }

        if (this.deleteButton != null) {
            this.deleteButton.active = hasSelection;
        }

        if (this.previewButton != null) {
            this.previewButton.active = this.preview != null;

            this.previewButton.setMessage(Component.translatable(switch (previewState) {
                case PLAYING -> "screen.minefinity_core.animation_load.preview_pause";
                case PAUSED -> "screen.minefinity_core.animation_load.preview_resume";
                default -> "screen.minefinity_core.animation_load.preview_restart";
            }));
        }

        ResourceLocation selectedId = this.model.selectedEntry().map(MinefinityAnimationLibrary.Entry::id).orElse(null);

        for (MinefinityAnimationLoadScreen.EntryButton entryButton : this.entryButtons) {
            entryButton.button().active = !entryButton.id().equals(selectedId);
        }
    }

    private void clearConfirmations() {
        this.pendingDeleteId = null;
        this.pendingLoadId = null;
    }

    private void setStatus(String key, int color, Object... arguments) {
        this.status = MinefinityAnimationEditorText.translatable(key, arguments);
        this.statusColor = color;
    }

    private static Component entryLabel(MinefinityAnimationLibrary.Entry entry) {
        return Component.literal(entry.clip().displayName() + "  [" + entry.id() + "]");
    }

    private static String formatSeconds(long micros) {
        return String.format(Locale.ROOT, "%.3f", micros / 1000000.0);
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        return message != null && !message.isBlank() ? message : exception.getClass().getSimpleName();
    }

    private record EntryButton(ResourceLocation id, Button button) {
    }
}
