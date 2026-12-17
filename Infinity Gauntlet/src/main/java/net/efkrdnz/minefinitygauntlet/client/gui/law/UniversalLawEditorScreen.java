package net.efkrdnz.minefinitygauntlet.client.gui.law;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class UniversalLawEditorScreen extends Screen {
    private static final int MAX_HISTORY = 32;
    private static final int MAX_NODES = 128;
    private static final int MAX_ACTIONS = 64;
    private static final int MAX_DEPTH = 12;
    private static final int ROW = 16;
    private static final double MIN_CANVAS_ZOOM = 0.65;
    private static final double MAX_CANVAS_ZOOM = 1.6;
    private static final int CANVAS_CARD_WIDTH = 172;
    private static final int CANVAS_CARD_HEIGHT = 30;
    private static final int CANVAS_ROW_GAP = 12;
    private static final int CANVAS_DEPTH_STEP = 58;
    private static final List<UniversalLawEditorScreen.NodeDefinition> DEFINITIONS = createDefinitions();
    private static final List<String> SCOPES = List.of("personal", "dimension", "world");
    private static final List<String> MATCHER_TYPES = List.of(
        "player_uuid", "player_name", "entity_uuid", "entity_type", "entity_tag", "custom_name", "team", "owner"
    );
    private static final List<String> OWNER_EXCEPTION_MODES = List.of("none", "while_holding_full_gauntlet", "while_carrying_full_gauntlet");
    private CompoundTag envelope;
    private CompoundTag draft;
    private final int authoritativeSlot;
    private final int expectedRevision;
    private final boolean existingLaw;
    private final ArrayDeque<CompoundTag> undo = new ArrayDeque<>();
    private final ArrayDeque<CompoundTag> redo = new ArrayDeque<>();
    private final List<UniversalLawEditorScreen.LabelDraw> inspectorLabels = new ArrayList<>();
    private EditBox nameField;
    private EditBox paletteSearchField;
    private String paletteSearch = "";
    private String appliedSearch = "";
    private UniversalLawEditorScreen.Category paletteCategory = UniversalLawEditorScreen.Category.EVENTS;
    private UniversalLawEditorScreen.Pane activePane = UniversalLawEditorScreen.Pane.PROCEDURE;
    private UniversalLawEditorScreen.InsertMode insertMode = UniversalLawEditorScreen.InsertMode.ROOT;
    private String selectedPath = "Trigger";
    private UUID selectedNodeId = UniversalLaw.NIL_UUID;
    private int paletteScroll;
    private int procedureScroll;
    private int inspectorScroll;
    private boolean dirty;
    private boolean discardArmed;
    private int discardTicks;
    private String resultMessage = "Build a trigger and procedure, then validate it.";
    private int resultColor = -8550504;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int paneTop;
    private int paneBottom;
    private boolean wide;
    private boolean compactHeight;
    private UniversalLawEditorScreen.PaneRect paletteRect = UniversalLawEditorScreen.PaneRect.EMPTY;
    private UniversalLawEditorScreen.PaneRect procedureRect = UniversalLawEditorScreen.PaneRect.EMPTY;
    private UniversalLawEditorScreen.PaneRect inspectorRect = UniversalLawEditorScreen.PaneRect.EMPTY;
    private UniversalLawEditorScreen.PaneRect canvasRect = UniversalLawEditorScreen.PaneRect.EMPTY;
    private List<UniversalLawEditorScreen.PaletteHit> paletteHits = List.of();
    private List<UniversalLawEditorScreen.ProcedureHit> procedureHits = List.of();
    private List<UniversalLawEditorScreen.CanvasEntry> canvasEntries = List.of();
    private List<UniversalLawEditorScreen.CanvasLink> canvasLinks = List.of();
    private UniversalLawEditorScreen.CanvasBounds canvasBounds = UniversalLawEditorScreen.CanvasBounds.EMPTY;
    private double canvasPanX;
    private double canvasPanY;
    private double canvasZoom = 1.0;
    private boolean canvasViewInitialized;
    private boolean canvasPanning;
    private boolean horizontalScrollDragging;
    private boolean verticalScrollDragging;
    private double gestureLastX;
    private double gestureLastY;
    private UniversalLawEditorScreen.DragState dragState;
    private UniversalLawEditorScreen.DropTarget currentDropTarget;
    private UniversalLawEditorScreen.NodeContextMenu nodeContextMenu;
    private long nextClientRequestId = 1L;
    private long pendingClientRequestId;
    private int pendingDraftFingerprint;

    public UniversalLawEditorScreen(CompoundTag serverData) {
        super(Component.literal("Universal Law Editor"));
        this.envelope = serverData == null ? new CompoundTag() : serverData.copy();
        CompoundTag source = this.envelope.contains("Law", 10) ? this.envelope.getCompound("Law") : this.envelope;
        this.draft = source == null ? new CompoundTag() : source.copy();
        int snapshotSlot = this.envelope.contains("Slot", 99) ? this.envelope.getInt("Slot") : this.draft.getInt("Slot");
        this.authoritativeSlot = Mth.clamp(snapshotSlot, 1, 5);
        this.existingLaw = this.envelope.contains("Exists") ? this.envelope.getBoolean("Exists") : this.draft.getInt("Revision") > 0;
        this.expectedRevision = this.envelope.contains("ExpectedRevision", 99)
            ? this.envelope.getInt("ExpectedRevision")
            : (this.existingLaw ? this.draft.getInt("Revision") : -1);
        this.ensureDraftShape();
        this.selectedNodeId = nodeId(this.draft.getCompound("Trigger"));
        this.draft.putInt("Slot", this.authoritativeSlot);
    }

    @Override
    protected void init() {
        this.panelWidth = Math.max(1, Math.min(960, this.width - 12));
        this.panelHeight = Math.max(1, Math.min(520, this.height - 12));
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        this.compactHeight = this.panelHeight < 180;
        this.wide = this.panelWidth >= 600 && this.panelHeight >= 250;
        this.paneTop = this.panelTop + (this.wide ? 60 : (this.compactHeight ? 49 : 79));
        this.paneBottom = this.panelTop + this.panelHeight - (this.compactHeight ? 12 : 31);
        this.inspectorLabels.clear();
        this.paletteHits = List.of();
        this.procedureHits = List.of();
        int left = this.panelLeft + 6;
        int inner = Math.max(20, this.panelWidth - 12);
        int firstRowY = this.panelTop + (this.compactHeight ? 14 : 18);
        int scopeWidth = Math.min(68, Math.max(42, inner / 5));
        int stateWidth = Math.min(54, Math.max(38, inner / 6));
        int nameWidth = Math.max(36, inner - scopeWidth - stateWidth - 8);
        this.nameField = new EditBox(this.font, left + 3, firstRowY + 1, nameWidth - 6, 14, Component.literal("Law name"));
        this.nameField.setBordered(false);
        this.nameField.setMaxLength(48);
        this.nameField.setValue(this.draft.getString("Name"));
        this.nameField.setHint(Component.literal("Law name"));
        this.nameField.setResponder(value -> {
            if (!value.equals(this.draft.getString("Name"))) {
                this.pushUndo();
                this.draft.putString("Name", value);
                this.dirty = true;
                this.discardArmed = false;
                this.resultMessage = "Name changed; validate when the procedure is ready.";
                this.resultColor = -8550504;
            }
        });
        this.nameField.setTooltip(Tooltip.create(Component.literal("A descriptive name, up to 48 characters. The server trims surrounding spaces.")));
        this.addRenderableWidget(this.nameField);
        Button runtimeState = Button.builder(
                Component.literal(this.existingLaw ? (this.draft.getBoolean("Enabled") ? "Active" : "Inactive") : "New"), button -> {}
            )
            .bounds(left + nameWidth + 4, firstRowY, stateWidth, 16)
            .tooltip(Tooltip.create(Component.literal("Read-only runtime state. Save the definition, then enable or disable it from the Law Manager.")))
            .build();
        runtimeState.active = false;
        this.addRenderableWidget(runtimeState);
        this.addRenderableWidget(
            Button.builder(Component.literal(this.scopeLabel()), button -> this.cycleScope())
                .bounds(left + nameWidth + stateWidth + 8, firstRowY, scopeWidth, 16)
                .tooltip(
                    Tooltip.create(
                        Component.literal(
                            "Cycle Personal, Dimension, and World. Dimension binds to your current dimension when saved; the server verifies Infinity authority."
                        )
                    )
                )
                .build()
        );
        int actionY = this.panelTop + (this.compactHeight ? 31 : 38);
        int actionCount = this.compactHeight ? 7 : 6;
        int actionWidth = Math.max(18, (inner - (actionCount - 1) * 3) / actionCount);
        int actionStart = left;
        if (this.compactHeight) {
            this.addRenderableWidget(Button.builder(Component.literal(this.activePane.label.substring(0, 1)), button -> {
                this.activePane = this.activePane.next();
                this.rebuildEditor();
            }).bounds(actionStart, actionY, actionWidth, 16).tooltip(Tooltip.create(Component.literal("Switch editor pane: " + this.activePane.label))).build());
            actionStart += actionWidth + 3;
        }

        String undoLabel = this.compactHeight ? "U" : "Undo";
        String redoLabel = this.compactHeight ? "R" : "Redo";
        Button undoButton = Button.builder(Component.literal(undoLabel), button -> this.undo())
            .bounds(actionStart, actionY, actionWidth, 16)
            .tooltip(Tooltip.create(Component.literal("Undo the latest structural or value edit. Shortcut: Ctrl+Z.")))
            .build();
        undoButton.active = !this.undo.isEmpty();
        this.addRenderableWidget(undoButton);
        Button redoButton = Button.builder(Component.literal(redoLabel), button -> this.redo())
            .bounds(actionStart + actionWidth + 3, actionY, actionWidth, 16)
            .tooltip(Tooltip.create(Component.literal("Reapply the latest undone edit. Shortcut: Ctrl+Y.")))
            .build();
        redoButton.active = !this.redo.isEmpty();
        this.addRenderableWidget(redoButton);
        this.addRenderableWidget(
            Button.builder(Component.literal(this.compactHeight ? "Val" : "Validate"), button -> this.validateDraft())
                .bounds(actionStart + (actionWidth + 3) * 2, actionY, actionWidth, 16)
                .tooltip(Tooltip.create(Component.literal("Ask the server to type-check every block, branch, value, scope, and safety bound.")))
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal(this.compactHeight ? "Dry" : "Dry Run"), button -> this.dryRun())
                .bounds(actionStart + (actionWidth + 3) * 3, actionY, actionWidth, 16)
                .tooltip(Tooltip.create(Component.literal("Simulate matching and action planning on the server without changing the world.")))
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("Save"), button -> this.saveDraft())
                .bounds(actionStart + (actionWidth + 3) * 4, actionY, actionWidth, 16)
                .tooltip(
                    Tooltip.create(Component.literal("Server-validate and persist this exact revision. Concurrent edits are rejected instead of overwritten."))
                )
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal(this.discardArmed ? "Discard?" : (this.compactHeight ? "Back" : "Cancel")), button -> this.cancelEditor())
                .bounds(actionStart + (actionWidth + 3) * 5, actionY, left + inner - (actionStart + (actionWidth + 3) * 5), 16)
                .tooltip(Tooltip.create(Component.literal(this.dirty ? "Unsaved changes require a second confirmation." : "Return to the Law Manager.")))
                .build()
        );
        if (!this.wide && !this.compactHeight) {
            this.addPaneTabs(left, inner);
        }

        this.calculatePaneRects(left, inner);
        if (this.wide || this.activePane == UniversalLawEditorScreen.Pane.PALETTE) {
            this.addPaletteWidgets();
        }

        if (this.wide || this.activePane == UniversalLawEditorScreen.Pane.PROCEDURE) {
            this.addProcedureWidgets();
        }

        if (this.wide || this.activePane == UniversalLawEditorScreen.Pane.INSPECTOR) {
            this.addInspectorWidgets();
        }
    }

    private void addPaneTabs(int left, int inner) {
        int y = this.panelTop + 59;
        int width = Math.max(20, (inner - 6) / 3);

        for (int index = 0; index < UniversalLawEditorScreen.Pane.values().length; index++) {
            UniversalLawEditorScreen.Pane pane = UniversalLawEditorScreen.Pane.values()[index];
            Button tab = Button.builder(Component.literal(pane.label), button -> {
                this.activePane = pane;
                this.rebuildEditor();
            }).bounds(left + index * (width + 3), y, index == 2 ? inner - (width + 3) * 2 : width, 16).build();
            tab.active = pane != this.activePane;
            this.addRenderableWidget(tab);
        }
    }

    private void calculatePaneRects(int left, int inner) {
        int paneHeight = Math.max(1, this.paneBottom - this.paneTop);
        if (!this.wide) {
            UniversalLawEditorScreen.PaneRect only = new UniversalLawEditorScreen.PaneRect(left, this.paneTop, inner, paneHeight);
            this.paletteRect = this.activePane == UniversalLawEditorScreen.Pane.PALETTE ? only : UniversalLawEditorScreen.PaneRect.EMPTY;
            this.procedureRect = this.activePane == UniversalLawEditorScreen.Pane.PROCEDURE ? only : UniversalLawEditorScreen.PaneRect.EMPTY;
            this.inspectorRect = this.activePane == UniversalLawEditorScreen.Pane.INSPECTOR ? only : UniversalLawEditorScreen.PaneRect.EMPTY;
        } else {
            int gap = 4;
            int paletteWidth = Mth.clamp(inner * 22 / 100, 138, 184);
            int inspectorWidth = Mth.clamp(inner * 25 / 100, 174, 228);
            int procedureWidth = inner - paletteWidth - inspectorWidth - gap * 2;
            this.paletteRect = new UniversalLawEditorScreen.PaneRect(left, this.paneTop, paletteWidth, paneHeight);
            this.procedureRect = new UniversalLawEditorScreen.PaneRect(left + paletteWidth + gap, this.paneTop, procedureWidth, paneHeight);
            this.inspectorRect = new UniversalLawEditorScreen.PaneRect(left + paletteWidth + procedureWidth + gap * 2, this.paneTop, inspectorWidth, paneHeight);
        }
    }

    private void addPaletteWidgets() {
        UniversalLawEditorScreen.PaneRect rect = this.paletteRect;
        ArrayList<UniversalLawEditorScreen.PaletteHit> hits = new ArrayList<>();
        int controlY = rect.y + 16;
        int categoryWidth = Math.min(78, Math.max(52, rect.width / 2));
        this.addRenderableWidget(
            Button.builder(Component.literal(this.paletteCategory.label), button -> {
                    this.paletteCategory = this.paletteCategory.next();
                    this.paletteScroll = 0;
                    this.rebuildEditor();
                })
                .bounds(rect.x + 2, controlY, categoryWidth, 14)
                .tooltip(Tooltip.create(Component.literal("Cycle Events, Targets, Conditions, Flow, and all six Stone action palettes.")))
                .build()
        );
        this.paletteSearchField = new EditBox(
            this.font, rect.x + categoryWidth + 6, controlY + 1, Math.max(20, rect.width - categoryWidth - 10), 12, Component.literal("Search blocks")
        );
        this.paletteSearchField.setBordered(false);
        this.paletteSearchField.setMaxLength(32);
        this.paletteSearchField.setValue(this.paletteSearch);
        this.paletteSearchField.setHint(Component.literal("Search + Enter"));
        this.paletteSearchField.setResponder(value -> this.paletteSearch = value);
        this.paletteSearchField.setTooltip(Tooltip.create(Component.literal("Filter the current category by block name or stable ID, then press Enter.")));
        this.addRenderableWidget(this.paletteSearchField);
        List<UniversalLawEditorScreen.NodeDefinition> shown = this.filteredPalette();
        int listY = rect.y + 33;
        int visible = Math.max(1, (rect.bottom() - listY - 2) / 16);
        this.paletteScroll = Mth.clamp(this.paletteScroll, 0, Math.max(0, shown.size() - visible));

        for (int row = 0; row < visible && this.paletteScroll + row < shown.size(); row++) {
            UniversalLawEditorScreen.NodeDefinition definition = shown.get(this.paletteScroll + row);
            UniversalLawEditorScreen.PaneRect hit = new UniversalLawEditorScreen.PaneRect(rect.x + 2, listY + row * 16, rect.width - 7, 15);
            hits.add(new UniversalLawEditorScreen.PaletteHit(hit, definition));
            this.addRenderableWidget(
                new UniversalLawEditorScreen.LawRowButton(
                    hit.x,
                    hit.y,
                    hit.width,
                    hit.height,
                    Component.literal(definition.label),
                    definition.theme,
                    false,
                    "",
                    () -> this.addDefinition(definition),
                    definitionTooltip(definition, null)
                )
            );
        }

        this.paletteHits = List.copyOf(hits);
    }

    private void addProcedureWidgets() {
        UniversalLawEditorScreen.PaneRect rect = this.procedureRect;
        this.procedureHits = List.of();
        int toolsY = rect.y + 16;
        if (this.wide) {
            int x = rect.x + 2;
            int right = rect.right() - 2;
            int modeWidth = Math.min(76, Math.max(52, rect.width / 5));
            this.addRenderableWidget(
                Button.builder(Component.literal("Add " + this.insertMode.label), button -> {
                        this.insertMode = this.insertMode.next();
                        this.rebuildEditor();
                    })
                    .bounds(x, toolsY, modeWidth, 14)
                    .tooltip(Tooltip.create(Component.literal("Click-add destination. Dragged cards use their highlighted semantic drop zone.")))
                    .build()
            );
            x += modeWidth + 2;
            this.addRenderableWidget(
                Button.builder(Component.literal("Fit"), button -> this.fitCanvas())
                    .bounds(x, toolsY, 28, 14)
                    .tooltip(Tooltip.create(Component.literal("Frame the complete procedure. Shortcut: F.")))
                    .build()
            );
            x += 30;
            this.addRenderableWidget(
                Button.builder(
                        Component.literal("-"),
                        button -> this.zoomCanvasAt(this.canvasRect.x + this.canvasRect.width / 2.0, this.canvasRect.y + this.canvasRect.height / 2.0, -0.12)
                    )
                    .bounds(x, toolsY, 16, 14)
                    .tooltip(Tooltip.create(Component.literal("Zoom out. Ctrl+mouse wheel also zooms.")))
                    .build()
            );
            x += 18;
            this.addRenderableWidget(
                Button.builder(
                        Component.literal("+"),
                        button -> this.zoomCanvasAt(this.canvasRect.x + this.canvasRect.width / 2.0, this.canvasRect.y + this.canvasRect.height / 2.0, 0.12)
                    )
                    .bounds(x, toolsY, 16, 14)
                    .tooltip(Tooltip.create(Component.literal("Zoom in. Ctrl+mouse wheel also zooms.")))
                    .build()
            );
            x += 18;
            int elseWidth = Math.max(28, Math.min(48, (right - x - 2) / 2));
            Button elseIf = Button.builder(Component.literal("+Else If"), button -> this.armBranchInsert(UniversalLawEditorScreen.InsertMode.ELSE_IF))
                .bounds(x, toolsY, elseWidth, 14)
                .tooltip(Tooltip.create(Component.literal("Choose a condition from the palette to append an Else If gate.")))
                .build();
            elseIf.active = this.selectedConditionOwner() != null;
            this.addRenderableWidget(elseIf);
            x += elseWidth + 2;
            Button otherwise = Button.builder(Component.literal("+Else"), button -> this.armBranchInsert(UniversalLawEditorScreen.InsertMode.ELSE))
                .bounds(x, toolsY, Math.max(16, right - x), 14)
                .tooltip(Tooltip.create(Component.literal("Route the next palette card into this condition's Else lane.")))
                .build();
            otherwise.active = this.selectedConditionOwner() != null;
            this.addRenderableWidget(otherwise);
            this.canvasRect = new UniversalLawEditorScreen.PaneRect(rect.x + 2, rect.y + 33, Math.max(1, rect.width - 4), Math.max(1, rect.height - 35));
            this.rebuildCanvasLayout();
            if (!this.canvasViewInitialized) {
                this.canvasViewInitialized = true;
                this.fitCanvas();
            }
        } else {
            this.canvasRect = UniversalLawEditorScreen.PaneRect.EMPTY;
            int modeWidth = Math.min(72, Math.max(55, rect.width - 85));
            this.addRenderableWidget(Button.builder(Component.literal("Add " + this.insertMode.label), button -> {
                this.insertMode = this.insertMode.next();
                this.rebuildEditor();
            }).bounds(rect.x + 2, toolsY, modeWidth, 14).tooltip(Tooltip.create(Component.literal("Choose where the next palette block is inserted"))).build());
            int remaining = Math.max(15, rect.width - modeWidth - 8);
            int toolWidth = Math.max(15, remaining / 4);
            int toolX = rect.x + modeWidth + 5;
            this.addRenderableWidget(
                Button.builder(Component.literal("↑"), button -> this.moveSelected(-1))
                    .bounds(toolX, toolsY, toolWidth, 14)
                    .tooltip(Tooltip.create(Component.literal("Move selected block up")))
                    .build()
            );
            this.addRenderableWidget(
                Button.builder(Component.literal("↓"), button -> this.moveSelected(1))
                    .bounds(toolX + toolWidth, toolsY, toolWidth, 14)
                    .tooltip(Tooltip.create(Component.literal("Move selected block down")))
                    .build()
            );
            this.addRenderableWidget(
                Button.builder(Component.literal("<"), button -> this.moveSelectedOut())
                    .bounds(toolX + toolWidth * 2, toolsY, toolWidth, 14)
                    .tooltip(Tooltip.create(Component.literal("Move selected block out one branch")))
                    .build()
            );
            this.addRenderableWidget(
                Button.builder(Component.literal("X"), button -> this.deleteSelected(true))
                    .bounds(toolX + toolWidth * 3, toolsY, rect.x + rect.width - (toolX + toolWidth * 3) - 2, 14)
                    .tooltip(Tooltip.create(Component.literal("Delete the selected block and all descendants. Right-click a row for both removal choices.")))
                    .build()
            );
            List<UniversalLawEditorScreen.FlatNode> nodes = this.flattenNodes();
            ArrayList<UniversalLawEditorScreen.ProcedureHit> hits = new ArrayList<>();
            int listY = rect.y + 33;
            int visible = Math.max(1, (rect.bottom() - listY - 2) / 16);
            this.procedureScroll = Mth.clamp(this.procedureScroll, 0, Math.max(0, nodes.size() - visible));

            for (int row = 0; row < visible && this.procedureScroll + row < nodes.size(); row++) {
                UniversalLawEditorScreen.FlatNode flat = nodes.get(this.procedureScroll + row);
                UniversalLawEditorScreen.NodeDefinition definition = definition(flat.type());
                String branch = flat.branchLabel.isBlank() ? (flat.depth > 0 ? (flat.otherwiseBranch ? "ELSE  " : "THEN  ") : "") : flat.branchLabel + "  ";
                String label = flat.trigger ? "WHEN  " + definition.label : indent(flat.depth) + branch + definition.label;
                UniversalLawEditorScreen.PaneRect hit = new UniversalLawEditorScreen.PaneRect(rect.x + 2, listY + row * 16, rect.width - 7, 15);
                hits.add(new UniversalLawEditorScreen.ProcedureHit(hit, flat.nodeId));
                this.addRenderableWidget(
                    new UniversalLawEditorScreen.LawRowButton(
                        rect.x + 2,
                        listY + row * 16,
                        rect.width - 7,
                        15,
                        Component.literal(label),
                        definition.theme,
                        flat.nodeId.equals(this.selectedNodeId),
                        flat.trigger ? "trigger" : "",
                        () -> this.selectNode(flat),
                        definitionTooltip(definition, flat)
                    )
                );
            }

            this.procedureHits = List.copyOf(hits);
        }
    }

    private void addInspectorWidgets() {
        UniversalLawEditorScreen.PaneRect rect = this.inspectorRect;
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        if (selected != null) {
            if (selected.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
                this.addExceptionWidgets(rect, selected.tag);
            } else {
                UniversalLawEditorScreen.NodeDefinition definition = definition(selected.type());
                CompoundTag parameters = parameters(selected.tag);
                int y = rect.y + 33;
                int width = Math.max(24, rect.width - 6);
                int visible = this.inspectorVisibleRows();
                this.inspectorScroll = Mth.clamp(this.inspectorScroll, 0, Math.max(0, definition.parameters.size() - visible));

                for (int index = this.inspectorScroll; index < definition.parameters.size() && index < this.inspectorScroll + visible; index++) {
                    UniversalLawEditorScreen.ParameterSpec spec = definition.parameters.get(index);
                    if (spec.kind == UniversalLawEditorScreen.ParameterKind.MATCHER) {
                        this.addMatcherParameterWidgets(rect, parameters, spec, y, width);
                    } else if (spec.kind != UniversalLawEditorScreen.ParameterKind.BOOLEAN && spec.kind != UniversalLawEditorScreen.ParameterKind.CHOICE) {
                        this.inspectorLabels.add(new UniversalLawEditorScreen.LabelDraw(spec.label, rect.x + 3, y));
                        EditBox field = new EditBox(this.font, rect.x + 6, y + 10, Math.max(20, width - 6), 13, Component.literal(spec.label));
                        field.setBordered(false);
                        field.setMaxLength(spec.kind == UniversalLawEditorScreen.ParameterKind.TEXT ? (int)spec.maximum : 24);
                        field.setValue(parameterText(parameters, spec));
                        field.setResponder(value -> this.updateParameter(parameters, spec, value));
                        field.setTooltip(Tooltip.create(Component.literal(spec.help)));
                        this.addRenderableWidget(field);
                    } else {
                        String value = parameterText(parameters, spec);
                        this.addRenderableWidget(
                            Button.builder(Component.literal(spec.label + ": " + displayValue(value)), button -> this.cycleParameter(parameters, spec))
                                .bounds(rect.x + 3, y + 7, width, 16)
                                .tooltip(Tooltip.create(Component.literal(spec.help)))
                                .build()
                        );
                    }

                    y += 28;
                }
            }
        }
    }

    private void addMatcherParameterWidgets(
        UniversalLawEditorScreen.PaneRect rect, CompoundTag parameters, UniversalLawEditorScreen.ParameterSpec spec, int y, int width
    ) {
        boolean optional = spec.defaultValue.isBlank();
        if (!parameters.contains(spec.key, 10)) {
            this.addRenderableWidget(Button.builder(Component.literal(spec.label + ": all entities (+ filter)"), button -> {
                this.pushUndo();
                CompoundTag matcherx = new CompoundTag();
                matcherx.putUUID("MatcherId", UUID.randomUUID());
                matcherx.putString("Type", "entity_type");
                matcherx.putString("Value", "minecraft:pig");
                parameters.put(spec.key, matcherx);
                this.markChanged(spec.label + " filter added.");
            }).bounds(rect.x + 3, y + 7, width, 16).tooltip(Tooltip.create(Component.literal(spec.help))).build());
        } else {
            CompoundTag matcher = matcherParameter(parameters, spec.key);
            int typeWidth = Math.min(78, Math.max(52, width / 2));
            this.addRenderableWidget(
                Button.builder(Component.literal(shortMatcherType(matcher.getString("Type"))), button -> this.cycleMatcherType(matcher))
                    .bounds(rect.x + 3, y + 7, typeWidth, 16)
                    .tooltip(Tooltip.create(Component.literal(spec.help)))
                    .build()
            );
            int removeWidth = optional ? 16 : 0;
            EditBox value = new EditBox(
                this.font, rect.x + typeWidth + 7, y + 9, Math.max(20, width - typeWidth - 7 - removeWidth), 13, Component.literal(spec.label)
            );
            value.setBordered(false);
            value.setMaxLength(256);
            value.setValue(matcher.getString("Value"));
            value.setHint(Component.literal(matcher.getString("Type").equals("owner") ? "-" : "value"));
            value.setResponder(text -> this.updateMatcherValue(matcher, text));
            this.addRenderableWidget(value);
            if (optional) {
                this.addRenderableWidget(Button.builder(Component.literal("X"), button -> {
                    this.pushUndo();
                    parameters.remove(spec.key);
                    this.markChanged(spec.label + " filter removed; the rule now applies to all entities.");
                }).bounds(rect.right() - 16, y + 7, 13, 16).tooltip(Tooltip.create(Component.literal("Remove this optional matcher."))).build());
            }
        }
    }

    private void addExceptionWidgets(UniversalLawEditorScreen.PaneRect rect, CompoundTag policy) {
        ListTag matchers = nodeList(policy, "ExactMatchers");
        int total = matchers.size() + 3;
        int visible = this.inspectorVisibleRows();
        this.inspectorScroll = Mth.clamp(this.inspectorScroll, 0, Math.max(0, total - visible));
        int y = rect.y + 33;
        int width = Math.max(24, rect.width - 6);

        for (int row = this.inspectorScroll; row < total && row < this.inspectorScroll + visible; row++) {
            if (row == 0) {
                String mode = policy.getString("OwnerMode");
                this.addRenderableWidget(
                    Button.builder(Component.literal("Owner: " + displayValue(mode)), button -> this.cycleOwnerExceptionMode(policy))
                        .bounds(rect.x + 3, y + 7, width, 16)
                        .tooltip(
                            Tooltip.create(
                                Component.literal(
                                    "Never exempt the owner, exempt while holding the full gauntlet, or exempt while carrying it anywhere in inventory."
                                )
                            )
                        )
                        .build()
                );
            } else if (row == 1) {
                boolean all = policy.getBoolean("ExcludeAllFullGauntletHolders");
                this.addRenderableWidget(
                    Button.builder(Component.literal("All full gauntlets: " + (all ? "exempt" : "targetable")), button -> {
                            this.pushUndo();
                            policy.putBoolean("ExcludeAllFullGauntletHolders", !all);
                            this.markChanged("Full-gauntlet holder exception updated.");
                        })
                        .bounds(rect.x + 3, y + 7, width, 16)
                        .tooltip(Tooltip.create(Component.literal("When enabled, every player carrying a full-stone Infinity Gauntlet is globally excluded.")))
                        .build()
                );
            } else if (row == 2) {
                this.addRenderableWidget(
                    Button.builder(Component.literal("+ Exact exception"), button -> this.addExactMatcher(policy))
                        .bounds(rect.x + 3, y + 7, width, 16)
                        .tooltip(Tooltip.create(Component.literal("Add a stable player/entity UUID, name, type, tag, team, custom name, or owner matcher.")))
                        .build()
                );
            } else {
                CompoundTag matcher = matchers.getCompound(row - 3);
                ensureMatcherShape(matcher);
                int typeWidth = Math.min(78, Math.max(52, width / 2));
                this.addRenderableWidget(
                    Button.builder(Component.literal(shortMatcherType(matcher.getString("Type"))), button -> this.cycleMatcherType(matcher))
                        .bounds(rect.x + 3, y + 7, typeWidth, 16)
                        .tooltip(
                            Tooltip.create(
                                Component.literal("Cycle PLAYER_UUID, PLAYER_NAME, ENTITY_UUID, ENTITY_TYPE, ENTITY_TAG, CUSTOM_NAME, TEAM, or OWNER.")
                            )
                        )
                        .build()
                );
                EditBox value = new EditBox(
                    this.font, rect.x + typeWidth + 7, y + 9, Math.max(20, width - typeWidth - 23), 13, Component.literal("Matcher value")
                );
                value.setBordered(false);
                value.setMaxLength(256);
                value.setValue(matcher.getString("Value"));
                value.setHint(Component.literal(matcher.getString("Type").equals("owner") ? "-" : "value"));
                value.setResponder(text -> this.updateMatcherValue(matcher, text));
                this.addRenderableWidget(value);
                this.addRenderableWidget(
                    Button.builder(Component.literal("X"), button -> this.removeExactMatcher(policy, matcher.getUUID("MatcherId")))
                        .bounds(rect.right() - 16, y + 7, 13, 16)
                        .tooltip(Tooltip.create(Component.literal("Remove this global exception.")))
                        .build()
                );
            }

            y += 28;
        }
    }

    @Override
    public void tick() {
        if (!GauntletAccess.isHoldingGauntlet(this.minecraft.player) && !GauntletAccess.isHoldingLawTestItem(this.minecraft.player)) {
            this.onClose();
        } else if (this.discardTicks > 0 && --this.discardTicks == 0) {
            this.discardArmed = false;
            this.resultMessage = "Discard confirmation expired.";
            this.resultColor = -8550504;
            this.rebuildEditor();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GauntletGuiRenderer.renderUnblurredBackground(graphics);
        GauntletGuiRenderer.renderPanel(
            graphics,
            this.panelLeft,
            this.panelTop,
            this.panelWidth,
            this.panelHeight,
            StoneTheme.INFINITY,
            Component.literal("Universal Law Editor  •  Slot " + this.authoritativeSlot)
        );
        int left = this.panelLeft + 6;
        int inner = this.panelWidth - 12;
        int firstRowY = this.panelTop + (this.compactHeight ? 14 : 18);
        int scopeWidth = Math.min(68, Math.max(42, inner / 5));
        int stateWidth = Math.min(54, Math.max(38, inner / 6));
        int nameWidth = Math.max(36, inner - scopeWidth - stateWidth - 8);
        GauntletGuiRenderer.drawInput(graphics, left, firstRowY, nameWidth, 16, StoneTheme.INFINITY);
        if (this.wide || this.activePane == UniversalLawEditorScreen.Pane.PALETTE) {
            this.drawPane(graphics, this.paletteRect, "Palette", this.filteredPalette().size(), this.paletteScroll, this.paletteVisibleRows());
        }

        if (this.wide) {
            this.drawCanvasPane(graphics, mouseX, mouseY);
        } else if (this.activePane == UniversalLawEditorScreen.Pane.PROCEDURE) {
            this.drawPane(graphics, this.procedureRect, "Procedure outline", this.flattenNodes().size(), this.procedureScroll, this.procedureVisibleRows());
        }

        if (this.wide || this.activePane == UniversalLawEditorScreen.Pane.INSPECTOR) {
            this.drawInspector(graphics);
        }

        String preview = this.preview();
        if (!this.compactHeight) {
            graphics.drawString(
                this.font, this.font.plainSubstrByWidth(preview, Math.max(20, inner - 4)), left, this.panelTop + this.panelHeight - 27, -5590336, false
            );
        }

        String complexity = this.bodyNodeCount() + "/128 blocks  •  " + this.bodyActionCount() + "/64 actions";
        int complexityWidth = this.font.width(complexity);
        int statusWidth = this.compactHeight ? inner : Math.max(20, inner - complexityWidth - 8);
        graphics.drawString(
            this.font,
            this.font.plainSubstrByWidth(this.resultMessage, statusWidth),
            left,
            this.panelTop + this.panelHeight - (this.compactHeight ? 10 : 16),
            this.resultColor,
            false
        );
        if (!this.compactHeight) {
            graphics.drawString(
                this.font,
                complexity,
                left + inner - complexityWidth,
                this.panelTop + this.panelHeight - 16,
                this.bodyNodeCount() >= 128 ? -40592 : -5662465,
                false
            );
        }

        GauntletGuiRenderer.renderWidgets(this, graphics, mouseX, mouseY, partialTick);
        this.drawNodeContextMenu(graphics, mouseX, mouseY);
    }

    private void drawNodeContextMenu(GuiGraphics graphics, int mouseX, int mouseY) {
        UniversalLawEditorScreen.NodeContextMenu menu = this.nodeContextMenu;
        if (menu != null) {
            GauntletGuiRenderer.drawWell(graphics, menu.bounds.x, menu.bounds.y, menu.bounds.right(), menu.bounds.bottom(), StoneTheme.REALITY);
            this.drawContextAction(graphics, menu.removeOnly, mouseX, mouseY, menu.elseIf ? "Remove gate only" : "Remove node only", -14230);
            this.drawContextAction(
                graphics, menu.removeSubtree, mouseX, mouseY, menu.elseIf ? "Remove branch + descendants" : "Remove node + descendants", -38537
            );
        }
    }

    private void drawContextAction(GuiGraphics graphics, UniversalLawEditorScreen.PaneRect rect, int mouseX, int mouseY, String label, int color) {
        boolean hovered = rect.contains(mouseX, mouseY);
        graphics.fill(rect.x, rect.y, rect.right(), rect.bottom(), hovered ? -13425869 : -182839264);
        graphics.fill(rect.x, rect.y, rect.x + 2, rect.bottom(), color);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(label, rect.width - 9), rect.x + 6, rect.y + 5, hovered ? -1 : -1775634, false);
    }

    private void drawCanvasPane(GuiGraphics graphics, int mouseX, int mouseY) {
        UniversalLawEditorScreen.PaneRect rect = this.procedureRect;
        GauntletGuiRenderer.drawWell(graphics, rect.x, rect.y, rect.right(), rect.bottom(), StoneTheme.INFINITY);
        graphics.drawString(this.font, "Procedure canvas", rect.x + 4, rect.y + 4, -1578255, false);
        String zoom = Math.round(this.canvasZoom * 100.0) + "%";
        graphics.drawString(this.font, zoom, rect.right() - this.font.width(zoom) - 4, rect.y + 4, -9274227, false);
        if (this.canvasRect.width > 0 && this.canvasRect.height > 0) {
            graphics.enableScissor(this.canvasRect.x, this.canvasRect.y, this.canvasRect.right(), this.canvasRect.bottom());
            graphics.pose().pushPose();
            graphics.pose().translate((float)(this.canvasRect.x + this.canvasPanX), (float)(this.canvasRect.y + this.canvasPanY), 0.0F);
            graphics.pose().scale((float)this.canvasZoom, (float)this.canvasZoom, 1.0F);
            this.drawCanvasGrid(graphics);

            for (UniversalLawEditorScreen.CanvasLink link : this.canvasLinks) {
                GauntletGuiRenderer.drawOrthogonalConnector(graphics, link.fromX, link.fromY, link.toX, link.toY, link.color);
            }

            for (UniversalLawEditorScreen.CanvasEntry entry : this.canvasEntries) {
                this.drawCanvasEntry(graphics, entry);
            }

            if (this.currentDropTarget != null) {
                GauntletGuiRenderer.drawDropIndicator(
                    graphics,
                    this.currentDropTarget.x,
                    this.currentDropTarget.y,
                    this.currentDropTarget.width,
                    this.currentDropTarget.valid ? -8854112 : -38537
                );
            }

            if (this.dragState != null && this.dragState.active) {
                double localX = this.screenToCanvasX(this.dragState.mouseX);
                double localY = this.screenToCanvasY(this.dragState.mouseY);
                UniversalLawEditorScreen.NodeDefinition definition = this.dragState.definition();
                GauntletGuiRenderer.drawNodeCard(graphics, (int)localX - 86, (int)localY - 15, 172, 30, definition.theme, false, true);
                graphics.drawString(this.font, this.font.plainSubstrByWidth(definition.label, 160), (int)localX - 86 + 7, (int)localY - 4, -536870913, false);
            }

            graphics.pose().popPose();
            graphics.disableScissor();
            this.drawCanvasScrollBars(graphics);
        }
    }

    private UniversalLawEditorScreen.DropTarget findDropTarget(double mouseX, double mouseY, UniversalLawEditorScreen.DragState drag) {
        UniversalLawEditorScreen.CanvasEntry hovered = this.canvasEntryAt(mouseX, mouseY);
        if (hovered == null) {
            int y = this.canvasBounds.bottom - 8;
            UniversalLawEditorScreen.DropTarget target = new UniversalLawEditorScreen.DropTarget(
                UniversalLawEditorScreen.DropKind.ROOT_END, null, 24, y, 172, true
            );
            return target.withValid(this.canDrop(drag, target));
        }

        UniversalLawEditorScreen.FlatNode flat = hovered.node;
        double localX = this.screenToCanvasX(mouseX);
        double localY = this.screenToCanvasY(mouseY);
        UniversalLawEditorScreen.NodeDefinition hoveredDefinition = hovered.definition;
        if ((flat.kind == UniversalLawEditorScreen.FlatKind.NODE || flat.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF)
            && supportsThen(hoveredDefinition)
            && localX >= hovered.x + hovered.width * 0.62) {
            double fraction = (localY - hovered.y) / Math.max(1.0, hovered.height);
            UniversalLawEditorScreen.DropKind kind;
            if (supportsElse(hoveredDefinition) && fraction >= 0.66) {
                kind = UniversalLawEditorScreen.DropKind.ELSE;
            } else if (supportsElse(hoveredDefinition) && fraction >= 0.33 && drag.definition().category == UniversalLawEditorScreen.Category.CONDITIONS) {
                kind = UniversalLawEditorScreen.DropKind.ELSE_IF;
            } else {
                kind = UniversalLawEditorScreen.DropKind.THEN;
            }

            UniversalLawEditorScreen.DropTarget target = new UniversalLawEditorScreen.DropTarget(
                kind, flat, hovered.x + hovered.width + 7, hovered.y + (int)(fraction * hovered.height), 54, true
            );
            return target.withValid(this.canDrop(drag, target));
        } else {
            UniversalLawEditorScreen.DropKind kind = localY < hovered.y + hovered.height / 2.0
                ? UniversalLawEditorScreen.DropKind.BEFORE
                : UniversalLawEditorScreen.DropKind.AFTER;
            UniversalLawEditorScreen.DropTarget target = new UniversalLawEditorScreen.DropTarget(
                kind, flat, hovered.x, kind == UniversalLawEditorScreen.DropKind.BEFORE ? hovered.y : hovered.y + hovered.height, hovered.width, true
            );
            return target.withValid(this.canDrop(drag, target));
        }
    }

    private boolean canDrop(UniversalLawEditorScreen.DragState drag, UniversalLawEditorScreen.DropTarget target) {
        if (drag != null && target != null) {
            if (drag.sourceNode == null) {
                if (this.bodyNodeCount() >= 128) {
                    return false;
                }

                if (isAction(drag.paletteDefinition) && this.bodyActionCount() >= 64) {
                    return false;
                }
            } else {
                if (drag.sourceNode.kind == UniversalLawEditorScreen.FlatKind.TRIGGER || drag.sourceNode.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
                    return false;
                }

                if (target.target != null && (target.target.nodeId.equals(drag.sourceNode.nodeId) || target.target.path.startsWith(drag.sourceNode.path + "/"))
                    )
                 {
                    return false;
                }

                if (drag.sourceNode.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
                    && (
                        target.kind != UniversalLawEditorScreen.DropKind.BEFORE && target.kind != UniversalLawEditorScreen.DropKind.AFTER
                            || target.target == null
                            || target.target.kind != UniversalLawEditorScreen.FlatKind.ELSE_IF
                            || target.target.parent != drag.sourceNode.parent
                    )) {
                    return false;
                }
            }

            if (target.kind == UniversalLawEditorScreen.DropKind.ELSE_IF) {
                UniversalLawEditorScreen.FlatNode owner = this.selectedConditionOwner(target.target);
                return drag.sourceNode == null
                    && drag.definition().category == UniversalLawEditorScreen.Category.CONDITIONS
                    && owner != null
                    && nodeList(owner.tag, "ElseIfBranches").size() < 16;
            }

            if (target.kind == UniversalLawEditorScreen.DropKind.THEN || target.kind == UniversalLawEditorScreen.DropKind.ELSE) {
                if (target.target == null || target.target.depth + 1 >= 12) {
                    return false;
                }

                if (target.kind == UniversalLawEditorScreen.DropKind.ELSE && this.selectedConditionOwner(target.target) == null) {
                    return false;
                }
            }

            return (target.kind == UniversalLawEditorScreen.DropKind.BEFORE || target.kind == UniversalLawEditorScreen.DropKind.AFTER)
                    && (target.target == null || target.target.kind != UniversalLawEditorScreen.FlatKind.NODE)
                ? target.target != null
                    && target.target.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
                    && drag.sourceNode != null
                    && drag.sourceNode.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
                : true;
        } else {
            return false;
        }
    }

    private UniversalLawEditorScreen.FlatNode selectedConditionOwner(UniversalLawEditorScreen.FlatNode selected) {
        if (selected == null || selected.trigger || selected.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            return null;
        }

        if (selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF) {
            return this.findNode(selected.ownerNodeId);
        }

        if (supportsElse(definition(selected.type()))) {
            return selected;
        }

        UniversalLawEditorScreen.FlatNode owner = this.findNode(selected.ownerNodeId);
        return owner != null && supportsElse(definition(owner.type())) ? owner : null;
    }

    private void applyDrop(UniversalLawEditorScreen.DragState drag, UniversalLawEditorScreen.DropTarget target) {
        if (this.canDrop(drag, target)) {
            if (drag.sourceNode == null) {
                this.insertPaletteDrop(drag.paletteDefinition, target);
            } else {
                UniversalLawEditorScreen.FlatNode source = this.findNode(drag.sourceNode.nodeId);
                if (source != null && source.parent != null) {
                    if (source.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF) {
                        int destination = target.target.index + (target.kind == UniversalLawEditorScreen.DropKind.AFTER ? 1 : 0);
                        if (source.index < destination) {
                            destination--;
                        }

                        if (destination != source.index) {
                            this.pushUndo();
                            Tag moved = source.parent.remove(source.index);
                            source.parent.add(Mth.clamp(destination, 0, source.parent.size()), moved);
                            this.markChanged("Else If branch reordered.");
                        }
                    } else {
                        ListTag destination = this.destinationList(target);
                        if (destination != null) {
                            int destinationIndex = this.destinationIndex(target, destination);
                            if (source.parent == destination && source.index < destinationIndex) {
                                destinationIndex--;
                            }

                            if (source.parent != destination || source.index != destinationIndex) {
                                this.pushUndo();
                                Tag moved = source.parent.remove(source.index);
                                destination.add(Mth.clamp(destinationIndex, 0, destination.size()), moved);
                                this.selectedNodeId = source.nodeId;
                                this.markChanged("Block moved to " + target.kind.label + ".");
                            }
                        }
                    }
                }
            }
        }
    }

    private void insertPaletteDrop(UniversalLawEditorScreen.NodeDefinition definition, UniversalLawEditorScreen.DropTarget target) {
        if (target.kind == UniversalLawEditorScreen.DropKind.ELSE_IF) {
            UniversalLawEditorScreen.FlatNode owner = this.selectedConditionOwner(target.target);
            if (owner != null) {
                if (nodeList(owner.tag, "ElseIfBranches").size() >= 16) {
                    this.setLocalError("An If gate may contain at most 16 Else If branches.");
                } else {
                    this.pushUndo();
                    CompoundTag branch = new CompoundTag();
                    branch.putUUID("BranchId", UUID.randomUUID());
                    CompoundTag condition = newNode(definition);
                    branch.put("Condition", condition);
                    branch.put("Body", new ListTag());
                    nodeList(owner.tag, "ElseIfBranches").add(branch);
                    this.selectedNodeId = nodeId(condition);
                    this.markChanged("Else If " + definition.label + " added.");
                }
            }
        } else {
            ListTag destination = this.destinationList(target);
            if (destination != null) {
                this.pushUndo();
                CompoundTag node = newNode(definition);
                destination.add(Mth.clamp(this.destinationIndex(target, destination), 0, destination.size()), node);
                this.selectedNodeId = nodeId(node);
                this.markChanged(definition.label + " dropped into " + target.kind.label + ".");
            }
        }
    }

    private ListTag destinationList(UniversalLawEditorScreen.DropTarget target) {
        if (target.kind == UniversalLawEditorScreen.DropKind.ROOT_END) {
            return nodeList(this.draft, "Body");
        } else if (target.target == null) {
            return null;
        } else if (target.kind == UniversalLawEditorScreen.DropKind.BEFORE || target.kind == UniversalLawEditorScreen.DropKind.AFTER) {
            return target.target.parent;
        } else if (target.kind == UniversalLawEditorScreen.DropKind.THEN) {
            return target.target.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
                ? nodeList(target.target.branchTag, "Body")
                : nodeList(target.target.tag, "Children");
        } else if (target.kind == UniversalLawEditorScreen.DropKind.ELSE) {
            UniversalLawEditorScreen.FlatNode owner = this.selectedConditionOwner(target.target);
            return owner == null ? null : nodeList(owner.tag, "Otherwise");
        } else {
            return null;
        }
    }

    private int destinationIndex(UniversalLawEditorScreen.DropTarget target, ListTag destination) {
        if (target.kind == UniversalLawEditorScreen.DropKind.BEFORE) {
            return target.target.index;
        } else {
            return target.kind == UniversalLawEditorScreen.DropKind.AFTER ? target.target.index + 1 : destination.size();
        }
    }

    private void drawPane(GuiGraphics graphics, UniversalLawEditorScreen.PaneRect rect, String title, int total, int offset, int visible) {
        GauntletGuiRenderer.drawWell(graphics, rect.x, rect.y, rect.right(), rect.bottom(), StoneTheme.INFINITY);
        graphics.drawString(this.font, title, rect.x + 4, rect.y + 4, -1578255, false);
        GauntletGuiRenderer.drawScrollBar(graphics, rect.right() - 3, rect.y + 33, rect.bottom() - 2, StoneTheme.INFINITY, total, Math.max(1, visible), offset);
    }

    private void rebuildCanvasLayout() {
        List<UniversalLawEditorScreen.FlatNode> flattened = this.flattenNodes();
        ArrayList<UniversalLawEditorScreen.CanvasEntry> entries = new ArrayList<>();
        ArrayList<UniversalLawEditorScreen.CanvasLink> links = new ArrayList<>();
        int y = 22;

        for (UniversalLawEditorScreen.FlatNode flat : flattened) {
            int branchOffset = flat.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF ? 24 : 0;
            int x = 24 + flat.depth * 58 + branchOffset;
            UniversalLawEditorScreen.NodeDefinition definition = definition(flat.type());
            entries.add(new UniversalLawEditorScreen.CanvasEntry(flat, definition, x, y, 172, 30));
            y += 42;
        }

        for (int index = 1; index < entries.size(); index++) {
            UniversalLawEditorScreen.CanvasEntry entry = entries.get(index);
            UniversalLawEditorScreen.CanvasEntry source = null;
            String parent = parentPath(entry.node.path);
            if (entry.node.index == 0 && parent.endsWith("/Body") && parent.contains("/ElseIfBranches/")) {
                String conditionPath = parent.substring(0, parent.length() - "/Body".length()) + "/Condition";
                source = canvasEntry(entries, conditionPath);
            }

            if (!entry.node.ownerNodeId.equals(UniversalLaw.NIL_UUID)) {
                source = source == null ? canvasEntry(entries, entry.node.ownerNodeId) : source;
            }

            if (entry.node.parent != null && entry.node.index > 0) {
                UniversalLawEditorScreen.FlatNode previous = flattened.stream()
                    .filter(candidate -> candidate.parent == entry.node.parent && candidate.index == entry.node.index - 1 && candidate.kind == entry.node.kind)
                    .findFirst()
                    .orElse(null);
                if (previous != null) {
                    source = canvasEntry(entries, previous.nodeId);
                }
            }

            if (source == null) {
                source = entries.get(index - 1);
            }

            int color = GauntletGuiRenderer.withAlpha(
                entry.definition.theme.primary(), !entry.node.otherwiseBranch && entry.node.kind != UniversalLawEditorScreen.FlatKind.ELSE_IF ? 150 : 205
            );
            links.add(new UniversalLawEditorScreen.CanvasLink(source.x + source.width / 2, source.y + source.height, entry.x + entry.width / 2, entry.y, color));
        }

        this.canvasEntries = List.copyOf(entries);
        this.canvasLinks = List.copyOf(links);
        if (entries.isEmpty()) {
            this.canvasBounds = UniversalLawEditorScreen.CanvasBounds.EMPTY;
        } else {
            int minX = entries.stream().mapToInt(UniversalLawEditorScreen.CanvasEntry::x).min().orElse(0) - 20;
            int minY = entries.stream().mapToInt(UniversalLawEditorScreen.CanvasEntry::y).min().orElse(0) - 20;
            int maxX = entries.stream().mapToInt(entry -> entry.x + entry.width).max().orElse(1) + 20;
            int maxY = entries.stream().mapToInt(entry -> entry.y + entry.height).max().orElse(1) + 20;
            this.canvasBounds = new UniversalLawEditorScreen.CanvasBounds(minX, minY, maxX, maxY);
        }

        this.clampCanvasPan();
    }

    private static UniversalLawEditorScreen.CanvasEntry canvasEntry(List<UniversalLawEditorScreen.CanvasEntry> entries, UUID nodeId) {
        return entries.stream().filter(entry -> entry.node.nodeId.equals(nodeId)).findFirst().orElse(null);
    }

    private static UniversalLawEditorScreen.CanvasEntry canvasEntry(List<UniversalLawEditorScreen.CanvasEntry> entries, String path) {
        return entries.stream().filter(entry -> entry.node.path.equals(path)).findFirst().orElse(null);
    }

    private void drawCanvasGrid(GuiGraphics graphics) {
        int left = (int)Math.floor(this.screenToCanvasX(this.canvasRect.x));
        int top = (int)Math.floor(this.screenToCanvasY(this.canvasRect.y));
        int right = (int)Math.ceil(this.screenToCanvasX(this.canvasRect.right()));
        int bottom = (int)Math.ceil(this.screenToCanvasY(this.canvasRect.bottom()));
        GauntletGuiRenderer.drawCanvasGrid(graphics, left, top, right, bottom, 24, 405681220);
    }

    private void drawCanvasEntry(GuiGraphics graphics, UniversalLawEditorScreen.CanvasEntry entry) {
        boolean selected = entry.node.nodeId.equals(this.selectedNodeId);
        GauntletGuiRenderer.drawNodeCard(graphics, entry.x, entry.y, entry.width, entry.height, entry.definition.theme, selected, false);
        GauntletGuiRenderer.drawPort(graphics, entry.x + entry.width / 2, entry.y, entry.definition.theme, selected);
        GauntletGuiRenderer.drawPort(graphics, entry.x + entry.width / 2, entry.y + entry.height, entry.definition.theme, selected);

        String prefix = switch (entry.node.kind) {
            case TRIGGER -> "WHEN";
            case EXCEPTIONS -> "EXCEPT";
            case NODE -> entry.node.branchLabel;
            case ELSE_IF -> "ELSE IF";
        };
        if (!prefix.isBlank()) {
            graphics.drawString(this.font, prefix, entry.x + 6, entry.y + 5, GauntletGuiRenderer.withAlpha(entry.definition.theme.primary(), 255), false);
        }

        int titleX = entry.x + 6 + (prefix.isBlank() ? 0 : this.font.width(prefix) + 6);
        int badgeWidth = entry.definition.category == UniversalLawEditorScreen.Category.RULES ? this.font.width("WORLD") + 7 : 0;
        graphics.drawString(
            this.font,
            this.font.plainSubstrByWidth(entry.definition.label, Math.max(12, entry.width - (titleX - entry.x) - badgeWidth - 7)),
            titleX,
            entry.y + 5,
            -986118,
            false
        );
        if (entry.definition.category == UniversalLawEditorScreen.Category.RULES) {
            graphics.drawString(this.font, "WORLD", entry.x + entry.width - badgeWidth, entry.y + 5, -38537, false);
        }

        String detail = this.canvasDetail(entry.node, entry.definition);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(detail, entry.width - 12), entry.x + 6, entry.y + 17, -8945258, false);
    }

    private String canvasDetail(UniversalLawEditorScreen.FlatNode node, UniversalLawEditorScreen.NodeDefinition definition) {
        if (node.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            CompoundTag policy = node.tag;
            return displayValue(policy.getString("OwnerMode")) + " • " + nodeList(policy, "ExactMatchers").size() + " exact";
        } else if (supportsElse(definition) && node.kind == UniversalLawEditorScreen.FlatKind.NODE) {
            return "THEN • " + nodeList(node.tag, "ElseIfBranches").size() + " ELSE IF • ELSE";
        } else if (!definition.parameters.isEmpty()) {
            UniversalLawEditorScreen.ParameterSpec first = definition.parameters.get(0);
            return first.label + ": " + displayValue(parameterText(parameters(node.tag), first));
        } else {
            return definition.category.label;
        }
    }

    private void drawCanvasScrollBars(GuiGraphics graphics) {
        UniversalLawEditorScreen.PanRange horizontal = this.horizontalPanRange();
        UniversalLawEditorScreen.PanRange vertical = this.verticalPanRange();
        double horizontalPosition = horizontal.span() <= 0.0 ? 0.0 : (horizontal.maximum - this.canvasPanX) / horizontal.span();
        double verticalPosition = vertical.span() <= 0.0 ? 0.0 : (vertical.maximum - this.canvasPanY) / vertical.span();
        double visibleX = Math.min(1.0, this.canvasRect.width / Math.max(1.0, this.canvasBounds.width() * this.canvasZoom));
        double visibleY = Math.min(1.0, this.canvasRect.height / Math.max(1.0, this.canvasBounds.height() * this.canvasZoom));
        GauntletGuiRenderer.drawHorizontalScrollBar(
            graphics, this.canvasRect.x + 2, this.canvasRect.right() - 5, this.canvasRect.bottom() - 3, StoneTheme.INFINITY, visibleX, horizontalPosition
        );
        int trackTop = this.canvasRect.y + 2;
        int trackBottom = this.canvasRect.bottom() - 5;
        graphics.fill(this.canvasRect.right() - 3, trackTop, this.canvasRect.right() - 1, trackBottom, 1428959812);
        int track = Math.max(1, trackBottom - trackTop);
        int thumb = Mth.clamp((int)Math.round(track * visibleY), 8, track);
        int thumbTop = trackTop + (int)Math.round((track - thumb) * Mth.clamp(verticalPosition, 0.0, 1.0));
        graphics.fill(
            this.canvasRect.right() - 3,
            thumbTop,
            this.canvasRect.right() - 1,
            thumbTop + thumb,
            GauntletGuiRenderer.withAlpha(StoneTheme.INFINITY.primary(), 220)
        );
    }

    private void fitCanvas() {
        if (this.canvasRect.width > 0 && this.canvasRect.height > 0) {
            this.rebuildCanvasLayout();
            double widthScale = (this.canvasRect.width - 28.0) / Math.max(1.0, this.canvasBounds.width());
            double heightScale = (this.canvasRect.height - 28.0) / Math.max(1.0, this.canvasBounds.height());
            this.canvasZoom = Mth.clamp(Math.min(1.0, Math.min(widthScale, heightScale)), 0.65, 1.6);
            this.fitCanvasCenterOnly();
        }
    }

    private void fitCanvasCenterOnly() {
        this.canvasPanX = (this.canvasRect.width - this.canvasBounds.width() * this.canvasZoom) / 2.0 - this.canvasBounds.left * this.canvasZoom;
        this.canvasPanY = (this.canvasRect.height - this.canvasBounds.height() * this.canvasZoom) / 2.0 - this.canvasBounds.top * this.canvasZoom;
        this.clampCanvasPan();
    }

    private void zoomCanvasAt(double screenX, double screenY, double delta) {
        if (this.canvasRect.width > 0 && this.canvasRect.height > 0) {
            double contentX = this.screenToCanvasX(screenX);
            double contentY = this.screenToCanvasY(screenY);
            double next = Mth.clamp(this.canvasZoom + delta, 0.65, 1.6);
            this.canvasZoom = next;
            this.canvasPanX = screenX - this.canvasRect.x - contentX * next;
            this.canvasPanY = screenY - this.canvasRect.y - contentY * next;
            this.clampCanvasPan();
        }
    }

    private double screenToCanvasX(double screenX) {
        return (screenX - this.canvasRect.x - this.canvasPanX) / this.canvasZoom;
    }

    private double screenToCanvasY(double screenY) {
        return (screenY - this.canvasRect.y - this.canvasPanY) / this.canvasZoom;
    }

    private UniversalLawEditorScreen.PanRange horizontalPanRange() {
        double maximum = 14.0 - this.canvasBounds.left * this.canvasZoom;
        double minimum = this.canvasRect.width - 14.0 - this.canvasBounds.right * this.canvasZoom;
        if (minimum > maximum) {
            double centered = (minimum + maximum) / 2.0;
            return new UniversalLawEditorScreen.PanRange(centered, centered);
        } else {
            return new UniversalLawEditorScreen.PanRange(minimum, maximum);
        }
    }

    private UniversalLawEditorScreen.PanRange verticalPanRange() {
        double maximum = 14.0 - this.canvasBounds.top * this.canvasZoom;
        double minimum = this.canvasRect.height - 14.0 - this.canvasBounds.bottom * this.canvasZoom;
        if (minimum > maximum) {
            double centered = (minimum + maximum) / 2.0;
            return new UniversalLawEditorScreen.PanRange(centered, centered);
        } else {
            return new UniversalLawEditorScreen.PanRange(minimum, maximum);
        }
    }

    private void clampCanvasPan() {
        if (this.canvasRect.width > 0 && this.canvasBounds != UniversalLawEditorScreen.CanvasBounds.EMPTY) {
            UniversalLawEditorScreen.PanRange horizontal = this.horizontalPanRange();
            UniversalLawEditorScreen.PanRange vertical = this.verticalPanRange();
            this.canvasPanX = Mth.clamp(this.canvasPanX, horizontal.minimum, horizontal.maximum);
            this.canvasPanY = Mth.clamp(this.canvasPanY, vertical.minimum, vertical.maximum);
        }
    }

    private void setHorizontalScrollFromMouse(double mouseX) {
        UniversalLawEditorScreen.PanRange range = this.horizontalPanRange();
        double normalized = Mth.clamp((mouseX - this.canvasRect.x) / Math.max(1.0, this.canvasRect.width), 0.0, 1.0);
        this.canvasPanX = range.maximum - normalized * range.span();
        this.clampCanvasPan();
    }

    private void setVerticalScrollFromMouse(double mouseY) {
        UniversalLawEditorScreen.PanRange range = this.verticalPanRange();
        double normalized = Mth.clamp((mouseY - this.canvasRect.y) / Math.max(1.0, this.canvasRect.height), 0.0, 1.0);
        this.canvasPanY = range.maximum - normalized * range.span();
        this.clampCanvasPan();
    }

    private UniversalLawEditorScreen.CanvasEntry canvasEntryAt(double mouseX, double mouseY) {
        double x = this.screenToCanvasX(mouseX);
        double y = this.screenToCanvasY(mouseY);

        for (int index = this.canvasEntries.size() - 1; index >= 0; index--) {
            UniversalLawEditorScreen.CanvasEntry entry = this.canvasEntries.get(index);
            if (entry.contains(x, y)) {
                return entry;
            }
        }

        return null;
    }

    private void autoPanDuringDrag(double mouseX, double mouseY) {
        int edge = 18;
        if (mouseX < this.canvasRect.x + edge) {
            this.canvasPanX += 7.0;
        } else if (mouseX > this.canvasRect.right() - edge) {
            this.canvasPanX -= 7.0;
        }

        if (mouseY < this.canvasRect.y + edge) {
            this.canvasPanY += 7.0;
        } else if (mouseY > this.canvasRect.bottom() - edge) {
            this.canvasPanY -= 7.0;
        }

        this.clampCanvasPan();
    }

    private void drawInspector(GuiGraphics graphics) {
        UniversalLawEditorScreen.PaneRect rect = this.inspectorRect;
        GauntletGuiRenderer.drawWell(graphics, rect.x, rect.y, rect.right(), rect.bottom(), StoneTheme.INFINITY);
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        if (selected == null) {
            graphics.drawString(this.font, Component.literal("Select a block"), rect.x + 4, rect.y + 4, -9142899, false);
        } else if (selected.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            graphics.drawString(
                this.font, "Global exceptions", rect.x + 4, rect.y + 4, GauntletGuiRenderer.withAlpha(StoneTheme.INFINITY.primary(), 255), false
            );
            graphics.drawString(this.font, "Applied before every action", rect.x + 4, rect.y + 18, -9405813, false);
            int total = nodeList(selected.tag, "ExactMatchers").size() + 3;
            GauntletGuiRenderer.drawScrollBar(
                graphics, rect.right() - 3, rect.y + 33, rect.bottom() - 2, StoneTheme.INFINITY, total, this.inspectorVisibleRows(), this.inspectorScroll
            );
        } else {
            UniversalLawEditorScreen.NodeDefinition definition = definition(selected.type());
            graphics.drawString(
                this.font,
                this.font.plainSubstrByWidth(definition.label, rect.width - 8),
                rect.x + 4,
                rect.y + 4,
                GauntletGuiRenderer.withAlpha(definition.theme.primary(), 255),
                false
            );
            graphics.drawString(
                this.font,
                selected.trigger
                    ? "Trigger"
                    : (selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF ? "Else If predicate" : "Depth " + (selected.depth + 1)),
                rect.x + 4,
                rect.y + 18,
                -9405813,
                false
            );
            GauntletGuiRenderer.drawScrollBar(
                graphics,
                rect.right() - 3,
                rect.y + 33,
                rect.bottom() - 2,
                StoneTheme.INFINITY,
                definition.parameters.size(),
                this.inspectorVisibleRows(),
                this.inspectorScroll
            );

            for (UniversalLawEditorScreen.LabelDraw label : this.inspectorLabels) {
                graphics.drawString(this.font, label.text, label.x, label.y, -7432277, false);
                GauntletGuiRenderer.drawInput(graphics, label.x, label.y + 9, Math.max(20, rect.right() - label.x - 3), 15, definition.theme);
            }

            if (definition.parameters.isEmpty()) {
                graphics.drawWordWrap(this.font, Component.literal("This block has no configurable values."), rect.x + 4, rect.y + 34, rect.width - 8, -9274227);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int direction = -((int)Math.signum(scrollY));
        if (direction == 0) {
            return false;
        }

        if ((this.wide || this.activePane == UniversalLawEditorScreen.Pane.PALETTE) && this.paletteRect.contains(mouseX, mouseY)) {
            this.paletteScroll = Mth.clamp(this.paletteScroll + direction, 0, Math.max(0, this.filteredPalette().size() - this.paletteVisibleRows()));
            this.rebuildEditor();
            return true;
        }

        if (this.wide && this.canvasRect.contains(mouseX, mouseY)) {
            if (Screen.hasControlDown()) {
                this.zoomCanvasAt(mouseX, mouseY, scrollY > 0.0 ? 0.1 : -0.1);
            } else if (Screen.hasShiftDown()) {
                this.canvasPanX += scrollY * 24.0;
            } else {
                this.canvasPanY += scrollY * 24.0;
            }

            this.clampCanvasPan();
            return true;
        } else if (!this.wide && this.activePane == UniversalLawEditorScreen.Pane.PROCEDURE && this.procedureRect.contains(mouseX, mouseY)) {
            this.procedureScroll = Mth.clamp(this.procedureScroll + direction, 0, Math.max(0, this.flattenNodes().size() - this.procedureVisibleRows()));
            this.rebuildEditor();
            return true;
        } else if ((this.wide || this.activePane == UniversalLawEditorScreen.Pane.INSPECTOR) && this.inspectorRect.contains(mouseX, mouseY)) {
            UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
            int total = selected == null
                ? 0
                : (
                    selected.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS
                        ? nodeList(selected.tag, "ExactMatchers").size() + 3
                        : definition(selected.type()).parameters.size()
                );
            this.inspectorScroll = Mth.clamp(this.inspectorScroll + direction, 0, Math.max(0, total - this.inspectorVisibleRows()));
            this.rebuildEditor();
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.handleNodeContextClick(mouseX, mouseY, button)) {
            return true;
        }

        if (this.nodeContextMenu != null) {
            this.nodeContextMenu = null;
        }

        if (button == 1) {
            UniversalLawEditorScreen.FlatNode clicked = null;
            if (this.wide && this.canvasRect.contains(mouseX, mouseY)) {
                UniversalLawEditorScreen.CanvasEntry entry = this.canvasEntryAt(mouseX, mouseY);
                clicked = entry == null ? null : entry.node;
            } else if (!this.wide && this.activePane == UniversalLawEditorScreen.Pane.PROCEDURE) {
                for (UniversalLawEditorScreen.ProcedureHit hit : this.procedureHits) {
                    if (hit.bounds.contains(mouseX, mouseY)) {
                        clicked = this.findNode(hit.nodeId);
                        break;
                    }
                }
            }

            if (clicked != null) {
                this.openNodeContextMenu(clicked, mouseX, mouseY);
                return true;
            }
        }

        if (button == 0 && (this.wide || this.activePane == UniversalLawEditorScreen.Pane.PALETTE)) {
            for (UniversalLawEditorScreen.PaletteHit hit : this.paletteHits) {
                if (hit.bounds.contains(mouseX, mouseY)) {
                    this.dragState = UniversalLawEditorScreen.DragState.palette(hit.definition, mouseX, mouseY);
                    return true;
                }
            }
        }

        if (this.wide && this.canvasRect.contains(mouseX, mouseY)) {
            if (button == 0 && mouseY >= this.canvasRect.bottom() - 5) {
                this.horizontalScrollDragging = true;
                this.setHorizontalScrollFromMouse(mouseX);
                return true;
            }

            if (button == 0 && mouseX >= this.canvasRect.right() - 5) {
                this.verticalScrollDragging = true;
                this.setVerticalScrollFromMouse(mouseY);
                return true;
            }

            UniversalLawEditorScreen.CanvasEntry entry = this.canvasEntryAt(mouseX, mouseY);
            if (button == 0 && entry != null) {
                this.selectNode(entry.node);
                if (entry.node.kind == UniversalLawEditorScreen.FlatKind.NODE) {
                    this.dragState = UniversalLawEditorScreen.DragState.existing(entry.node, entry.definition, mouseX, mouseY);
                }

                return true;
            }

            if (button == 0 || button == 2) {
                this.canvasPanning = true;
                this.gestureLastX = mouseX;
                this.gestureLastY = mouseY;
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleNodeContextClick(double mouseX, double mouseY, int button) {
        UniversalLawEditorScreen.NodeContextMenu menu = this.nodeContextMenu;
        if (menu == null) {
            return false;
        }

        if (button == 0 && menu.removeOnly.contains(mouseX, mouseY)) {
            this.deleteNode(menu.nodeId, false);
            return true;
        }

        if (button == 0 && menu.removeSubtree.contains(mouseX, mouseY)) {
            this.deleteNode(menu.nodeId, true);
            return true;
        }

        if (menu.bounds.contains(mouseX, mouseY)) {
            return true;
        }

        this.nodeContextMenu = null;
        return false;
    }

    private void openNodeContextMenu(UniversalLawEditorScreen.FlatNode clicked, double mouseX, double mouseY) {
        this.selectedPath = clicked.path;
        this.selectedNodeId = clicked.nodeId;
        this.inspectorScroll = 0;
        this.discardArmed = false;
        this.rebuildEditor();
        UniversalLawEditorScreen.FlatNode selected = this.findNode(clicked.nodeId);
        if (selected != null && !selected.trigger && selected.kind != UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            int menuWidth = 170;
            int menuHeight = 42;
            int x = Mth.clamp((int)mouseX, 2, Math.max(2, this.width - menuWidth - 2));
            int y = Mth.clamp((int)mouseY, 2, Math.max(2, this.height - menuHeight - 2));
            UniversalLawEditorScreen.PaneRect bounds = new UniversalLawEditorScreen.PaneRect(x, y, menuWidth, menuHeight);
            this.nodeContextMenu = new UniversalLawEditorScreen.NodeContextMenu(
                selected.nodeId,
                bounds,
                new UniversalLawEditorScreen.PaneRect(x + 2, y + 2, menuWidth - 4, 18),
                new UniversalLawEditorScreen.PaneRect(x + 2, y + 22, menuWidth - 4, 18),
                selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
            );
        } else {
            this.setLocalError("The trigger and global exception policy are fixed root blocks.");
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.horizontalScrollDragging) {
            this.setHorizontalScrollFromMouse(mouseX);
            return true;
        }

        if (this.verticalScrollDragging) {
            this.setVerticalScrollFromMouse(mouseY);
            return true;
        }

        if (this.canvasPanning) {
            this.canvasPanX = this.canvasPanX + (mouseX - this.gestureLastX);
            this.canvasPanY = this.canvasPanY + (mouseY - this.gestureLastY);
            this.gestureLastX = mouseX;
            this.gestureLastY = mouseY;
            this.clampCanvasPan();
            return true;
        }

        if (this.dragState == null) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        this.dragState.update(mouseX, mouseY);
        if (this.dragState.active && this.canvasRect.contains(mouseX, mouseY)) {
            this.autoPanDuringDrag(mouseX, mouseY);
            this.currentDropTarget = this.findDropTarget(mouseX, mouseY, this.dragState);
        } else {
            this.currentDropTarget = null;
        }

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.horizontalScrollDragging || this.verticalScrollDragging) {
            this.horizontalScrollDragging = false;
            this.verticalScrollDragging = false;
            return true;
        }

        if (this.canvasPanning) {
            this.canvasPanning = false;
            return true;
        }

        if (this.dragState == null) {
            return super.mouseReleased(mouseX, mouseY, button);
        }

        UniversalLawEditorScreen.DragState finished = this.dragState;
        this.dragState = null;
        UniversalLawEditorScreen.DropTarget target = this.currentDropTarget;
        this.currentDropTarget = null;
        if (finished.active && target != null && target.valid) {
            this.applyDrop(finished, target);
        } else if (!finished.active && finished.sourceNode == null) {
            this.addDefinition(finished.paletteDefinition);
        }

        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.getFocused() != this.paletteSearchField || keyCode != 257 && keyCode != 335) {
            if (Screen.hasControlDown() && keyCode == 90) {
                this.undo();
                return true;
            }

            if (Screen.hasControlDown() && keyCode == 89) {
                this.redo();
                return true;
            }

            if (keyCode == 256) {
                if (this.nodeContextMenu != null) {
                    this.nodeContextMenu = null;
                    return true;
                } else {
                    this.cancelEditor();
                    return true;
                }
            } else {
                if (!(this.getFocused() instanceof EditBox)) {
                    if (this.wide && keyCode == 70) {
                        this.fitCanvas();
                        return true;
                    }

                    if (this.wide && keyCode == 48) {
                        this.canvasZoom = 1.0;
                        this.fitCanvasCenterOnly();
                        return true;
                    }

                    if (keyCode == 261) {
                        this.deleteSelected(true);
                        return true;
                    }

                    if (keyCode == 265 || keyCode == 264) {
                        int direction = keyCode == 265 ? -1 : 1;
                        if (Screen.hasControlDown()) {
                            this.moveSelected(direction);
                        } else {
                            this.selectRelative(direction);
                        }

                        return true;
                    }
                }

                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        } else {
            this.paletteScroll = 0;
            this.appliedSearch = this.paletteSearch;
            this.rebuildEditor();
            return true;
        }
    }

    @Override
    public void onClose() {
        this.cancelEditor();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void applyValidation(CompoundTag data) {
        if (this.responseMatchesPendingDraft(data)) {
            boolean valid = data.getBoolean("Valid");
            this.resultMessage = resultSummary(data, valid ? "Valid law." : "Validation failed.");
            this.resultColor = valid ? -10295924 : -38537;
        }
    }

    void applyDryRun(CompoundTag data) {
        if (this.responseMatchesPendingDraft(data)) {
            this.resultMessage = resultSummary(data, "Dry run complete.");
            this.resultColor = !data.getBoolean("Valid") && data.contains("Valid") ? -38537 : -9121793;
        }
    }

    void applyError(CompoundTag data) {
        if (this.responseMatchesPendingDraft(data)) {
            this.resultMessage = resultSummary(data, "The server rejected this draft.");
            this.resultColor = -38537;
        }
    }

    private void addDefinition(UniversalLawEditorScreen.NodeDefinition definition) {
        if (definition.category == UniversalLawEditorScreen.Category.EVENTS) {
            this.pushUndo();
            CompoundTag trigger = newNode(definition);
            this.draft.put("Trigger", trigger);
            this.updateDraftCooldownForTrigger(definition.id);
            this.selectedPath = "Trigger";
            this.selectedNodeId = nodeId(trigger);
            this.markChanged("Trigger changed to " + definition.label + ".");
        } else if (this.bodyNodeCount() >= 128) {
            this.setLocalError("This law already has the maximum of 128 blocks.");
        } else if (isAction(definition) && this.bodyActionCount() >= 64) {
            this.setLocalError("This law already has the maximum of 64 stone actions.");
        } else {
            UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
            UniversalLawEditorScreen.FlatNode conditionOwner = this.selectedConditionOwner();
            if (this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE_IF) {
                if (conditionOwner == null) {
                    this.setLocalError("Select an If or Else If gate before adding another Else If.");
                } else if (nodeList(conditionOwner.tag, "ElseIfBranches").size() >= 16) {
                    this.setLocalError("An If gate may contain at most 16 Else If branches.");
                } else if (definition.category != UniversalLawEditorScreen.Category.CONDITIONS) {
                    this.setLocalError("Else If requires a condition block from the Conditions palette.");
                } else if (conditionOwner.depth + 1 >= 12) {
                    this.setLocalError("Branches cannot exceed depth 12.");
                } else {
                    this.pushUndo();
                    CompoundTag branch = new CompoundTag();
                    branch.putUUID("BranchId", UUID.randomUUID());
                    CompoundTag predicate = newNode(definition);
                    branch.put("Condition", predicate);
                    branch.put("Body", new ListTag());
                    nodeList(conditionOwner.tag, "ElseIfBranches").add(branch);
                    this.selectedNodeId = nodeId(predicate);
                    this.selectedPath = conditionOwner.path + "/ElseIfBranches/" + (nodeList(conditionOwner.tag, "ElseIfBranches").size() - 1) + "/Condition";
                    this.insertMode = UniversalLawEditorScreen.InsertMode.AFTER;
                    this.markChanged("Else If " + definition.label + " added.");
                }
            } else if (this.insertMode != UniversalLawEditorScreen.InsertMode.THEN
                || selected != null && !selected.trigger && supportsThen(definition(selected.type()))) {
                if (this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE && conditionOwner == null) {
                    this.setLocalError("Only condition blocks may own an Else branch.");
                } else {
                    UniversalLawEditorScreen.FlatNode branchOwner = this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE ? conditionOwner : selected;
                    if ((this.insertMode == UniversalLawEditorScreen.InsertMode.THEN || this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE)
                        && branchOwner != null
                        && branchOwner.depth + 1 >= 12) {
                        this.setLocalError("Branches cannot exceed depth 12.");
                    } else {
                        this.pushUndo();
                        CompoundTag node = newNode(definition);
                        String newPath;
                        if (this.insertMode == UniversalLawEditorScreen.InsertMode.ROOT || selected == null || selected.trigger) {
                            ListTag body = nodeList(this.draft, "Body");
                            body.add(node);
                            newPath = "Body/" + (body.size() - 1);
                        } else if (this.insertMode == UniversalLawEditorScreen.InsertMode.AFTER && selected.kind == UniversalLawEditorScreen.FlatKind.NODE) {
                            selected.parent.add(selected.index + 1, node);
                            newPath = parentPath(selected.path) + "/" + (selected.index + 1);
                        } else if (this.insertMode == UniversalLawEditorScreen.InsertMode.THEN && selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF) {
                            ListTag children = nodeList(selected.branchTag, "Body");
                            children.add(node);
                            newPath = selected.path + "/Body/" + (children.size() - 1);
                        } else {
                            CompoundTag owner = this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE ? conditionOwner.tag : selected.tag;
                            String branch = this.insertMode == UniversalLawEditorScreen.InsertMode.THEN ? "Children" : "Otherwise";
                            ListTag children = nodeList(owner, branch);
                            children.add(node);
                            newPath = (this.insertMode == UniversalLawEditorScreen.InsertMode.ELSE ? conditionOwner.path : selected.path)
                                + "/"
                                + branch
                                + "/"
                                + (children.size() - 1);
                        }

                        this.selectedPath = newPath;
                        this.selectedNodeId = nodeId(node);
                        this.markChanged(definition.label + " added.");
                    }
                }
            } else {
                this.setLocalError("Select a condition or delay block before adding to Then.");
            }
        }
    }

    private void updateDraftCooldownForTrigger(String triggerId) {
        CompoundTag cooldown = this.draft.contains("Cooldown", 10) ? this.draft.getCompound("Cooldown") : new CompoundTag();
        if (triggerId.endsWith(":manual")) {
            cooldown.putInt("GlobalTicks", 0);
            cooldown.putInt("PerTargetTicks", 0);
        } else {
            cooldown.putInt("GlobalTicks", Math.max(5, cooldown.getInt("GlobalTicks")));
            if (!cooldown.contains("PerTargetTicks", 99)) {
                cooldown.putInt("PerTargetTicks", 0);
            }
        }

        this.draft.put("Cooldown", cooldown);
    }

    private void selectPath(String path) {
        UniversalLawEditorScreen.FlatNode selected = this.findNode(path);
        if (selected != null) {
            this.selectNode(selected);
        }
    }

    private void selectNode(UniversalLawEditorScreen.FlatNode selected) {
        this.selectedPath = selected.path;
        this.selectedNodeId = selected.nodeId;
        this.inspectorScroll = 0;
        this.discardArmed = false;
        this.rebuildEditor();
    }

    private void selectRelative(int direction) {
        List<UniversalLawEditorScreen.FlatNode> nodes = this.flattenNodes();
        int index = 0;

        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).path.equals(this.selectedPath)) {
                index = i;
                break;
            }
        }

        index = Mth.clamp(index + direction, 0, nodes.size() - 1);
        this.selectedPath = nodes.get(index).path;
        this.selectedNodeId = nodes.get(index).nodeId;
        if (index < this.procedureScroll) {
            this.procedureScroll = index;
        } else if (index >= this.procedureScroll + this.procedureVisibleRows()) {
            this.procedureScroll = index - this.procedureVisibleRows() + 1;
        }

        this.rebuildEditor();
    }

    private void moveSelected(int direction) {
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        if (selected != null && !selected.trigger && selected.kind != UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            int next = selected.index + direction;
            if (next >= 0 && next < selected.parent.size()) {
                this.pushUndo();
                Tag moved = selected.parent.remove(selected.index);
                selected.parent.add(next, moved);
                this.selectedPath = selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF
                    ? selected.ownerPath + "/ElseIfBranches/" + next + "/Condition"
                    : parentPath(selected.path) + "/" + next;
                this.markChanged("Block moved " + (direction < 0 ? "up." : "down."));
            }
        }
    }

    private void moveSelectedOut() {
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        if (selected != null && !selected.trigger && selected.kind == UniversalLawEditorScreen.FlatKind.NODE && selected.ownerPath != null) {
            UniversalLawEditorScreen.FlatNode owner = this.findNode(selected.ownerPath);
            if (owner != null && !owner.trigger) {
                this.pushUndo();
                Tag moved = selected.parent.remove(selected.index);
                owner.parent.add(owner.index + 1, moved);
                this.selectedPath = parentPath(owner.path) + "/" + (owner.index + 1);
                this.selectedNodeId = nodeId((CompoundTag)moved);
                this.markChanged("Block moved out one branch.");
            }
        }
    }

    private void deleteSelected(boolean includeDescendants) {
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        this.deleteNode(selected == null ? UniversalLaw.NIL_UUID : selected.nodeId, includeDescendants);
    }

    private void deleteNode(UUID nodeId, boolean includeDescendants) {
        this.nodeContextMenu = null;
        UniversalLawEditorScreen.FlatNode selected = this.findNode(nodeId);
        if (selected != null && !selected.trigger && selected.kind != UniversalLawEditorScreen.FlatKind.EXCEPTIONS) {
            UniversalLawEditorScreen.FlatNode owner = selected.ownerNodeId.equals(UniversalLaw.NIL_UUID) ? null : this.findNode(selected.ownerNodeId);
            this.pushUndo();
            UUID promotedSelection = UniversalLaw.NIL_UUID;
            int promotedCount = 0;
            if (selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF) {
                CompoundTag removedBranch = (CompoundTag)selected.parent.remove(selected.index);
                if (!includeDescendants && owner != null) {
                    ListTag body = nodeList(removedBranch, "Body");
                    ListTag fallback = nodeList(owner.tag, "Otherwise");
                    promotedCount = body.size();
                    if (!body.isEmpty()) {
                        promotedSelection = nodeId(body.getCompound(0));
                    }

                    drainNodes(body, fallback, fallback.size());
                }
            } else {
                CompoundTag removedNode = (CompoundTag)selected.parent.remove(selected.index);
                if (!includeDescendants) {
                    ListTag promoted = takeDescendants(removedNode);
                    promotedCount = promoted.size();
                    if (!promoted.isEmpty()) {
                        promotedSelection = nodeId(promoted.getCompound(0));
                    }

                    drainNodes(promoted, selected.parent, selected.index);
                }
            }

            if (!promotedSelection.equals(UniversalLaw.NIL_UUID)) {
                this.selectedNodeId = promotedSelection;
                this.selectedPath = "";
            } else {
                UniversalLawEditorScreen.FlatNode fallback = owner == null ? this.flattenNodes().get(0) : this.findNode(owner.nodeId);
                if (fallback == null) {
                    fallback = this.flattenNodes().get(0);
                }

                this.selectedPath = fallback.path;
                this.selectedNodeId = fallback.nodeId;
            }

            String subject = selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF ? "Else If gate" : "Node";
            if (includeDescendants) {
                this.markChanged(subject + " and its descendants removed.");
            } else if (promotedCount > 0) {
                this.markChanged(subject + " removed; " + promotedCount + " descendant node" + (promotedCount == 1 ? " was" : "s were") + " promoted.");
            } else {
                this.markChanged(subject + " removed.");
            }
        } else {
            this.setLocalError("The trigger and global exception policy are fixed root blocks.");
        }
    }

    private static ListTag takeDescendants(CompoundTag removedNode) {
        ListTag promoted = new ListTag();
        drainNodes(nodeList(removedNode, "Children"), promoted, promoted.size());
        ListTag elseIfBranches = nodeList(removedNode, "ElseIfBranches");

        while (!elseIfBranches.isEmpty()) {
            CompoundTag branch = (CompoundTag)elseIfBranches.remove(0);
            if (branch.contains("Condition", 10)) {
                CompoundTag condition = branch.getCompound("Condition");
                drainNodes(nodeList(branch, "Body"), nodeList(condition, "Children"), nodeList(condition, "Children").size());
                promoted.add(condition);
            }
        }

        drainNodes(nodeList(removedNode, "Otherwise"), promoted, promoted.size());
        return promoted;
    }

    private static void drainNodes(ListTag source, ListTag destination, int destinationIndex) {
        int index = Mth.clamp(destinationIndex, 0, destination.size());

        while (!source.isEmpty()) {
            destination.add(index++, source.remove(0));
        }
    }

    private void cycleScope() {
        this.pushUndo();
        int index = SCOPES.indexOf(this.draft.getString("Scope"));
        this.draft.putString("Scope", SCOPES.get(Math.floorMod(index + 1, SCOPES.size())));
        this.markChanged("Scope changed to " + this.scopeLabel() + ".");
    }

    private void cycleOwnerExceptionMode(CompoundTag policy) {
        this.pushUndo();
        String current = policy.getString("OwnerMode").trim().toLowerCase(Locale.ROOT);
        int index = OWNER_EXCEPTION_MODES.indexOf(current);
        policy.putString("OwnerMode", OWNER_EXCEPTION_MODES.get(Math.floorMod(index + 1, OWNER_EXCEPTION_MODES.size())));
        this.markChanged("Owner exception mode updated.");
    }

    private void addExactMatcher(CompoundTag policy) {
        if (nodeList(policy, "ExactMatchers").size() >= 64) {
            this.setLocalError("A law may contain at most 64 exact exceptions.");
        } else {
            this.pushUndo();
            CompoundTag matcher = new CompoundTag();
            matcher.putUUID("MatcherId", UUID.randomUUID());
            matcher.putString("Type", "player_uuid");
            matcher.putString("Value", "");
            nodeList(policy, "ExactMatchers").add(matcher);
            this.markChanged("Exact exception added; enter its UUID or choose another matcher type.");
        }
    }

    private void removeExactMatcher(CompoundTag policy, UUID matcherId) {
        ListTag matchers = nodeList(policy, "ExactMatchers");

        for (int index = 0; index < matchers.size(); index++) {
            CompoundTag matcher = matchers.getCompound(index);
            if (matcher.hasUUID("MatcherId") && matcher.getUUID("MatcherId").equals(matcherId)) {
                this.pushUndo();
                matchers.remove(index);
                this.markChanged("Exact exception removed.");
                return;
            }
        }
    }

    private void cycleMatcherType(CompoundTag matcher) {
        this.pushUndo();
        String current = matcher.getString("Type").trim().toLowerCase(Locale.ROOT);
        int index = MATCHER_TYPES.indexOf(current);
        String next = MATCHER_TYPES.get(Math.floorMod(index + 1, MATCHER_TYPES.size()));
        matcher.putString("Type", next);
        if (next.equals("owner")) {
            matcher.putString("Value", "");
        }

        this.markChanged("Exception matcher changed to " + displayValue(next) + ".");
    }

    private void updateMatcherValue(CompoundTag matcher, String value) {
        String safe = value.length() > 256 ? value.substring(0, 256) : value;
        if (!safe.equals(matcher.getString("Value"))) {
            this.pushUndo();
            matcher.putString("Value", safe);
            this.dirty = true;
            this.discardArmed = false;
            this.resultMessage = "Exception value changed; server validation is now stale.";
            this.resultColor = -8550504;
        }
    }

    private static void ensureMatcherShape(CompoundTag matcher) {
        if (!matcher.hasUUID("MatcherId")) {
            matcher.putUUID("MatcherId", UUID.randomUUID());
        }

        String normalized = matcher.getString("Type").trim().toLowerCase(Locale.ROOT);
        if (!MATCHER_TYPES.contains(normalized)) {
            normalized = "player_uuid";
        }

        matcher.putString("Type", normalized);
        if (!matcher.contains("Value", 8)) {
            matcher.putString("Value", "");
        }
    }

    private static String shortMatcherType(String type) {
        return switch (type) {
            case "player_uuid" -> "Player UUID";
            case "player_name" -> "Player name";
            case "entity_uuid" -> "Entity UUID";
            case "entity_type" -> "Entity type";
            case "entity_tag" -> "Entity tag";
            case "custom_name" -> "Custom name";
            case "team" -> "Team";
            case "owner" -> "Law owner";
            default -> readableId(type);
        };
    }

    private void cycleParameter(CompoundTag parameters, UniversalLawEditorScreen.ParameterSpec spec) {
        this.pushUndo();
        if (spec.kind == UniversalLawEditorScreen.ParameterKind.BOOLEAN) {
            parameters.putBoolean(spec.key, !Boolean.parseBoolean(parameterText(parameters, spec)));
        } else {
            String current = parameterText(parameters, spec);
            int index = spec.options.indexOf(current);
            parameters.putString(spec.key, spec.options.get(Math.floorMod(index + 1, spec.options.size())));
        }

        this.markChanged(spec.label + " updated.");
    }

    private void updateParameter(CompoundTag parameters, UniversalLawEditorScreen.ParameterSpec spec, String value) {
        try {
            switch (spec.kind) {
                case INTEGER: {
                    int parsed = Integer.parseInt(value);
                    if (!(parsed < spec.minimum) && !(parsed > spec.maximum)) {
                        if (parameters.contains(spec.key, 99) && parameters.getInt(spec.key) == parsed) {
                            return;
                        }

                        this.pushUndo();
                        parameters.putInt(spec.key, parsed);
                        break;
                    }

                    this.setLocalError(spec.label + " must be between " + (int)spec.minimum + " and " + (int)spec.maximum + ".");
                    return;
                }
                case DECIMAL: {
                    double parsed = Double.parseDouble(value);
                    if (Double.isFinite(parsed) && !(parsed < spec.minimum) && !(parsed > spec.maximum)) {
                        if (parameters.contains(spec.key, 99) && Double.compare(parameters.getDouble(spec.key), parsed) == 0) {
                            return;
                        }

                        this.pushUndo();
                        parameters.putDouble(spec.key, parsed);
                        break;
                    }

                    this.setLocalError(spec.label + " must be between " + spec.minimum + " and " + spec.maximum + ".");
                    return;
                }
                case BOOLEAN:
                case CHOICE:
                default:
                    return;
                case TEXT:
                    String safe = value.length() > spec.maximum ? value.substring(0, (int)spec.maximum) : value;
                    if (safe.equals(parameters.getString(spec.key))) {
                        return;
                    }

                    this.pushUndo();
                    parameters.putString(spec.key, safe);
            }

            this.dirty = true;
            this.discardArmed = false;
            this.resultMessage = spec.label + " changed; server validation is now stale.";
            this.resultColor = -8550504;
        } catch (NumberFormatException ignored) {
            this.setLocalError("Enter a valid number for " + spec.label + ".");
        }
    }

    private void validateDraft() {
        this.resultMessage = "Validating on the server...";
        this.resultColor = -9121793;
        UniversalLawNetwork.requestValidate(this.draftForNetwork());
    }

    private void dryRun() {
        this.resultMessage = "Running a mutation-free server preview...";
        this.resultColor = -9121793;
        UniversalLawNetwork.requestDryRun(this.draftForNetwork());
    }

    private void saveDraft() {
        this.resultMessage = "Saving authoritative revision...";
        this.resultColor = -9121793;
        UniversalLawNetwork.requestSave(this.draftForNetwork());
    }

    private CompoundTag draftForNetwork() {
        if (this.nameField != null) {
            this.draft.putString("Name", this.nameField.getValue().trim());
        }

        this.draft.putInt("Slot", this.authoritativeSlot);
        CompoundTag request = new CompoundTag();
        request.putInt("Slot", this.authoritativeSlot);
        request.putInt("ExpectedRevision", this.expectedRevision);
        request.put("Law", this.draft.copy());
        this.pendingClientRequestId = this.nextClientRequestId++;
        this.pendingDraftFingerprint = this.draft.toString().hashCode();
        request.putLong("ClientRequestId", this.pendingClientRequestId);
        request.putInt("DraftFingerprint", this.pendingDraftFingerprint);
        return request;
    }

    private boolean responseMatchesPendingDraft(CompoundTag data) {
        if (this.draft.toString().hashCode() != this.pendingDraftFingerprint) {
            return false;
        } else {
            return data.contains("ClientRequestId", 99) && data.getLong("ClientRequestId") != this.pendingClientRequestId
                ? false
                : !data.contains("DraftFingerprint", 99) || data.getInt("DraftFingerprint") == this.pendingDraftFingerprint;
        }
    }

    private void cancelEditor() {
        if (this.dirty && !this.discardArmed) {
            this.discardArmed = true;
            this.discardTicks = 100;
            this.resultMessage = "Unsaved changes: press Cancel or Escape again to discard.";
            this.resultColor = -18340;
            this.rebuildEditor();
        } else {
            UniversalLawClientState.openManager();
        }
    }

    private void undo() {
        if (!this.undo.isEmpty()) {
            this.redo.addLast(this.draft.copy());
            this.draft = this.undo.removeLast();
            this.dirty = true;
            this.resultMessage = "Undo.";
            this.resultColor = -8550504;
            this.rebuildEditor();
        }
    }

    private void redo() {
        if (!this.redo.isEmpty()) {
            this.undo.addLast(this.draft.copy());
            this.draft = this.redo.removeLast();
            this.dirty = true;
            this.resultMessage = "Redo.";
            this.resultColor = -8550504;
            this.rebuildEditor();
        }
    }

    private void pushUndo() {
        if (this.undo.size() >= 32) {
            this.undo.removeFirst();
        }

        this.undo.addLast(this.draft.copy());
        this.redo.clear();
    }

    private void markChanged(String message) {
        this.dirty = true;
        this.discardArmed = false;
        this.resultMessage = message;
        this.resultColor = -8550504;
        this.rebuildEditor();
    }

    private void setLocalError(String message) {
        this.resultMessage = message;
        this.resultColor = -38537;
    }

    private void rebuildEditor() {
        if (this.minecraft != null) {
            this.clearWidgets();
            this.init();
        }
    }

    private List<UniversalLawEditorScreen.NodeDefinition> filteredPalette() {
        String search = this.appliedSearch.trim().toLowerCase(Locale.ROOT);
        return DEFINITIONS.stream()
            .filter(definition -> definition.category == this.paletteCategory)
            .filter(
                definition -> search.isEmpty()
                    || definition.label.toLowerCase(Locale.ROOT).contains(search)
                    || definition.id.toLowerCase(Locale.ROOT).contains(search)
            )
            .toList();
    }

    private List<UniversalLawEditorScreen.FlatNode> flattenNodes() {
        List<UniversalLawEditorScreen.FlatNode> flattened = new ArrayList<>();
        CompoundTag trigger = this.draft.getCompound("Trigger");
        flattened.add(
            new UniversalLawEditorScreen.FlatNode(
                "Trigger", trigger, null, -1, 0, true, false, null, nodeId(trigger), UniversalLawEditorScreen.FlatKind.TRIGGER, UniversalLaw.NIL_UUID, null, ""
            )
        );
        CompoundTag exceptions = this.draft.getCompound("Exceptions");
        flattened.add(
            new UniversalLawEditorScreen.FlatNode(
                "Exceptions",
                exceptions,
                null,
                -1,
                0,
                false,
                false,
                null,
                nodeId(exceptions),
                UniversalLawEditorScreen.FlatKind.EXCEPTIONS,
                UniversalLaw.NIL_UUID,
                null,
                "GLOBAL"
            )
        );
        this.flatten(nodeList(this.draft, "Body"), "Body", null, UniversalLaw.NIL_UUID, 0, false, "", flattened);
        return flattened;
    }

    private void flatten(
        ListTag list,
        String path,
        String ownerPath,
        UUID ownerNodeId,
        int depth,
        boolean otherwise,
        String branchLabel,
        List<UniversalLawEditorScreen.FlatNode> output
    ) {
        if (depth <= 14) {
            for (int index = 0; index < list.size(); index++) {
                CompoundTag node = list.getCompound(index);
                ensureNodeShape(node, depth, new HashSet<>());
                String nodePath = path + "/" + index;
                UUID id = nodeId(node);
                output.add(
                    new UniversalLawEditorScreen.FlatNode(
                        nodePath,
                        node,
                        list,
                        index,
                        depth,
                        false,
                        otherwise,
                        ownerPath,
                        id,
                        UniversalLawEditorScreen.FlatKind.NODE,
                        ownerNodeId,
                        null,
                        branchLabel
                    )
                );
                this.flatten(nodeList(node, "Children"), nodePath + "/Children", nodePath, id, depth + 1, false, "THEN", output);
                ListTag elseIf = nodeList(node, "ElseIfBranches");

                for (int branchIndex = 0; branchIndex < elseIf.size(); branchIndex++) {
                    CompoundTag branch = elseIf.getCompound(branchIndex);
                    if (!branch.hasUUID("BranchId")) {
                        branch.putUUID("BranchId", UUID.randomUUID());
                    }

                    CompoundTag condition = branch.contains("Condition", 10)
                        ? branch.getCompound("Condition")
                        : newNode(definition("minefinity_gauntlet:condition_chance"));
                    branch.put("Condition", condition);
                    ensureNodeShape(condition, depth + 1, new HashSet<>());
                    String conditionPath = nodePath + "/ElseIfBranches/" + branchIndex + "/Condition";
                    UUID conditionId = nodeId(condition);
                    output.add(
                        new UniversalLawEditorScreen.FlatNode(
                            conditionPath,
                            condition,
                            elseIf,
                            branchIndex,
                            depth + 1,
                            false,
                            true,
                            nodePath,
                            conditionId,
                            UniversalLawEditorScreen.FlatKind.ELSE_IF,
                            id,
                            branch,
                            "ELSE IF"
                        )
                    );
                    this.flatten(
                        nodeList(branch, "Body"), nodePath + "/ElseIfBranches/" + branchIndex + "/Body", nodePath, id, depth + 2, false, "THEN", output
                    );
                }

                this.flatten(nodeList(node, "Otherwise"), nodePath + "/Otherwise", nodePath, id, depth + 1, true, "ELSE", output);
            }
        }
    }

    private UniversalLawEditorScreen.FlatNode selectedNode() {
        UniversalLawEditorScreen.FlatNode selected = this.findNode(this.selectedNodeId);
        if (selected == null) {
            selected = this.findNode(this.selectedPath);
        }

        if (selected == null && !this.flattenNodes().isEmpty()) {
            selected = this.flattenNodes().get(0);
        }

        if (selected != null) {
            this.selectedNodeId = selected.nodeId;
            this.selectedPath = selected.path;
        }

        return selected;
    }

    private UniversalLawEditorScreen.FlatNode findNode(String path) {
        return this.flattenNodes().stream().filter(node -> node.path.equals(path)).findFirst().orElse(null);
    }

    private UniversalLawEditorScreen.FlatNode findNode(UUID id) {
        return id != null && !id.equals(UniversalLaw.NIL_UUID)
            ? this.flattenNodes().stream().filter(node -> node.nodeId.equals(id)).findFirst().orElse(null)
            : null;
    }

    private UniversalLawEditorScreen.FlatNode selectedConditionOwner() {
        UniversalLawEditorScreen.FlatNode selected = this.selectedNode();
        if (selected == null || selected.trigger) {
            return null;
        }

        if (selected.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF) {
            return this.findNode(selected.ownerNodeId);
        }

        if (supportsElse(definition(selected.type()))) {
            return selected;
        }

        UniversalLawEditorScreen.FlatNode owner = this.findNode(selected.ownerNodeId);
        return owner != null && supportsElse(definition(owner.type())) ? owner : null;
    }

    private void armBranchInsert(UniversalLawEditorScreen.InsertMode mode) {
        UniversalLawEditorScreen.FlatNode owner = this.selectedConditionOwner();
        if (owner == null) {
            this.setLocalError("Select an If or Else If gate first.");
        } else {
            this.selectedNodeId = owner.nodeId;
            this.selectedPath = owner.path;
            this.insertMode = mode;
            this.resultMessage = mode == UniversalLawEditorScreen.InsertMode.ELSE_IF
                ? "Choose a Conditions palette card for the new Else If gate."
                : "Choose or drag a palette card into the Else lane.";
            this.resultColor = -9121793;
            this.rebuildEditor();
        }
    }

    private int bodyNodeCount() {
        return (int)this.flattenNodes()
            .stream()
            .filter(node -> node.kind == UniversalLawEditorScreen.FlatKind.NODE || node.kind == UniversalLawEditorScreen.FlatKind.ELSE_IF)
            .count();
    }

    private int bodyActionCount() {
        return (int)this.flattenNodes().stream().filter(node -> !node.trigger && isAction(definition(node.type()))).count();
    }

    private int paletteVisibleRows() {
        return this.paletteRect.height <= 0 ? 1 : Math.max(1, (this.paletteRect.bottom() - (this.paletteRect.y + 33) - 2) / 16);
    }

    private int procedureVisibleRows() {
        return this.procedureRect.height <= 0 ? 1 : Math.max(1, (this.procedureRect.bottom() - (this.procedureRect.y + 33) - 2) / 16);
    }

    private int inspectorVisibleRows() {
        return this.inspectorRect.height <= 0 ? 1 : Math.max(1, (this.inspectorRect.bottom() - (this.inspectorRect.y + 33) - 2) / 28);
    }

    private String preview() {
        UniversalLawEditorScreen.NodeDefinition trigger = definition(this.draft.getCompound("Trigger").getString("Type"));
        List<UniversalLawEditorScreen.FlatNode> nodes = this.flattenNodes();
        StringBuilder preview = new StringBuilder("When ").append(trigger.label.toLowerCase(Locale.ROOT));
        int shown = 0;

        for (int index = 2; index < nodes.size() && shown < 4; shown++) {
            preview.append(" → ").append(definition(nodes.get(index).type()).label);
            index++;
        }

        if (nodes.size() > 6) {
            preview.append(" → …");
        }

        return preview.toString();
    }

    private String scopeLabel() {
        String scope = this.draft.getString("Scope");
        return scope.isBlank() ? "Personal" : Character.toUpperCase(scope.charAt(0)) + scope.substring(1);
    }

    private void ensureDraftShape() {
        if (!this.draft.contains("Name", 8)) {
            this.draft.putString("Name", "New Universal Law");
        }

        if (!this.draft.contains("Scope", 8) || !SCOPES.contains(this.draft.getString("Scope"))) {
            this.draft.putString("Scope", "personal");
        }

        if (!this.draft.contains("Trigger", 10)) {
            this.draft.put("Trigger", newNode(definition("minefinity_gauntlet:manual")));
        }

        ensureNodeShape(this.draft.getCompound("Trigger"), 0, new HashSet<>());
        ListTag body = nodeList(this.draft, "Body");
        Set<UUID> seen = new HashSet<>();

        for (int index = 0; index < body.size(); index++) {
            ensureNodeShape(body.getCompound(index), 0, seen);
        }

        CompoundTag exceptions = this.draft.contains("Exceptions", 10) ? this.draft.getCompound("Exceptions") : new CompoundTag();
        String ownerMode = exceptions.getString("OwnerMode").trim().toLowerCase(Locale.ROOT);
        if (!OWNER_EXCEPTION_MODES.contains(ownerMode)) {
            ownerMode = "none";
        }

        exceptions.putString("OwnerMode", ownerMode);
        if (!exceptions.contains("ExcludeAllFullGauntletHolders", 1)) {
            exceptions.putBoolean("ExcludeAllFullGauntletHolders", false);
        }

        nodeId(exceptions);
        nodeList(exceptions, "ExactMatchers");
        this.draft.put("Exceptions", exceptions);
    }

    private static CompoundTag newNode(UniversalLawEditorScreen.NodeDefinition definition) {
        CompoundTag node = new CompoundTag();
        node.putUUID("NodeId", UUID.randomUUID());
        node.putUUID("ThenBranchId", UUID.randomUUID());
        node.putUUID("ElseBranchId", UUID.randomUUID());
        node.putString("Type", definition.id);
        CompoundTag parameters = new CompoundTag();

        for (UniversalLawEditorScreen.ParameterSpec spec : definition.parameters) {
            putDefault(parameters, spec);
        }

        node.put("Parameters", parameters);
        return node;
    }

    private static UUID nodeId(CompoundTag node) {
        if (!node.hasUUID("NodeId")) {
            node.putUUID("NodeId", UUID.randomUUID());
        }

        return node.getUUID("NodeId");
    }

    private static void ensureNodeShape(CompoundTag node, int depth, Set<UUID> seen) {
        if (node != null && depth <= 15) {
            UUID id = nodeId(node);
            if (!seen.add(id)) {
                id = UUID.randomUUID();
                node.putUUID("NodeId", id);
                seen.add(id);
            }

            if (!node.hasUUID("ThenBranchId")) {
                node.putUUID("ThenBranchId", UUID.randomUUID());
            }

            if (!node.hasUUID("ElseBranchId")) {
                node.putUUID("ElseBranchId", UUID.randomUUID());
            }

            if (!node.contains("Parameters", 10)) {
                node.put("Parameters", new CompoundTag());
            }

            for (String key : List.of("Children", "Otherwise")) {
                ListTag children = nodeList(node, key);

                for (int index = 0; index < children.size(); index++) {
                    ensureNodeShape(children.getCompound(index), depth + 1, seen);
                }
            }

            ListTag elseIf = nodeList(node, "ElseIfBranches");

            for (int index = 0; index < elseIf.size(); index++) {
                CompoundTag branch = elseIf.getCompound(index);
                if (!branch.hasUUID("BranchId")) {
                    branch.putUUID("BranchId", UUID.randomUUID());
                }

                CompoundTag condition = branch.contains("Condition", 10)
                    ? branch.getCompound("Condition")
                    : newNode(definition("minefinity_gauntlet:condition_chance"));
                branch.put("Condition", condition);
                ensureNodeShape(condition, depth + 1, seen);
                ListTag body = nodeList(branch, "Body");

                for (int bodyIndex = 0; bodyIndex < body.size(); bodyIndex++) {
                    ensureNodeShape(body.getCompound(bodyIndex), depth + 1, seen);
                }
            }
        }
    }

    private static CompoundTag parameters(CompoundTag node) {
        if (!node.contains("Parameters", 10)) {
            node.put("Parameters", new CompoundTag());
        }

        return node.getCompound("Parameters");
    }

    private static ListTag nodeList(CompoundTag owner, String key) {
        if (!owner.contains(key, 9)) {
            owner.put(key, new ListTag());
        }

        return owner.getList(key, 10);
    }

    private static void putDefault(CompoundTag parameters, UniversalLawEditorScreen.ParameterSpec spec) {
        switch (spec.kind) {
            case INTEGER:
                parameters.putInt(spec.key, Integer.parseInt(spec.defaultValue));
                break;
            case DECIMAL:
                parameters.putDouble(spec.key, Double.parseDouble(spec.defaultValue));
                break;
            case BOOLEAN:
                parameters.putBoolean(spec.key, Boolean.parseBoolean(spec.defaultValue));
                break;
            case CHOICE:
            case TEXT:
                parameters.putString(spec.key, spec.defaultValue);
                break;
            case MATCHER:
                if (!spec.defaultValue.isBlank()) {
                    CompoundTag matcher = new CompoundTag();
                    matcher.putUUID("MatcherId", UUID.randomUUID());
                    matcher.putString("Type", "entity_type");
                    matcher.putString("Value", spec.defaultValue);
                    parameters.put(spec.key, matcher);
                }
        }
    }

    private static String parameterText(CompoundTag parameters, UniversalLawEditorScreen.ParameterSpec spec) {
        if (!parameters.contains(spec.key)) {
            return spec.kind == UniversalLawEditorScreen.ParameterKind.MATCHER ? "all entities" : spec.defaultValue;
        }

        return switch (spec.kind) {
            case INTEGER -> String.valueOf(parameters.getInt(spec.key));
            case DECIMAL -> String.valueOf(parameters.getDouble(spec.key));
            case BOOLEAN -> String.valueOf(parameters.getBoolean(spec.key));
            case CHOICE, TEXT -> parameters.getString(spec.key);
            case MATCHER -> {
                if (!parameters.contains(spec.key, 10)) {
                    yield "all entities";
                } else {
                    CompoundTag matcher = matcherParameter(parameters, spec.key);
                    yield matcher.getString("Type") + ":" + matcher.getString("Value");
                }
            }
        };
    }

    private static CompoundTag matcherParameter(CompoundTag parameters, String key) {
        CompoundTag matcher = parameters.contains(key, 10) ? parameters.getCompound(key) : new CompoundTag();
        ensureMatcherShape(matcher);
        parameters.put(key, matcher);
        return matcher;
    }

    private static String displayValue(String value) {
        return value.isBlank() ? "-" : value.replace('_', ' ');
    }

    private static String definitionTooltip(UniversalLawEditorScreen.NodeDefinition definition, UniversalLawEditorScreen.FlatNode node) {
        StringBuilder tooltip = new StringBuilder(definition.description);
        tooltip.append("\nCategory: ").append(definition.category.label);
        if (definition.category == UniversalLawEditorScreen.Category.SPACE
            || definition.category == UniversalLawEditorScreen.Category.POWER
            || definition.category == UniversalLawEditorScreen.Category.REALITY
            || definition.category == UniversalLawEditorScreen.Category.TIME
            || definition.category == UniversalLawEditorScreen.Category.SOUL
            || definition.category == UniversalLawEditorScreen.Category.MIND) {
            tooltip.append(" Stone");
        }

        tooltip.append(". Server cost: ").append(isAction(definition) ? "4" : (definition.id.endsWith("target_all_hostiles") ? "5" : "1")).append('.');
        if (!definition.parameters.isEmpty()) {
            tooltip.append(" Inputs: ");

            for (int index = 0; index < definition.parameters.size(); index++) {
                if (index > 0) {
                    tooltip.append(", ");
                }

                UniversalLawEditorScreen.ParameterSpec spec = definition.parameters.get(index);
                tooltip.append(spec.label).append(" [").append(spec.key).append(']');
            }

            tooltip.append('.');
        }
        tooltip.append(" Output: ").append(switch (definition.category) {
            case EVENTS -> "event context";
            case TARGETS -> "current target selection";
            case CONDITIONS -> "Then or Else branch";
            case FLOW -> "scheduled child branch";
            default -> "server-authoritative world mutation";
        }).append('.');
        if (supportsThen(definition)) {
            tooltip.append(" Accepts a Then branch.");
        }

        if (supportsElse(definition)) {
            tooltip.append(" Accepts an Else branch.");
        }

        if (node != null && !node.trigger) {
            tooltip.append(" Current procedure depth: ").append(node.depth + 1).append('/').append(12).append('.');
        }

        return tooltip.toString();
    }

    private static String resultSummary(CompoundTag data, String fallback) {
        String message = data.getString("Message");
        if (!message.isBlank()) {
            return message;
        }

        if (data.contains("Issues", 9)) {
            ListTag issues = data.getList("Issues", 10);
            if (!issues.isEmpty()) {
                String first = issues.getCompound(0).getString("Message");
                return issues.size() == 1 ? first : first + " (and " + (issues.size() - 1) + " more)";
            }
        }

        return fallback;
    }

    private static String parentPath(String path) {
        int separator = path.lastIndexOf(47);
        return separator < 0 ? path : path.substring(0, separator);
    }

    private static boolean supportsThen(UniversalLawEditorScreen.NodeDefinition definition) {
        return definition.category == UniversalLawEditorScreen.Category.CONDITIONS
            || definition.category == UniversalLawEditorScreen.Category.FLOW
            || definition.id.endsWith(":time_delay");
    }

    private static boolean supportsElse(UniversalLawEditorScreen.NodeDefinition definition) {
        return definition.category == UniversalLawEditorScreen.Category.CONDITIONS;
    }

    private static boolean isAction(UniversalLawEditorScreen.NodeDefinition definition) {
        return switch (definition.category) {
            case SPACE, POWER, REALITY, TIME, SOUL, MIND, RULES -> true;
            default -> false;
        };
    }

    private static UniversalLawEditorScreen.NodeDefinition definition(String id) {
        return "minefinity_gauntlet:root_exceptions".equals(id)
            ? new UniversalLawEditorScreen.NodeDefinition(
                id,
                "Global exceptions",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.INFINITY,
                "Law-wide owner, gauntlet-holder, and exact identity exemptions.",
                List.of()
            )
            : DEFINITIONS.stream()
                .filter(definition -> definition.id.equals(id))
                .findFirst()
                .orElse(
                    new UniversalLawEditorScreen.NodeDefinition(
                        id != null && !id.isBlank() ? id : "minefinity_gauntlet:invalid_node",
                        readableId(id),
                        UniversalLawEditorScreen.Category.FLOW,
                        StoneTheme.INFINITY,
                        "Unknown server block. It can be inspected or removed but will fail validation.",
                        List.of()
                    )
                );
    }

    private static String readableId(String id) {
        if (id != null && !id.isBlank()) {
            String path = id.contains(":") ? id.substring(id.indexOf(58) + 1) : id;
            StringBuilder result = new StringBuilder();

            for (String word : path.split("_")) {
                if (!result.isEmpty()) {
                    result.append(' ');
                }

                if (!word.isEmpty()) {
                    result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
                }
            }

            return result.toString();
        } else {
            return "Unknown block";
        }
    }

    private static String indent(int depth) {
        return "  ".repeat(Math.min(depth, 12)) + (depth > 0 ? "↳ " : "");
    }

    private static List<UniversalLawEditorScreen.NodeDefinition> createDefinitions() {
        List<UniversalLawEditorScreen.NodeDefinition> definitions = new ArrayList<>();
        definitions.add(
            node("manual", "Manual invocation", UniversalLawEditorScreen.Category.EVENTS, StoneTheme.INFINITY, "Runs only when explicitly invoked.")
        );
        definitions.add(
            node(
                "while_enabled",
                "While law is enabled",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.INFINITY,
                "Continuously evaluates while this law remains enabled."
            )
        );
        definitions.add(
            node(
                "interval",
                "Interval timer",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.TIME,
                "Runs on a bounded server timer.",
                integer("interval_ticks", "Interval ticks", 20, 72000, 200)
            )
        );
        definitions.add(
            node("player_hurt", "Owner is hurt", UniversalLawEditorScreen.Category.EVENTS, StoneTheme.SOUL, "Fires when the law owner takes damage.")
        );
        definitions.add(
            node(
                "player_deals_damage",
                "Owner deals damage",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.POWER,
                "Fires after the owner damages a living entity."
            )
        );
        definitions.add(
            node("entity_killed", "Owner kills entity", UniversalLawEditorScreen.Category.EVENTS, StoneTheme.SOUL, "Fires when the owner kills an entity.")
        );
        definitions.add(
            node("block_break", "Owner breaks block", UniversalLawEditorScreen.Category.EVENTS, StoneTheme.REALITY, "Fires when the owner breaks a block.")
        );
        definitions.add(
            node("block_place", "Owner places block", UniversalLawEditorScreen.Category.EVENTS, StoneTheme.REALITY, "Fires when the owner places a block.")
        );
        definitions.add(
            node(
                "dimension_change",
                "Owner changes dimension",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.SPACE,
                "Fires after the owner changes dimension."
            )
        );
        definitions.add(
            node(
                "entity_spawn",
                "Entity spawns nearby",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.SOUL,
                "Fires for a loaded entity spawn near the owner.",
                decimal("radius", "Owner radius", 1.0, 32.0, 16.0)
            )
        );
        definitions.add(
            node(
                "entity_death",
                "Entity dies nearby",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.SOUL,
                "Fires for a loaded living death near the owner.",
                decimal("radius", "Owner radius", 1.0, 32.0, 16.0)
            )
        );
        definitions.add(
            node(
                "gauntlet_use",
                "Gauntlet used",
                UniversalLawEditorScreen.Category.EVENTS,
                StoneTheme.INFINITY,
                "Fires when the owner uses the Infinity Gauntlet."
            )
        );
        definitions.add(
            node("target_self", "Select owner", UniversalLawEditorScreen.Category.TARGETS, StoneTheme.MIND, "Makes the law owner the current target.")
        );
        definitions.add(
            node("target_actor", "Select event actor", UniversalLawEditorScreen.Category.TARGETS, StoneTheme.MIND, "Selects the actor supplied by the trigger.")
        );
        definitions.add(
            node(
                "target_subject",
                "Select event subject",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects the subject supplied by the trigger."
            )
        );
        definitions.add(
            node("target_attacker", "Select attacker", UniversalLawEditorScreen.Category.TARGETS, StoneTheme.MIND, "Selects the entity that hurt the owner.")
        );
        definitions.add(
            node(
                "target_nearest_hostile",
                "Nearest hostile",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Finds the nearest loaded hostile within the selected radius.",
                decimal("radius", "Radius", 1.0, 32.0, 16.0)
            )
        );
        definitions.add(
            node(
                "target_all_hostiles",
                "All nearby hostiles",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects up to 64 loaded hostiles for following actions.",
                decimal("radius", "Radius", 1.0, 32.0, 16.0),
                integer("limit", "Target limit", 1, 64, 16)
            )
        );
        definitions.add(
            node(
                "target_entity_type",
                "Exact entity type",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects entities with this exact registry ID.",
                text("entity_type", "Entity type", "minecraft:wither")
            )
        );
        definitions.add(
            node(
                "target_entity_uuid",
                "Exact entity UUID",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects one loaded entity by stable UUID.",
                text("entity_uuid", "Entity UUID", "00000000-0000-0000-0000-000000000000")
            )
        );
        definitions.add(
            node(
                "target_player_name",
                "Exact player name",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects an online player by exact name; the server remains authoritative.",
                text("player_name", "Player name", "Player")
            )
        );
        definitions.add(
            node(
                "target_player_uuid",
                "Exact player UUID",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Selects a player by stable UUID.",
                text("player_uuid", "Player UUID", "00000000-0000-0000-0000-000000000000")
            )
        );
        definitions.add(
            node(
                "target_matcher",
                "Select exact matcher",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Replaces the current selection with entities matching an exact typed matcher.",
                matcher("matcher", "Matcher", "minecraft:wither")
            )
        );
        definitions.add(
            node(
                "target_add",
                "Add matching targets",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Unions exact matcher results into the current target set.",
                matcher("matcher", "Matcher", "minecraft:wither")
            )
        );
        definitions.add(
            node(
                "target_except",
                "Except matching targets",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Subtracts exact matcher results from the current target set.",
                matcher("matcher", "Matcher", "minecraft:player")
            )
        );
        definitions.add(
            node(
                "filter_matcher",
                "Filter current targets",
                UniversalLawEditorScreen.Category.TARGETS,
                StoneTheme.MIND,
                "Keeps only current targets matching this typed matcher.",
                matcher("matcher", "Matcher", "minecraft:wither")
            )
        );
        definitions.add(
            node(
                "condition_health_below",
                "If health is below",
                UniversalLawEditorScreen.Category.CONDITIONS,
                StoneTheme.SOUL,
                "Runs Then when the current living target is below this health.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject", "attacker"),
                decimal("health", "Health", 0.5, 2048.0, 8.0)
            )
        );
        definitions.add(
            node(
                "condition_target_hostile",
                "If target is hostile",
                UniversalLawEditorScreen.Category.CONDITIONS,
                StoneTheme.MIND,
                "Runs Then when the current target is hostile.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker")
            )
        );
        definitions.add(
            node(
                "condition_chance",
                "If random chance",
                UniversalLawEditorScreen.Category.CONDITIONS,
                StoneTheme.REALITY,
                "Runs Then with a deterministic server-side probability.",
                decimal("chance", "Chance (0-1)", 0.0, 1.0, 0.5)
            )
        );
        definitions.add(
            node(
                "condition_sneaking",
                "If owner is sneaking",
                UniversalLawEditorScreen.Category.CONDITIONS,
                StoneTheme.MIND,
                "Runs Then while the owner is sneaking."
            )
        );
        definitions.add(
            node(
                "condition_night",
                "If it is night",
                UniversalLawEditorScreen.Category.CONDITIONS,
                StoneTheme.TIME,
                "Runs Then during the world's night interval."
            )
        );
        definitions.add(
            node(
                "flow_wait",
                "Wait",
                UniversalLawEditorScreen.Category.FLOW,
                StoneTheme.TIME,
                "Schedules the child branch after a bounded delay.",
                integer("ticks", "Delay ticks", 1, 1200, 20)
            )
        );
        definitions.add(
            node(
                "space_teleport_owner",
                "Teleport owner",
                UniversalLawEditorScreen.Category.SPACE,
                StoneTheme.SPACE,
                "Safely teleports the owner to an approved destination.",
                choice("destination", "Destination", "anchor", "anchor", "spawn", "world_spawn", "event_position")
            )
        );
        definitions.add(
            node(
                "space_teleport_coordinates",
                "Coordinate teleport",
                UniversalLawEditorScreen.Category.SPACE,
                StoneTheme.SPACE,
                "Teleports selected living targets to exact coordinates, or adds X/Y/Z offsets to each target's current coordinates.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject", "attacker"),
                choice("coordinate_mode", "Coordinate mode", "relative", "relative", "absolute"),
                decimal("x", "X / X offset", -3.0E7, 3.0E7, 0.0),
                decimal("y", "Y / Y offset", -4096.0, 4096.0, 0.0),
                decimal("z", "Z / Z offset", -3.0E7, 3.0E7, 0.0),
                bool("safe", "Find safe landing", true),
                bool("include_players", "Include other players", false)
            )
        );
        definitions.add(
            node(
                "space_pull",
                "Event-horizon pull",
                UniversalLawEditorScreen.Category.SPACE,
                StoneTheme.SPACE,
                "Pulls selected ordinary entities toward the event position.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                decimal("radius", "Radius", 1.0, 32.0, 12.0),
                decimal("strength", "Strength", 0.1, 3.0, 1.0)
            )
        );
        definitions.add(
            node(
                "power_damage",
                "Power strike",
                UniversalLawEditorScreen.Category.POWER,
                StoneTheme.POWER,
                "Deals bounded owner-attributed damage to ordinary non-player targets.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                decimal("amount", "Damage", 0.5, 40.0, 4.0)
            )
        );
        definitions.add(
            node(
                "power_knockback",
                "Power launch",
                UniversalLawEditorScreen.Category.POWER,
                StoneTheme.POWER,
                "Launches ordinary non-player targets with bounded force.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                decimal("strength", "Strength", 0.1, 4.0, 1.5)
            )
        );
        definitions.add(
            node(
                "power_empower",
                "Power empowerment",
                UniversalLawEditorScreen.Category.POWER,
                StoneTheme.POWER,
                "Grants the owner or allied targets Strength and Resistance for a bounded duration.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 200),
                integer("amplifier", "Amplifier", 0, 4, 0)
            )
        );
        definitions.add(
            node(
                "power_explosion",
                "Cataclysmic explosion",
                UniversalLawEditorScreen.Category.POWER,
                StoneTheme.POWER,
                "Creates a fully configurable explosion against the selected center and targets.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject", "attacker"),
                decimal("strength", "Strength", 0.0, 256.0, 16.0),
                bool("fire", "Create fire", false),
                choice("block_mode", "Block mode", "destroy", "none", "break", "destroy", "erase", "mob", "tnt", "trigger"),
                decimal("entity_damage_scale", "Damage scale", 0.0, 1024.0, 1.0),
                decimal("knockback_scale", "Knockback scale", 0.0, 1024.0, 1.0),
                bool("include_players", "Include players", true)
            )
        );
        definitions.add(
            node(
                "reality_heal",
                "Reality restoration",
                UniversalLawEditorScreen.Category.REALITY,
                StoneTheme.REALITY,
                "Restores bounded health to the owner and allies.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                decimal("amount", "Health", 0.5, 40.0, 4.0)
            )
        );
        definitions.add(
            node(
                "reality_effect",
                "Reality blessing",
                UniversalLawEditorScreen.Category.REALITY,
                StoneTheme.REALITY,
                "Applies a bounded beneficial effect to the owner or allies.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                choice("effect", "Effect", "regeneration", "regeneration", "resistance", "speed", "absorption"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                integer("amplifier", "Amplifier", 0, 4, 0)
            )
        );
        definitions.add(
            node(
                "reality_erase_entity",
                "Existence erasure",
                UniversalLawEditorScreen.Category.REALITY,
                StoneTheme.REALITY,
                "Directly removes selected entities with the red Reality dissolve result and no projectile, death animation, drops, or experience.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject", "attacker"),
                bool("include_players", "Include players", false)
            )
        );
        definitions.add(
            node(
                "reality_destroy_blocks",
                "Annihilate blocks",
                UniversalLawEditorScreen.Category.REALITY,
                StoneTheme.REALITY,
                "Destroys blocks in a configurable sphere, box, cylinder, line, or connected region.",
                choice("center", "Center", "event", "event", "owner", "selection"),
                choice("shape", "Shape", "sphere", "sphere", "box", "cylinder", "line", "connected"),
                decimal("radius", "Radius", 0.0, 512.0, 16.0),
                integer("size_x", "Size X", 1, 1024, 32),
                integer("size_y", "Size Y", 1, 1024, 32),
                integer("size_z", "Size Z", 1, 1024, 32),
                integer("max_blocks", "Maximum blocks", 1, 1000000, 65536),
                text("block_filter", "Block filter", "*"),
                bool("drops", "Drop blocks", false),
                bool("include_block_entities", "Block entities", true)
            )
        );
        definitions.add(
            node(
                "reality_replace_blocks",
                "Rewrite blocks",
                UniversalLawEditorScreen.Category.REALITY,
                StoneTheme.REALITY,
                "Replaces every matching block in a configurable volume.",
                choice("center", "Center", "event", "event", "owner", "selection"),
                choice("shape", "Shape", "sphere", "sphere", "box", "cylinder", "line", "connected"),
                decimal("radius", "Radius", 0.0, 512.0, 16.0),
                integer("size_x", "Size X", 1, 1024, 32),
                integer("size_y", "Size Y", 1, 1024, 32),
                integer("size_z", "Size Z", 1, 1024, 32),
                integer("max_blocks", "Maximum blocks", 1, 1000000, 65536),
                text("block_filter", "Block filter", "*"),
                bool("drops", "Drop replaced blocks", false),
                bool("include_block_entities", "Block entities", true),
                text("replacement", "Replacement", "minecraft:air"),
                bool("update_neighbors", "Update neighbors", true)
            )
        );
        definitions.add(
            node(
                "time_slow",
                "Temporal slow",
                UniversalLawEditorScreen.Category.TIME,
                StoneTheme.TIME,
                "Slows selected ordinary non-player entities for a bounded duration.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                integer("amplifier", "Amplifier", 0, 4, 1)
            )
        );
        definitions.add(
            node(
                "time_delay",
                "Delay branch",
                UniversalLawEditorScreen.Category.TIME,
                StoneTheme.TIME,
                "Runs its child branch after a bounded delay.",
                integer("ticks", "Delay ticks", 1, 1200, 20)
            )
        );
        definitions.add(
            node(
                "time_accelerate",
                "Temporal acceleration",
                UniversalLawEditorScreen.Category.TIME,
                StoneTheme.TIME,
                "Grants the owner or allied targets Speed and Haste for a bounded duration.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 200),
                integer("amplifier", "Amplifier", 0, 4, 0)
            )
        );
        definitions.add(
            node(
                "time_erase_entity",
                "Erase entity",
                UniversalLawEditorScreen.Category.TIME,
                StoneTheme.TIME,
                "Directly removes selected entities with the green Time dissolve result and no projectile, using discard, kill, or timeline semantics.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker", "owner"),
                choice("mode", "Mode", "timeline", "discard", "kill", "timeline"),
                bool("include_players", "Include players", true),
                bool("suppress_drops", "Suppress drops", true),
                bool("persistent", "Persistent erasure", true)
            )
        );
        definitions.add(
            node(
                "time_erase_timeline",
                "Erase timeline",
                UniversalLawEditorScreen.Category.TIME,
                StoneTheme.TIME,
                "Directly erases selected entities with the green Time dissolve result and optional timeline persistence, without spawning a projectile.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker", "owner"),
                choice("mode", "Mode", "timeline", "discard", "kill", "timeline"),
                bool("include_players", "Include players", true),
                bool("suppress_drops", "Suppress drops", true),
                bool("persistent", "Persistent erasure", true)
            )
        );
        definitions.add(
            node(
                "soul_barrier",
                "Soul barrier",
                UniversalLawEditorScreen.Category.SOUL,
                StoneTheme.SOUL,
                "Grants bounded absorption health to the owner and allies.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                decimal("strength", "Barrier health", 1.0, 20.0, 4.0)
            )
        );
        definitions.add(
            node(
                "soul_life_transfer",
                "Life transfer",
                UniversalLawEditorScreen.Category.SOUL,
                StoneTheme.SOUL,
                "Drains bounded health from ordinary non-player targets into the owner.",
                choice("target", "Source", "selection", "selection", "actor", "subject", "attacker"),
                decimal("amount", "Health", 0.5, 20.0, 2.0)
            )
        );
        definitions.add(
            node(
                "soul_cleanse",
                "Soul cleanse",
                UniversalLawEditorScreen.Category.SOUL,
                StoneTheme.SOUL,
                "Removes harmful effects and optionally extinguishes the owner or allied living targets.",
                choice("target", "Target", "selection", "selection", "owner", "actor", "subject"),
                bool("extinguish", "Extinguish fire", true)
            )
        );
        definitions.add(
            node(
                "mind_message",
                "Imperious proclamation",
                UniversalLawEditorScreen.Category.MIND,
                StoneTheme.MIND,
                "Forces an unmistakable proclamation into the chosen player's chat, action bar, or title.",
                choice("target", "Target", "owner", "owner", "selection", "actor", "subject"),
                choice("display", "Display", "actionbar", "actionbar", "chat", "title"),
                text("message", "Message", "Universal Law activated")
            )
        );
        definitions.add(
            node(
                "mind_glow",
                "Expose targets",
                UniversalLawEditorScreen.Category.MIND,
                StoneTheme.MIND,
                "Makes current targets glow temporarily.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 100)
            )
        );
        definitions.add(
            node(
                "mind_clear_aggro",
                "Clear aggression",
                UniversalLawEditorScreen.Category.MIND,
                StoneTheme.MIND,
                "Clears the current target and navigation of selected ordinary mobs without disabling their AI.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker")
            )
        );
        definitions.add(
            node(
                "mind_scramble",
                "Mind scramble",
                UniversalLawEditorScreen.Category.MIND,
                StoneTheme.MIND,
                "Breaks ordinary mobs' aggression and applies Confusion and Weakness for a bounded duration.",
                choice("target", "Target", "selection", "selection", "actor", "subject", "attacker"),
                integer("duration_ticks", "Duration ticks", 20, 1200, 160),
                integer("amplifier", "Amplifier", 0, 4, 0)
            )
        );
        definitions.add(
            node(
                "law_rule_gravity",
                "Rewrite gravity",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Multiplies gravity for the world or matching entities while the law is active.",
                decimal("multiplier", "Gravity multiplier", -64.0, 64.0, 0.0),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        definitions.add(
            node(
                "law_rule_collision",
                "Rule: collision",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or removes entity collision for matching entities.",
                bool("enabled", "Collision enabled", false),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        definitions.add(
            node(
                "law_rule_fall_damage",
                "Rule: fall damage",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or removes fall damage for matching entities.",
                bool("enabled", "Fall damage", false),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        definitions.add(
            node(
                "law_rule_fluid_flow",
                "Rule: fluid flow",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or freezes fluid flow in the law scope.",
                bool("enabled", "Fluid flow", false)
            )
        );
        definitions.add(
            node(
                "law_rule_fire_spread",
                "Rule: fire spread",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or removes fire spreading in the law scope.",
                bool("enabled", "Fire spread", false)
            )
        );
        definitions.add(
            node(
                "law_rule_redstone",
                "Rule: redstone",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or freezes redstone updates in the law scope.",
                bool("enabled", "Redstone", false)
            )
        );
        definitions.add(
            node(
                "law_rule_entity_ai",
                "Rule: entity AI",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or removes AI processing for matching entities.",
                bool("enabled", "Entity AI", false),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        definitions.add(
            node(
                "law_rule_mob_griefing",
                "Rule: mob griefing",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Enables or removes mob block mutation in the law scope.",
                bool("enabled", "Mob griefing", false),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        definitions.add(
            node(
                "law_rule_explosion_blocks",
                "Rule: explosion blocks",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Controls whether explosions may rewrite blocks.",
                bool("enabled", "Explosion blocks", false)
            )
        );
        definitions.add(
            node(
                "law_rule_explosion_entities",
                "Rule: explosion entities",
                UniversalLawEditorScreen.Category.RULES,
                StoneTheme.INFINITY,
                "Controls whether explosions affect matching entities.",
                bool("enabled", "Explosion entities", false),
                optionalMatcher("matcher", "Optional matcher")
            )
        );
        return List.copyOf(definitions);
    }

    private static UniversalLawEditorScreen.NodeDefinition node(
        String path,
        String label,
        UniversalLawEditorScreen.Category category,
        StoneTheme theme,
        String description,
        UniversalLawEditorScreen.ParameterSpec... parameters
    ) {
        return new UniversalLawEditorScreen.NodeDefinition(
            "minefinity_gauntlet:" + path, label, category, theme, description, List.copyOf(Arrays.asList(parameters))
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec integer(String key, String label, int minimum, int maximum, int defaultValue) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key,
            label,
            UniversalLawEditorScreen.ParameterKind.INTEGER,
            minimum,
            maximum,
            String.valueOf(defaultValue),
            List.of(),
            "Allowed range: " + minimum + " to " + maximum + "."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec decimal(String key, String label, double minimum, double maximum, double defaultValue) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key,
            label,
            UniversalLawEditorScreen.ParameterKind.DECIMAL,
            minimum,
            maximum,
            String.valueOf(defaultValue),
            List.of(),
            "Allowed range: " + minimum + " to " + maximum + "."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec bool(String key, String label, boolean defaultValue) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key, label, UniversalLawEditorScreen.ParameterKind.BOOLEAN, 0.0, 1.0, String.valueOf(defaultValue), List.of(), "Toggle this option."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec choice(String key, String label, String defaultValue, String... options) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key,
            label,
            UniversalLawEditorScreen.ParameterKind.CHOICE,
            0.0,
            0.0,
            defaultValue,
            List.copyOf(Arrays.asList(options)),
            "Click to cycle the server-approved values."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec text(String key, String label, String defaultValue) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key, label, UniversalLawEditorScreen.ParameterKind.TEXT, 0.0, 256.0, defaultValue, List.of(), "Plain text only; maximum 256 characters."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec matcher(String key, String label, String defaultValue) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key,
            label,
            UniversalLawEditorScreen.ParameterKind.MATCHER,
            0.0,
            256.0,
            defaultValue,
            MATCHER_TYPES,
            "Choose a matcher type and enter its exact server-side value."
        );
    }

    private static UniversalLawEditorScreen.ParameterSpec optionalMatcher(String key, String label) {
        return new UniversalLawEditorScreen.ParameterSpec(
            key,
            label,
            UniversalLawEditorScreen.ParameterKind.MATCHER,
            0.0,
            256.0,
            "",
            MATCHER_TYPES,
            "Optional exact matcher. Leave absent to affect all entities; wildcards are not accepted."
        );
    }

    private static final class CanvasBounds {
        private static final UniversalLawEditorScreen.CanvasBounds EMPTY = new UniversalLawEditorScreen.CanvasBounds(0, 0, 0, 0);
        private final int left;
        private final int top;
        private final int right;
        private final int bottom;

        private CanvasBounds(int minX, int minY, int maxX, int maxY) {
            this.left = minX;
            this.top = minY;
            this.right = maxX;
            this.bottom = maxY;
        }

        private int width() {
            return Math.max(0, this.right - this.left);
        }

        private int height() {
            return Math.max(0, this.bottom - this.top);
        }
    }

    private record CanvasEntry(UniversalLawEditorScreen.FlatNode node, UniversalLawEditorScreen.NodeDefinition definition, int x, int y, int width, int height) {
        private int right() {
            return this.x + this.width;
        }

        private int bottom() {
            return this.y + this.height;
        }

        private boolean contains(double localX, double localY) {
            return localX >= this.x && localX < this.right() && localY >= this.y && localY < this.bottom();
        }
    }

    private record CanvasLink(int fromX, int fromY, int toX, int toY, int color) {
    }

    private enum Category {
        EVENTS("Events"),
        TARGETS("Targets"),
        CONDITIONS("Conditions"),
        FLOW("Flow"),
        SPACE("Space"),
        POWER("Power"),
        REALITY("Reality"),
        TIME("Time"),
        SOUL("Soul"),
        MIND("Mind"),
        RULES("World rules");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        private UniversalLawEditorScreen.Category next() {
            UniversalLawEditorScreen.Category[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    private static final class DragState {
        private final UniversalLawEditorScreen.FlatNode sourceNode;
        private final UniversalLawEditorScreen.NodeDefinition paletteDefinition;
        private final UniversalLawEditorScreen.NodeDefinition nodeDefinition;
        private final double startX;
        private final double startY;
        private double mouseX;
        private double mouseY;
        private boolean active;

        private DragState(
            UniversalLawEditorScreen.FlatNode sourceNode,
            UniversalLawEditorScreen.NodeDefinition paletteDefinition,
            UniversalLawEditorScreen.NodeDefinition nodeDefinition,
            double mouseX,
            double mouseY
        ) {
            this.sourceNode = sourceNode;
            this.paletteDefinition = paletteDefinition;
            this.nodeDefinition = nodeDefinition;
            this.startX = mouseX;
            this.startY = mouseY;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
        }

        private static UniversalLawEditorScreen.DragState palette(UniversalLawEditorScreen.NodeDefinition definition, double mouseX, double mouseY) {
            return new UniversalLawEditorScreen.DragState(null, definition, definition, mouseX, mouseY);
        }

        private static UniversalLawEditorScreen.DragState existing(
            UniversalLawEditorScreen.FlatNode node, UniversalLawEditorScreen.NodeDefinition definition, double mouseX, double mouseY
        ) {
            return new UniversalLawEditorScreen.DragState(node, null, definition, mouseX, mouseY);
        }

        private UniversalLawEditorScreen.NodeDefinition definition() {
            return this.nodeDefinition;
        }

        private void update(double mouseX, double mouseY) {
            this.mouseX = mouseX;
            this.mouseY = mouseY;
            if (!this.active) {
                double x = mouseX - this.startX;
                double y = mouseY - this.startY;
                this.active = x * x + y * y >= 16.0;
            }
        }
    }

    private enum DropKind {
        BEFORE("before"),
        AFTER("after"),
        THEN("Then"),
        ELSE_IF("Else If"),
        ELSE("Else"),
        ROOT_END("root");

        private final String label;

        DropKind(String label) {
            this.label = label;
        }
    }

    private static final class DropTarget {
        private final UniversalLawEditorScreen.DropKind kind;
        private final UniversalLawEditorScreen.FlatNode target;
        private final int x;
        private final int y;
        private final int width;
        private final boolean valid;

        private DropTarget(UniversalLawEditorScreen.DropKind kind, UniversalLawEditorScreen.FlatNode target, int x, int y, int width, boolean valid) {
            this.kind = kind;
            this.target = target;
            this.x = x;
            this.y = y;
            this.width = width;
            this.valid = valid;
        }

        private UniversalLawEditorScreen.DropTarget withValid(boolean value) {
            return new UniversalLawEditorScreen.DropTarget(this.kind, this.target, this.x, this.y, this.width, value);
        }
    }

    private enum FlatKind {
        TRIGGER,
        EXCEPTIONS,
        NODE,
        ELSE_IF;
    }

    private record FlatNode(
        String path,
        CompoundTag tag,
        ListTag parent,
        int index,
        int depth,
        boolean trigger,
        boolean otherwiseBranch,
        String ownerPath,
        UUID nodeId,
        UniversalLawEditorScreen.FlatKind kind,
        UUID ownerNodeId,
        CompoundTag branchTag,
        String branchLabel
    ) {
        private String type() {
            return this.kind == UniversalLawEditorScreen.FlatKind.EXCEPTIONS ? "minefinity_gauntlet:root_exceptions" : this.tag.getString("Type");
        }
    }

    private enum InsertMode {
        ROOT("root"),
        AFTER("after"),
        THEN("then"),
        ELSE_IF("else if"),
        ELSE("else");

        private final String label;

        InsertMode(String label) {
            this.label = label;
        }

        private UniversalLawEditorScreen.InsertMode next() {
            UniversalLawEditorScreen.InsertMode[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    private record LabelDraw(String text, int x, int y) {
    }

    private static final class LawRowButton extends AbstractButton {
        private final StoneTheme theme;
        private final boolean selected;
        private final String status;
        private final Runnable onPress;

        private LawRowButton(
            int x, int y, int width, int height, Component message, StoneTheme theme, boolean selected, String status, Runnable onPress, String tooltip
        ) {
            super(x, y, width, height, message);
            this.theme = theme;
            this.selected = selected;
            this.status = status;
            this.onPress = onPress;
            this.setTooltip(Tooltip.create(message.copy().append("\n").append(tooltip)));
        }

        @Override
        public void onPress() {
            this.onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            GauntletGuiRenderer.drawRow(
                graphics, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.theme, this.isHoveredOrFocused(), this.selected
            );
            Font font = Minecraft.getInstance().font;
            int statusWidth = this.status.isEmpty() ? 0 : font.width(this.status) + 5;
            String label = font.plainSubstrByWidth(this.getMessage().getString(), Math.max(8, this.width - 8 - statusWidth));
            graphics.drawString(font, label, this.getX() + 4, this.getY() + 4, this.selected ? -1 : -3090720, false);
            if (!this.status.isEmpty()) {
                graphics.drawString(
                    font,
                    this.status,
                    this.getX() + this.width - font.width(this.status) - 3,
                    this.getY() + 4,
                    GauntletGuiRenderer.withAlpha(this.theme.primary(), 255),
                    false
                );
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private record NodeContextMenu(
        UUID nodeId,
        UniversalLawEditorScreen.PaneRect bounds,
        UniversalLawEditorScreen.PaneRect removeOnly,
        UniversalLawEditorScreen.PaneRect removeSubtree,
        boolean elseIf
    ) {
    }

    private record NodeDefinition(
        String id,
        String label,
        UniversalLawEditorScreen.Category category,
        StoneTheme theme,
        String description,
        List<UniversalLawEditorScreen.ParameterSpec> parameters
    ) {
    }

    private record PaletteHit(UniversalLawEditorScreen.PaneRect bounds, UniversalLawEditorScreen.NodeDefinition definition) {
    }

    private record PanRange(double minimum, double maximum) {
        private double span() {
            return Math.max(0.0, this.maximum - this.minimum);
        }
    }

    private enum Pane {
        PALETTE("Palette"),
        PROCEDURE("Procedure"),
        INSPECTOR("Inspector");

        private final String label;

        Pane(String label) {
            this.label = label;
        }

        private UniversalLawEditorScreen.Pane next() {
            UniversalLawEditorScreen.Pane[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    private record PaneRect(int x, int y, int width, int height) {
        private static final UniversalLawEditorScreen.PaneRect EMPTY = new UniversalLawEditorScreen.PaneRect(0, 0, 0, 0);

        private int right() {
            return this.x + this.width;
        }

        private int bottom() {
            return this.y + this.height;
        }

        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.right() && mouseY >= this.y && mouseY < this.bottom();
        }
    }

    private enum ParameterKind {
        INTEGER,
        DECIMAL,
        BOOLEAN,
        CHOICE,
        TEXT,
        MATCHER;
    }

    private record ParameterSpec(
        String key,
        String label,
        UniversalLawEditorScreen.ParameterKind kind,
        double minimum,
        double maximum,
        String defaultValue,
        List<String> options,
        String help
    ) {
    }

    private record ProcedureHit(UniversalLawEditorScreen.PaneRect bounds, UUID nodeId) {
    }
}
