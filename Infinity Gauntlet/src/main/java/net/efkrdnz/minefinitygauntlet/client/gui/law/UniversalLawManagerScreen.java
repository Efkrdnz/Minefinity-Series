package net.efkrdnz.minefinitygauntlet.client.gui.law;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.Button;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.GauntletGuiRenderer;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class UniversalLawManagerScreen extends Screen {
    private static final int SLOT_COUNT = 5;
    private static final int PANEL_WIDTH = 304;
    private static final int LIST_Y = 34;
    private static final int ROW_HEIGHT = 25;
    private static final int FOOTER_HEIGHT = 24;
    private static final int OPEN_WIDTH = 27;
    private static final int TOGGLE_WIDTH = 22;
    private static final int RUN_WIDTH = 25;
    private static final int CLONE_WIDTH = 28;
    private static final int DELETE_WIDTH = 16;
    private static final int EDITOR_MODE_WIDTH = 65;
    private static final int ACTION_GAP = 2;
    private static final int ACTIONS_WIDTH = 126;
    private final List<UniversalLawManagerScreen.LawSummary> laws = new ArrayList<>();
    private CompoundTag snapshot;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int visibleRows = 5;
    private int scrollOffset;
    private int deleteArmedSlot = -1;
    private int deleteArmTicks;
    private String status = "Loading laws...";
    private boolean requested;

    public UniversalLawManagerScreen() {
        this(UniversalLawClientState.managerSnapshot(), false);
    }

    public UniversalLawManagerScreen(CompoundTag snapshot) {
        this(snapshot, true);
    }

    private UniversalLawManagerScreen(CompoundTag snapshot, boolean authoritativeResponse) {
        super(Component.literal("Universal Laws"));
        this.snapshot = snapshot == null ? new CompoundTag() : snapshot.copy();
        this.requested = authoritativeResponse && this.snapshot.hasUUID("Session");
        this.readSnapshot(this.snapshot);
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(304, Math.max(176, this.width - 16));
        int availableHeight = Math.max(83, this.height - 12);
        this.visibleRows = Mth.clamp((availableHeight - 34 - 24) / 25, 1, 5);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, 5 - this.visibleRows);
        this.panelHeight = 34 + this.visibleRows * 25 + 24;
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        int left = this.panelLeft + 6;
        int right = this.panelLeft + this.panelWidth - 6;
        boolean hasEmptySlot = this.laws.stream().anyMatch(UniversalLawManagerScreen.LawSummary::empty);
        boolean externalEditor = UniversalLawExternalEditor.isExternalMode();
        this.addRenderableWidget(
            Button.builder(Component.literal(externalEditor ? "External" : "Internal"), button -> {
                    boolean external = UniversalLawExternalEditor.toggleMode();
                    this.status = external ? "External mode: New/Edit opens the secure browser studio." : "Internal mode: New/Edit opens the in-game canvas.";
                    this.clearWidgets();
                    this.init();
                })
                .bounds(right - 65, this.panelTop + 16, 65, 14)
                .tooltip(
                    Tooltip.create(
                        Component.literal(
                            "Choose where New/Edit opens. External uses a packaged browser studio on 127.0.0.1; Minecraft still validates and saves every law."
                        )
                    )
                )
                .build()
        );

        for (int row = 0; row < this.visibleRows; row++) {
            int slot = this.scrollOffset + row + 1;
            int selectedSlot = slot;
            UniversalLawManagerScreen.LawSummary law = this.lawAt(slot);
            int rowY = this.panelTop + 34 + row * 25;
            int actionsLeft = right - 126;
            boolean editable = law.empty() || law.canEdit();
            String readOnly = "This slot belongs to another player and is read-only.";
            String editorName = externalEditor ? "external browser studio" : "in-game structured editor";
            String openTooltip = editable
                ? (law.empty() ? "Create a server-owned law in the " + editorName + "." : "Open this law in the " + editorName + ".\n" + law.summaryTooltip())
                : readOnly + (law.empty() ? "" : "\n" + law.summaryTooltip());
            Button open = Button.builder(Component.literal(law.empty() ? "New" : "Edit"), button -> this.openSlot(selectedSlot))
                .bounds(actionsLeft, rowY + 4, 27, 16)
                .tooltip(Tooltip.create(Component.literal(openTooltip)))
                .build();
            open.active = editable;
            this.addRenderableWidget(open);
            Button toggle = Button.builder(Component.literal(law.enabled() ? "On" : "Off"), button -> this.toggleSlot(selectedSlot))
                .bounds(actionsLeft + 27 + 2, rowY + 4, 22, 16)
                .tooltip(Tooltip.create(Component.literal(editable ? "Enable or disable this persisted law immediately." : readOnly)))
                .build();
            toggle.active = !law.empty() && editable;
            this.addRenderableWidget(toggle);
            Button run = Button.builder(Component.literal("Run"), button -> this.runSlot(selectedSlot))
                .bounds(actionsLeft + 27 + 22 + 4, rowY + 4, 25, 16)
                .tooltip(
                    Tooltip.create(
                        Component.literal(
                            !editable
                                ? readOnly
                                : (
                                    law.manual()
                                        ? "Invoke this Manual law now. Execution remains authoritative on the server."
                                        : "Run is available only when the law trigger is Manual."
                                )
                        )
                    )
                )
                .build();
            run.active = !law.empty() && law.manual() && editable;
            this.addRenderableWidget(run);
            Button clone = Button.builder(Component.literal("Copy"), button -> this.cloneSlot(selectedSlot))
                .bounds(actionsLeft + 27 + 22 + 25 + 6, rowY + 4, 28, 16)
                .tooltip(
                    Tooltip.create(
                        Component.literal(
                            !editable
                                ? readOnly
                                : (
                                    !hasEmptySlot
                                        ? "All five slots are occupied."
                                        : "Clone this definition into the first empty slot; the clone starts disabled."
                                )
                        )
                    )
                )
                .build();
            clone.active = !law.empty() && editable && hasEmptySlot;
            this.addRenderableWidget(clone);
            Button delete = Button.builder(Component.literal("X"), button -> this.deleteSlot(selectedSlot))
                .bounds(right - 16, rowY + 4, 16, 16)
                .tooltip(Tooltip.create(Component.literal(editable ? "Delete this law after a second confirmation click." : readOnly)))
                .build();
            delete.active = !law.empty() && editable;
            this.addRenderableWidget(delete);
        }

        this.addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> {
            this.status = "Refreshing...";
            UniversalLawNetwork.requestList();
        }).bounds(right - 49, this.panelTop + this.panelHeight - 19, 49, 14).build());
        if (!this.requested) {
            this.requested = true;
            UniversalLawNetwork.requestList();
        }
    }

    @Override
    public void tick() {
        if (!GauntletAccess.isHoldingGauntlet(this.minecraft.player) && !GauntletAccess.isHoldingLawTestItem(this.minecraft.player)) {
            this.onClose();
        } else {
            if (this.deleteArmTicks > 0 && --this.deleteArmTicks == 0) {
                this.deleteArmedSlot = -1;
                this.status = this.summaryStatus();
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GauntletGuiRenderer.renderUnblurredBackground(graphics);
        GauntletGuiRenderer.renderPanel(
            graphics, this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight, StoneTheme.INFINITY, Component.literal("Universal Laws")
        );
        int left = this.panelLeft + 6;
        int right = this.panelLeft + this.panelWidth - 6;
        String header = this.panelWidth < 250 ? "Five law slots" : "Five server-owned rule slots";
        graphics.drawString(this.font, this.font.plainSubstrByWidth(header, Math.max(20, right - left - 65 - 5)), left, this.panelTop + 18, -7432277, false);
        int listTop = this.panelTop + 34;
        int listBottom = listTop + this.visibleRows * 25;
        GauntletGuiRenderer.drawWell(graphics, left - 1, listTop - 1, right + 1, listBottom, StoneTheme.INFINITY);

        for (int row = 0; row < this.visibleRows; row++) {
            int slot = this.scrollOffset + row + 1;
            UniversalLawManagerScreen.LawSummary law = this.lawAt(slot);
            int rowY = listTop + row * 25;
            boolean armed = this.deleteArmedSlot == slot;
            GauntletGuiRenderer.drawRow(graphics, left, rowY, right, rowY + 25 - 1, StoneTheme.INFINITY, false, law.enabled());
            int actionStart = right - 126;
            String slotLabel = String.valueOf(slot);
            graphics.drawString(this.font, slotLabel, left + 4, rowY + 4, armed ? -39824 : -1, false);
            String lawName = law.empty() ? "Empty slot" : law.name();
            int nameWidth = Math.max(0, actionStart - left - 20);
            graphics.drawString(this.font, this.font.plainSubstrByWidth(lawName, nameWidth), left + 17, rowY + 4, law.empty() ? -9866878 : -1841168, false);
            String detail = law.empty() ? "" : triggerLabel(law.triggerType()) + law.badgeText() + (law.canEdit() ? "" : " [read-only]");
            graphics.drawString(this.font, this.font.plainSubstrByWidth(detail, nameWidth), left + 17, rowY + 14, law.enabled() ? -5662465 : -9932412, false);
        }

        GauntletGuiRenderer.drawScrollBar(graphics, right + 2, listTop, listBottom - 1, StoneTheme.INFINITY, 5, this.visibleRows, this.scrollOffset);
        String shownStatus = this.status != null && !this.status.isBlank() ? this.status : this.summaryStatus();
        graphics.drawString(
            this.font,
            this.font.plainSubstrByWidth(shownStatus, this.panelWidth - 70),
            left,
            this.panelTop + this.panelHeight - 16,
            this.deleteArmedSlot >= 0 ? -34172 : -8550504,
            false
        );
        GauntletGuiRenderer.renderWidgets(this, graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int listTop = this.panelTop + 34;
        int listBottom = listTop + this.visibleRows * 25;
        if (!(mouseX < this.panelLeft) && !(mouseX >= this.panelLeft + this.panelWidth) && !(mouseY < listTop) && !(mouseY >= listBottom)) {
            int next = Mth.clamp(this.scrollOffset - (int)Math.signum(scrollY), 0, 5 - this.visibleRows);
            if (next == this.scrollOffset) {
                return true;
            }

            this.scrollOffset = next;
            this.clearWidgets();
            this.init();
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
    }

    void applySnapshot(CompoundTag data) {
        this.snapshot = data.copy();
        this.readSnapshot(this.snapshot);
        this.deleteArmedSlot = -1;
        this.deleteArmTicks = 0;
        this.status = this.summaryStatus();
        if (this.minecraft != null) {
            this.clearWidgets();
            this.init();
        }
    }

    void applyError(CompoundTag data) {
        this.status = messageFrom(data, "The server rejected that law operation.");
    }

    void applyDryRun(CompoundTag data) {
        String message = messageFrom(data, "Manual law invocation completed.");
        if (data.contains("MatchedTargets", 99) || data.contains("PlannedActions", 99)) {
            message = message + "  •  " + data.getInt("MatchedTargets") + " targets, " + data.getInt("PlannedActions") + " actions";
        }

        this.status = message;
    }

    private void readSnapshot(CompoundTag data) {
        this.laws.clear();
        ListTag list = data.contains("Laws", 9) ? data.getList("Laws", 10) : new ListTag();

        for (int index = 0; index < list.size(); index++) {
            CompoundTag tag = list.getCompound(index);
            int slot = Mth.clamp(tag.contains("Slot", 99) ? tag.getInt("Slot") : index + 1, 1, 5);
            String name = tag.getString("Name");
            boolean occupied = tag.contains("Occupied") ? tag.getBoolean("Occupied") : !name.isBlank();
            String trigger = tag.contains("Trigger", 10) ? tag.getCompound("Trigger").getString("Type") : tag.getString("TriggerType");
            boolean canEdit = !occupied || tag.contains("CanEdit") && tag.getBoolean("CanEdit");
            int nodeCount = tag.contains("NodeCount", 99) ? Math.max(0, tag.getInt("NodeCount")) : 0;
            int destructiveCount = tag.contains("DestructiveCount", 99) ? Math.max(0, tag.getInt("DestructiveCount")) : 0;
            int worldRuleCount = tag.contains("WorldRuleCount", 99) ? Math.max(0, tag.getInt("WorldRuleCount")) : 0;
            boolean hasExceptions = tag.getBoolean("HasExceptions");
            this.laws
                .add(
                    new UniversalLawManagerScreen.LawSummary(
                        slot,
                        occupied ? name : "",
                        occupied && tag.getBoolean("Enabled"),
                        tag.getString("Scope"),
                        trigger,
                        canEdit,
                        nodeCount,
                        destructiveCount,
                        worldRuleCount,
                        hasExceptions
                    )
                );
        }

        this.laws.sort(Comparator.comparingInt(UniversalLawManagerScreen.LawSummary::slot));
        if (data.contains("Message", 8)) {
            this.status = data.getString("Message");
        }
    }

    private UniversalLawManagerScreen.LawSummary lawAt(int slot) {
        return this.laws
            .stream()
            .filter(law -> law.slot() == slot)
            .findFirst()
            .orElse(new UniversalLawManagerScreen.LawSummary(slot, "", false, "personal", "", true, 0, 0, 0, false));
    }

    private void openSlot(int slot) {
        this.deleteArmedSlot = -1;
        this.status = "Opening slot " + slot + " in the " + (UniversalLawExternalEditor.isExternalMode() ? "external studio" : "in-game editor") + "...";
        UniversalLawNetwork.requestOpen(slot);
    }

    void externalEditorOpened(int slot) {
        this.status = "External studio opened for slot " + slot + ". Keep Minecraft running while editing.";
    }

    private void toggleSlot(int slot) {
        this.deleteArmedSlot = -1;
        this.status = "Updating slot " + slot + "...";
        UniversalLawNetwork.requestToggle(slot);
    }

    private void runSlot(int slot) {
        this.deleteArmedSlot = -1;
        this.status = "Invoking Manual law in slot " + slot + "...";
        UniversalLawNetwork.requestRunManual(slot);
    }

    private void cloneSlot(int slot) {
        this.deleteArmedSlot = -1;
        this.status = "Cloning slot " + slot + "...";
        UniversalLawNetwork.requestClone(slot);
    }

    private void deleteSlot(int slot) {
        if (this.deleteArmedSlot != slot) {
            this.deleteArmedSlot = slot;
            this.deleteArmTicks = 100;
            this.status = "Click X again within five seconds to delete slot " + slot + ".";
        } else {
            this.deleteArmedSlot = -1;
            this.deleteArmTicks = 0;
            this.status = "Deleting slot " + slot + "...";
            UniversalLawNetwork.requestDelete(slot);
        }
    }

    private String summaryStatus() {
        long active = this.laws.stream().filter(law -> !law.empty() && law.enabled()).count();
        long occupied = this.laws.stream().filter(law -> !law.empty()).count();
        return occupied + "/5 slots used  •  " + active + " active";
    }

    private static String triggerLabel(String id) {
        if (id != null && !id.isBlank()) {
            int separator = id.indexOf(58);
            String path = separator >= 0 ? id.substring(separator + 1) : id;
            String[] words = path.split("_");
            StringBuilder result = new StringBuilder();

            for (String word : words) {
                if (!result.isEmpty()) {
                    result.append(' ');
                }

                if (!word.isEmpty()) {
                    result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
                }
            }

            return result.toString();
        } else {
            return "No trigger";
        }
    }

    private static String messageFrom(CompoundTag data, String fallback) {
        String message = data.getString("Message");
        return message.isBlank() ? fallback : message;
    }

    private record LawSummary(
        int slot,
        String name,
        boolean enabled,
        String scope,
        String triggerType,
        boolean canEdit,
        int nodeCount,
        int destructiveCount,
        int worldRuleCount,
        boolean hasExceptions
    ) {
        private boolean empty() {
            return this.name == null || this.name.isBlank();
        }

        private boolean manual() {
            return this.triggerType != null && (this.triggerType.equals("manual") || this.triggerType.endsWith(":manual"));
        }

        private String badgeText() {
            StringBuilder badges = new StringBuilder();
            if (this.nodeCount > 0) {
                badges.append(" [N").append(this.nodeCount).append(']');
            }

            if (this.destructiveCount > 0) {
                badges.append(" [D").append(this.destructiveCount).append(']');
            }

            if (this.worldRuleCount > 0) {
                badges.append(" [R").append(this.worldRuleCount).append(']');
            }

            if (this.hasExceptions) {
                badges.append(" [EX]");
            }

            return badges.toString();
        }

        private String summaryTooltip() {
            return "Scope "
                + (this.scope != null && !this.scope.isBlank() ? this.scope : "personal")
                + "; "
                + this.nodeCount
                + " procedure nodes; "
                + this.destructiveCount
                + " destructive actions; "
                + this.worldRuleCount
                + " world rules; exceptions "
                + (this.hasExceptions ? "configured" : "not configured")
                + ".";
        }
    }
}
