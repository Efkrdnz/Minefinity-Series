package net.efkrdnz.minefinityironman.client.gui.weapon;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.efkrdnz.minefinity.api.client.MinefinityKeyMappings;
import net.efkrdnz.minefinityironman.client.suit.IronManClientState;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponLoadoutActionPayload;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class WeaponAbilityScreen extends Screen {
    private static final int ABILITY_ROW_HEIGHT = 34;
    private static final int ABILITY_ROW_GAP = 3;
    private static final int PENDING_TIMEOUT_TICKS = 40;
    private int left;
    private int top;
    private int panelHeight;
    private int quickSectionY;
    private int pendingSlot;
    private WeaponGroup displayedGroup;
    private int stateFingerprint;
    private SuitWeaponAbility pendingLeft;
    private SuitWeaponAbility pendingRight;
    private int pendingLeftTicks;
    private int pendingRightTicks;
    private int pendingAssignedSlot;
    private SuitWeaponAbility pendingSlotAbility;
    private WeaponTrigger pendingSlotTrigger;
    private int pendingSlotTicks;

    public WeaponAbilityScreen() {
        super(Component.literal("Dual-Arm Loadout"));
        SuitStatePayload state = IronManClientState.localState();
        this.displayedGroup = state == null ? WeaponGroup.ENERGY : state.weaponGroup();
    }

    @Override
    protected void init() {
        this.updateLayout();
        this.rebuildWeaponWidgets();
        this.stateFingerprint = fingerprint();
    }

    private void rebuildWeaponWidgets() {
        this.clearWidgets();
        int innerLeft = this.left + 8;
        int innerRight = this.left + 286 - 8;
        List<SuitWeaponAbility> abilities = SuitWeaponAbility.forGroup(this.displayedGroup);
        int y = this.top + 55;

        for (SuitWeaponAbility ability : abilities) {
            this.addAbilityButton(innerRight - 67, y + 4, 31, ability, WeaponTrigger.LEFT);
            this.addAbilityButton(innerRight - 33, y + 4, 31, ability, WeaponTrigger.RIGHT);
            y += 37;
        }

        int innerWidth = innerRight - innerLeft;
        int slotWidth = (innerWidth - 15) / 6;

        for (int slot = 1; slot <= 6; slot++) {
            int quickSlot = slot;
            SuitWeaponAbility assigned = this.assignedAbility(slot);
            WeaponTrigger trigger = this.assignedTrigger(slot);
            Component detail = assigned == null
                ? Component.literal("EMPTY")
                : Component.literal(trigger == WeaponTrigger.LEFT ? "L " + abilityCode(assigned) : "R " + abilityCode(assigned));
            WeaponButton button = new WeaponButton(
                innerLeft + (slot - 1) * (slotWidth + 3),
                this.quickSectionY + 12,
                slotWidth,
                32,
                Component.literal(Integer.toString(slot)),
                detail,
                assigned == null ? -7563094 : assigned.group().color(),
                () -> this.pendingSlot == quickSlot,
                () -> this.pendingSlot = this.pendingSlot == quickSlot ? 0 : quickSlot
            );
            button.setTooltip(Tooltip.create(Component.literal(this.slotTooltip(slot))));
            this.addRenderableWidget(button);
        }
    }

    private void addAbilityButton(int x, int y, int width, SuitWeaponAbility ability, WeaponTrigger trigger) {
        WeaponButton button = new WeaponButton(
            x,
            y,
            width,
            26,
            Component.literal(trigger == WeaponTrigger.LEFT ? "L" : "R"),
            ability.group().color(),
            () -> this.displayedAbility(trigger) == ability,
            () -> this.chooseAbility(ability, trigger)
        );
        button.setTooltip(
            Tooltip.create(
                Component.literal(
                    trigger.displayName()
                        + " • "
                        + ability.displayName()
                        + "\n"
                        + ability.description()
                        + "\n\n"
                        + (
                            this.pendingSlot > 0
                                ? "Assign to quick slot " + this.pendingSlot + "."
                                : "Equip on the " + (trigger == WeaponTrigger.LEFT ? "left" : "right") + " firing channel."
                        )
                )
            )
        );
        this.addRenderableWidget(button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        WeaponGuiRenderer.renderBackground(graphics);
        WeaponGuiRenderer.renderPanel(
            graphics, this.font, this.left, this.top, 286, this.panelHeight, Component.literal(this.displayedGroup.displayName() + " Loadout")
        );
        SuitStatePayload state = state();
        String section = this.displayedGroup == WeaponGroup.ENERGY ? "V • beams channel | hand cannon charges for 1 second" : "V • click L or R to equip";
        WeaponGuiRenderer.drawSection(graphics, this.font, section, this.left + 8, this.top + 28);
        if (state != null) {
            String readiness = "L " + cooldownLabel(state, WeaponTrigger.LEFT) + " | R " + cooldownLabel(state, WeaponTrigger.RIGHT);
            WeaponGuiRenderer.drawStatusPill(
                graphics, this.font, readiness, this.left + 286 - 8, this.top + 25, state.weaponCooldownTicks() <= 0 ? -11147265 : -19635
            );
            WeaponGuiRenderer.drawLoadBar(graphics, this.font, this.left + 8, this.top + 48, 270, state.reactorLoad());
        }

        int abilityY = this.top + 55;

        for (SuitWeaponAbility ability : SuitWeaponAbility.forGroup(this.displayedGroup)) {
            int rowLeft = this.left + 8;
            int rowRight = this.left + 286 - 8;
            boolean equipped = this.displayedAbility(WeaponTrigger.LEFT) == ability || this.displayedAbility(WeaponTrigger.RIGHT) == ability;
            WeaponGuiRenderer.drawWell(graphics, rowLeft, abilityY, rowRight, abilityY + 34, ability.group().color());
            if (equipped) {
                graphics.fill(rowLeft + 1, abilityY + 1, rowLeft + 4, abilityY + 34 - 1, ability.group().color());
            }

            graphics.drawString(this.font, ability.displayName(), rowLeft + 9, abilityY + 7, -854534, false);
            String detail = ability.loadoutCostLabel() + " • " + ability.description();
            detail = this.font.plainSubstrByWidth(detail, Math.max(8, rowRight - rowLeft - 84));
            graphics.drawString(this.font, detail, rowLeft + 9, abilityY + 22, -7563094, false);
            abilityY += 37;
        }

        String hint = this.pendingSlot > 0
            ? "SLOT " + this.pendingSlot + " ARMED • click an ability's L or R channel"
            : "QUICK SLOTS 1-6 • click a slot, then choose L or R";
        WeaponGuiRenderer.drawSection(graphics, this.font, hint, this.left + 8, this.quickSectionY);
        if (state != null) {
            String leftAbility = "LEFT  " + this.displayedAbility(WeaponTrigger.LEFT).displayName();
            String rightAbility = "RIGHT  " + this.displayedAbility(WeaponTrigger.RIGHT).displayName();
            graphics.drawString(this.font, leftAbility, this.left + 8, this.quickSectionY + 54, -11147265, false);
            graphics.drawString(this.font, rightAbility, this.left + 286 - 8 - this.font.width(rightAbility), this.quickSectionY + 54, -19635, false);
        }

        WeaponGuiRenderer.renderWidgets(this, graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        if (this.minecraft.player != null && IronManWeaponAccess.canUse(this.minecraft.player)) {
            SuitStatePayload state = state();
            if (state != null && state.weaponGroup() != this.displayedGroup) {
                this.displayedGroup = state.weaponGroup();
                this.pendingLeft = null;
                this.pendingRight = null;
                this.clearPendingSlot();
                this.updateLayout();
                this.rebuildWeaponWidgets();
            }

            if (state != null) {
                if (this.pendingLeft == state.leftWeapon()) {
                    this.pendingLeft = null;
                    this.pendingLeftTicks = 0;
                } else if (this.pendingLeft != null && ++this.pendingLeftTicks > 40) {
                    this.pendingLeft = null;
                    this.pendingLeftTicks = 0;
                }

                if (this.pendingRight == state.rightWeapon()) {
                    this.pendingRight = null;
                    this.pendingRightTicks = 0;
                } else if (this.pendingRight != null && ++this.pendingRightTicks > 40) {
                    this.pendingRight = null;
                    this.pendingRightTicks = 0;
                }

                if (this.pendingSlotMatches(state)) {
                    this.clearPendingSlot();
                } else if (this.pendingAssignedSlot > 0 && ++this.pendingSlotTicks > 40) {
                    this.clearPendingSlot();
                    this.rebuildWeaponWidgets();
                }
            }

            int currentFingerprint = fingerprint();
            if (currentFingerprint != this.stateFingerprint) {
                this.stateFingerprint = currentFingerprint;
                this.rebuildWeaponWidgets();
            }
        } else {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (MinefinityKeyMappings.ABILITY_SELECTOR.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    private void chooseAbility(SuitWeaponAbility ability, WeaponTrigger trigger) {
        if (this.pendingSlot > 0) {
            this.pendingAssignedSlot = this.pendingSlot;
            this.pendingSlotAbility = ability;
            this.pendingSlotTrigger = trigger;
            this.pendingSlotTicks = 0;
            PacketDistributor.sendToServer(
                new WeaponLoadoutActionPayload(
                    WeaponLoadoutActionPayload.Action.ASSIGN_SLOT_TRIGGER, this.pendingSlot, WeaponLoadoutActionPayload.pack(ability, trigger)
                )
            );
            this.pendingSlot = 0;
            this.rebuildWeaponWidgets();
        } else {
            if (trigger == WeaponTrigger.LEFT) {
                this.pendingLeft = ability;
                this.pendingLeftTicks = 0;
            } else {
                this.pendingRight = ability;
                this.pendingRightTicks = 0;
            }

            PacketDistributor.sendToServer(new WeaponLoadoutActionPayload(WeaponLoadoutActionPayload.Action.ASSIGN_TRIGGER, ability.id(), trigger.id()));
        }
    }

    private String slotTooltip(int slot) {
        SuitWeaponAbility ability = this.assignedAbility(slot);
        if (ability == null) {
            return "Quick slot " + slot + "\nEmpty\n\nClick, then choose an ability's L or R channel.";
        }

        WeaponTrigger trigger = this.assignedTrigger(slot);
        return "Quick slot "
            + slot
            + "\n"
            + trigger.displayName()
            + " • "
            + ability.displayName()
            + "\n"
            + ability.description()
            + "\n\nClick to replace this assignment.";
    }

    private SuitWeaponAbility assignedAbility(int slot) {
        if (slot == this.pendingAssignedSlot && this.pendingSlotAbility != null) {
            return this.pendingSlotAbility;
        }

        SuitStatePayload state = state();
        return state != null && slot >= 1 && slot <= state.weaponQuickSlots().size()
            ? SuitWeaponAbility.find(state.weaponQuickSlots().get(slot - 1)).orElse(null)
            : null;
    }

    private WeaponTrigger assignedTrigger(int slot) {
        if (slot == this.pendingAssignedSlot && this.pendingSlotTrigger != null) {
            return this.pendingSlotTrigger;
        }

        SuitStatePayload state = state();
        return state != null && slot >= 1 && slot <= state.weaponQuickSlotTriggers().size()
            ? WeaponTrigger.byId(state.weaponQuickSlotTriggers().get(slot - 1))
            : WeaponTrigger.RIGHT;
    }

    private SuitWeaponAbility displayedAbility(WeaponTrigger trigger) {
        SuitStatePayload state = state();
        SuitWeaponAbility pending = trigger == WeaponTrigger.LEFT ? this.pendingLeft : this.pendingRight;
        if (pending != null) {
            return pending;
        } else {
            return state != null ? state.weapon(trigger) : SuitWeaponAbility.forGroup(this.displayedGroup).getFirst();
        }
    }

    private static String abilityCode(SuitWeaponAbility ability) {
        return switch (ability) {
            case REPULSOR_BLAST -> "REP";
            case UNIBEAM -> "UNI";
            case MICRO_MISSILE -> "MIC";
            case MISSILE_SALVO -> "SAL";
            case CONCUSSION_GRENADE -> "CON";
            case EMP_GRENADE -> "EMP";
            case POWER_PUNCH -> "PWR";
            case GROUND_SLAM -> "SLM";
            case HAND_CANNON -> "HCN";
        };
    }

    private void updateLayout() {
        int abilityCount = SuitWeaponAbility.forGroup(this.displayedGroup).size();
        int rowPitch = 37;
        this.panelHeight = 126 + abilityCount * rowPitch;
        this.left = (this.width - 286) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        this.quickSectionY = this.top + 59 + abilityCount * rowPitch;
    }

    private static SuitStatePayload state() {
        return IronManClientState.localState();
    }

    private static int fingerprint() {
        SuitStatePayload state = state();
        return state == null
            ? 0
            : Objects.hash(state.weaponGroup(), state.leftWeapon(), state.rightWeapon(), state.weaponQuickSlots(), state.weaponQuickSlotTriggers());
    }

    private boolean pendingSlotMatches(SuitStatePayload state) {
        if (this.pendingAssignedSlot >= 1 && this.pendingSlotAbility != null && this.pendingSlotTrigger != null) {
            int index = this.pendingAssignedSlot - 1;
            return index < state.weaponQuickSlots().size()
                && index < state.weaponQuickSlotTriggers().size()
                && state.weaponQuickSlots().get(index) == this.pendingSlotAbility.id()
                && WeaponTrigger.byId(state.weaponQuickSlotTriggers().get(index)) == this.pendingSlotTrigger;
        } else {
            return false;
        }
    }

    private void clearPendingSlot() {
        this.pendingAssignedSlot = 0;
        this.pendingSlotAbility = null;
        this.pendingSlotTrigger = null;
        this.pendingSlotTicks = 0;
    }

    private static String cooldownLabel(SuitStatePayload state, WeaponTrigger trigger) {
        int ticks = state.weaponCooldownTicks(trigger);
        return ticks <= 0 ? "READY" : String.format(Locale.ROOT, "%.1fs", ticks / 20.0F);
    }
}
