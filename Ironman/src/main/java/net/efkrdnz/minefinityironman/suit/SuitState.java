package net.efkrdnz.minefinityironman.suit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.efkrdnz.minefinityironman.suit.weapon.HandCannonChargeTracker;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class SuitState {
    static final String DATA_KEY = "MinefinityIronManSuit";
    public static final int MAX_LOCK_TARGETS = 8;
    private SuitSystem selectedSystem = SuitSystem.FLIGHT;
    private final EnumMap<SuitSystem, SuitFunction> selectedFunctions = new EnumMap<>(SuitSystem.class);
    private FlightMode flightMode = FlightMode.HOVER;
    private TargetFilter targetFilter = TargetFilter.HOSTILES;
    private boolean flightEnabled;
    private boolean autopilotActive;
    private boolean helmetClosed = true;
    private boolean helmetVision;
    private boolean nightVision;
    private boolean nightVisionEffectOwned;
    private boolean zoomEnabled;
    private int zoomStep = 1;
    private int speedStep = 2;
    private int hudMode = 2;
    private boolean sprintAssist;
    private boolean waterPropulsion;
    private boolean braceMode;
    private boolean autoBrace = true;
    private boolean impactDampeners = true;
    private boolean spotlight;
    private boolean rescueHover;
    private boolean autoLanding = true;
    private boolean autoHover = true;
    private boolean jarvisVoice = true;
    private float reactorLoad;
    private final List<Integer> lockedTargetIds = new ArrayList<>();
    private final List<Integer> lockCandidateIds = new ArrayList<>();
    private int lockProgressTicks;
    private boolean multiTargetLock;
    private String targetTypeFilter = "";
    private int leftWeaponCooldownTicks;
    private int rightWeaponCooldownTicks;
    private boolean leftWeaponHeld;
    private boolean rightWeaponHeld;
    private boolean leftWeaponPressed;
    private boolean rightWeaponPressed;
    private boolean leftWeaponReleased;
    private boolean rightWeaponReleased;
    private boolean leftBeamActive;
    private boolean rightBeamActive;
    private final HandCannonChargeTracker leftHandCannonCharge = new HandCannonChargeTracker();
    private final HandCannonChargeTracker rightHandCannonCharge = new HandCannonChargeTracker();
    private int weaponInputTimeoutTicks;
    private int weaponInputSequence;
    private boolean weaponInputSequenceInitialized;
    private WeaponGroup selectedWeaponGroup = WeaponGroup.ENERGY;
    private final EnumMap<WeaponGroup, SuitWeaponAbility> leftWeapons = new EnumMap<>(WeaponGroup.class);
    private final EnumMap<WeaponGroup, SuitWeaponAbility> rightWeapons = new EnumMap<>(WeaponGroup.class);
    private final int[] weaponQuickSlots = new int[]{
        SuitWeaponAbility.REPULSOR_BLAST.id(),
        SuitWeaponAbility.UNIBEAM.id(),
        SuitWeaponAbility.MICRO_MISSILE.id(),
        SuitWeaponAbility.MISSILE_SALVO.id(),
        SuitWeaponAbility.CONCUSSION_GRENADE.id(),
        SuitWeaponAbility.POWER_PUNCH.id()
    };
    private final int[] weaponQuickSlotTriggers = new int[]{
        WeaponTrigger.RIGHT.id(),
        WeaponTrigger.LEFT.id(),
        WeaponTrigger.RIGHT.id(),
        WeaponTrigger.LEFT.id(),
        WeaponTrigger.RIGHT.id(),
        WeaponTrigger.RIGHT.id()
    };
    private int beaconX;
    private int beaconY;
    private int beaconZ;
    private boolean beaconActive;
    private ResourceKey<Level> beaconDimension;
    private byte forwardInput;
    private byte strafeInput;
    private byte verticalInput;
    private boolean boostInput;
    private boolean landingAssistActive;
    private int emergencyDescentTicks;
    private boolean suitChangedNoGravity;
    private boolean previousNoGravity;
    private boolean fullSuitEquippedLastTick;
    private boolean dirty = true;

    public SuitState() {
        for (SuitSystem system : SuitSystem.values()) {
            this.selectedFunctions.put(system, system.functions().getFirst());
        }

        for (WeaponGroup group : WeaponGroup.values()) {
            SuitWeaponAbility defaultAbility = SuitWeaponAbility.forGroup(group).getFirst();
            this.leftWeapons.put(group, defaultAbility);
            this.rightWeapons.put(group, defaultAbility);
        }
    }

    public SuitSystem selectedSystem() {
        return this.selectedSystem;
    }

    public void selectSystem(SuitSystem system) {
        this.selectedSystem = system;
        this.dirty = true;
    }

    public SuitFunction selectedFunction() {
        return this.selectedFunctions.get(this.selectedSystem);
    }

    public SuitFunction selectedFunction(SuitSystem system) {
        return this.selectedFunctions.get(system);
    }

    public void selectFunction(SuitFunction function) {
        this.selectedFunctions.put(function.system(), function);
        this.selectedSystem = function.system();
        this.dirty = true;
    }

    public FlightMode flightMode() {
        return this.flightMode;
    }

    public void setFlightMode(FlightMode flightMode) {
        this.flightMode = flightMode;
        this.dirty = true;
    }

    public TargetFilter targetFilter() {
        return this.targetFilter;
    }

    public void setTargetFilter(TargetFilter targetFilter) {
        this.targetFilter = targetFilter;
        this.dirty = true;
    }

    public boolean flightEnabled() {
        return this.flightEnabled;
    }

    public void setFlightEnabled(boolean value) {
        this.flightEnabled = value;
        this.dirty = true;
    }

    public boolean autopilotActive() {
        return this.autopilotActive;
    }

    public void setAutopilotActive(boolean value) {
        this.autopilotActive = value;
        this.dirty = true;
    }

    public boolean helmetClosed() {
        return this.helmetClosed;
    }

    public void setHelmetClosed(boolean value) {
        this.helmetClosed = value;
        if (!value) {
            this.helmetVision = false;
            this.nightVision = false;
            this.zoomEnabled = false;
            this.clearLock();
        }

        this.dirty = true;
    }

    public boolean helmetVision() {
        return this.helmetVision;
    }

    public void setHelmetVision(boolean value) {
        this.helmetVision = value;
        this.dirty = true;
    }

    public boolean nightVision() {
        return this.nightVision;
    }

    public void setNightVision(boolean value) {
        this.nightVision = value;
        this.dirty = true;
    }

    public void toggleNightVision() {
        this.setNightVision(!this.nightVision);
    }

    boolean nightVisionEffectOwned() {
        return this.nightVisionEffectOwned;
    }

    void setNightVisionEffectOwned(boolean value) {
        this.nightVisionEffectOwned = value;
    }

    public boolean zoomEnabled() {
        return this.zoomEnabled;
    }

    public void setZoomEnabled(boolean value) {
        this.zoomEnabled = value;
        this.dirty = true;
    }

    public int zoomStep() {
        return this.zoomStep;
    }

    public void changeZoomStep(int delta) {
        this.zoomStep = Math.clamp(this.zoomStep + delta, 1, 3);
        this.dirty = true;
    }

    public int speedStep() {
        return this.speedStep;
    }

    public void cycleSpeedStep() {
        this.speedStep = (this.speedStep + 1) % 4;
        this.dirty = true;
    }

    public int hudMode() {
        return this.hudMode;
    }

    public void cycleHudMode() {
        this.hudMode = (this.hudMode + 1) % 3;
        this.dirty = true;
    }

    public boolean sprintAssist() {
        return this.sprintAssist;
    }

    public void toggleSprintAssist() {
        this.sprintAssist = !this.sprintAssist;
        this.dirty = true;
    }

    public boolean waterPropulsion() {
        return this.waterPropulsion;
    }

    public void toggleWaterPropulsion() {
        this.waterPropulsion = !this.waterPropulsion;
        this.dirty = true;
    }

    public boolean braceMode() {
        return this.braceMode;
    }

    public void toggleBraceMode() {
        this.braceMode = !this.braceMode;
        this.dirty = true;
    }

    public void setBraceMode(boolean value) {
        this.braceMode = value;
        this.dirty = true;
    }

    public boolean autoBrace() {
        return this.autoBrace;
    }

    public void toggleAutoBrace() {
        this.autoBrace = !this.autoBrace;
        this.dirty = true;
    }

    public void setAutoBrace(boolean value) {
        this.autoBrace = value;
        this.dirty = true;
    }

    public boolean impactDampeners() {
        return this.impactDampeners;
    }

    public void toggleImpactDampeners() {
        this.impactDampeners = !this.impactDampeners;
        this.dirty = true;
    }

    public void setImpactDampeners(boolean value) {
        this.impactDampeners = value;
        this.dirty = true;
    }

    public boolean spotlight() {
        return this.spotlight;
    }

    public void toggleSpotlight() {
        this.spotlight = !this.spotlight;
        this.dirty = true;
    }

    public boolean rescueHover() {
        return this.rescueHover;
    }

    public void toggleRescueHover() {
        this.rescueHover = !this.rescueHover;
        this.dirty = true;
    }

    public boolean autoLanding() {
        return this.autoLanding;
    }

    public void toggleAutoLanding() {
        this.autoLanding = !this.autoLanding;
        this.dirty = true;
    }

    public boolean autoHover() {
        return this.autoHover;
    }

    public void toggleAutoHover() {
        this.autoHover = !this.autoHover;
        this.dirty = true;
    }

    public boolean jarvisVoice() {
        return this.jarvisVoice;
    }

    public void toggleJarvisVoice() {
        this.jarvisVoice = !this.jarvisVoice;
        this.dirty = true;
    }

    public float reactorLoad() {
        return this.reactorLoad;
    }

    public void addReactorLoad(float amount) {
        this.reactorLoad = Math.clamp(this.reactorLoad + amount, 0.0F, 100.0F);
        this.dirty = true;
    }

    public void addReactorLoadRuntime(float amount) {
        this.reactorLoad = Math.clamp(this.reactorLoad + amount, 0.0F, 100.0F);
    }

    public void dissipateReactorLoad(float amount) {
        this.reactorLoad = Math.max(0.0F, this.reactorLoad - amount);
    }

    public int lockedTargetId() {
        return this.lockedTargetIds.isEmpty() ? -1 : this.lockedTargetIds.getFirst();
    }

    public List<Integer> lockedTargetIds() {
        return List.copyOf(this.lockedTargetIds);
    }

    public void setLockedTargetId(int entityId) {
        this.setLockedTargetIds(entityId < 0 ? List.of() : List.of(entityId));
    }

    public void setLockedTargetIds(Collection<Integer> entityIds) {
        replaceIds(this.lockedTargetIds, entityIds);
        this.lockCandidateIds.clear();
        this.lockProgressTicks = 0;
        this.dirty = true;
    }

    public void setAcquiredTargets(Collection<Integer> entityIds, boolean multiTarget, String typeFilter) {
        replaceIds(this.lockedTargetIds, entityIds);
        this.lockCandidateIds.clear();
        this.lockProgressTicks = 0;
        this.multiTargetLock = multiTarget;
        this.targetTypeFilter = normalizeTypeFilter(typeFilter);
        this.dirty = true;
    }

    public int lockCandidateId() {
        return this.lockCandidateIds.isEmpty() ? -1 : this.lockCandidateIds.getFirst();
    }

    public List<Integer> lockCandidateIds() {
        return List.copyOf(this.lockCandidateIds);
    }

    public void setLockCandidateId(int entityId) {
        this.setLockCandidates(entityId < 0 ? List.of() : List.of(entityId), false, "");
    }

    public void setLockCandidates(Collection<Integer> entityIds, boolean multiTarget, String typeFilter) {
        replaceIds(this.lockCandidateIds, entityIds);
        this.lockProgressTicks = 0;
        this.multiTargetLock = multiTarget;
        this.targetTypeFilter = normalizeTypeFilter(typeFilter);
        this.dirty = true;
    }

    public void retainLockCandidates(Collection<Integer> entityIds) {
        List<Integer> retained = new ArrayList<>(this.lockCandidateIds);
        retained.retainAll(entityIds);
        if (!retained.equals(this.lockCandidateIds)) {
            this.lockCandidateIds.clear();
            this.lockCandidateIds.addAll(retained);
            this.dirty = true;
        }
    }

    public int lockProgressTicks() {
        return this.lockProgressTicks;
    }

    public void advanceLockProgress() {
        this.lockProgressTicks = Math.min(10, this.lockProgressTicks + 1);
        this.dirty = true;
    }

    public void completeLockCandidates() {
        replaceIds(this.lockedTargetIds, this.lockCandidateIds);
        this.lockCandidateIds.clear();
        this.lockProgressTicks = 0;
        this.dirty = true;
    }

    public void retainLockedTargets(Collection<Integer> entityIds) {
        List<Integer> retained = new ArrayList<>(this.lockedTargetIds);
        retained.retainAll(entityIds);
        if (!retained.equals(this.lockedTargetIds)) {
            this.lockedTargetIds.clear();
            this.lockedTargetIds.addAll(retained);
            this.dirty = true;
        }
    }

    public boolean multiTargetLock() {
        return this.multiTargetLock;
    }

    public String targetTypeFilter() {
        return this.targetTypeFilter;
    }

    public void clearLock() {
        this.lockedTargetIds.clear();
        this.lockCandidateIds.clear();
        this.lockProgressTicks = 0;
        this.multiTargetLock = false;
        this.targetTypeFilter = "";
        this.dirty = true;
    }

    public int weaponCooldownTicks() {
        return Math.max(this.leftWeaponCooldownTicks, this.rightWeaponCooldownTicks);
    }

    public int weaponCooldownTicks(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeaponCooldownTicks : this.rightWeaponCooldownTicks;
    }

    public void setWeaponCooldownTicks(int ticks) {
        int bounded = Math.clamp(ticks, 0, 1200);
        this.leftWeaponCooldownTicks = bounded;
        this.rightWeaponCooldownTicks = bounded;
        this.dirty = true;
    }

    public void setWeaponCooldownTicks(WeaponTrigger trigger, int ticks) {
        int bounded = Math.clamp(ticks, 0, 1200);
        if (trigger == WeaponTrigger.LEFT) {
            this.leftWeaponCooldownTicks = bounded;
        } else {
            this.rightWeaponCooldownTicks = bounded;
        }

        this.dirty = true;
    }

    public void tickWeaponCooldowns() {
        if (this.leftWeaponCooldownTicks > 0) {
            this.leftWeaponCooldownTicks--;
            if (this.leftWeaponCooldownTicks == 0) {
                this.dirty = true;
            }
        }

        if (this.rightWeaponCooldownTicks > 0) {
            this.rightWeaponCooldownTicks--;
            if (this.rightWeaponCooldownTicks == 0) {
                this.dirty = true;
            }
        }
    }

    public boolean weaponHeld(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftWeaponHeld : this.rightWeaponHeld;
    }

    public boolean anyWeaponHeld() {
        return this.leftWeaponHeld || this.rightWeaponHeld;
    }

    public boolean bothWeaponsHeld() {
        return this.leftWeaponHeld && this.rightWeaponHeld;
    }

    public boolean submitWeaponInput(int sequence, boolean leftHeld, boolean rightHeld) {
        if (this.weaponInputSequenceInitialized && sequence != this.weaponInputSequence && sequence - this.weaponInputSequence <= 0) {
            return false;
        }

        if (this.weaponInputSequenceInitialized && sequence == this.weaponInputSequence) {
            return false;
        }

        this.weaponInputSequence = sequence;
        this.weaponInputSequenceInitialized = true;
        this.updateWeaponInput(leftHeld, rightHeld);
        this.weaponInputTimeoutTicks = 25;
        return true;
    }

    public boolean consumeWeaponPressed(WeaponTrigger trigger) {
        boolean pressed = trigger == WeaponTrigger.LEFT ? this.leftWeaponPressed : this.rightWeaponPressed;
        if (trigger == WeaponTrigger.LEFT) {
            this.leftWeaponPressed = false;
        } else {
            this.rightWeaponPressed = false;
        }

        return pressed;
    }

    public boolean consumeWeaponReleased(WeaponTrigger trigger) {
        boolean released = trigger == WeaponTrigger.LEFT ? this.leftWeaponReleased : this.rightWeaponReleased;
        if (trigger == WeaponTrigger.LEFT) {
            this.leftWeaponReleased = false;
        } else {
            this.rightWeaponReleased = false;
        }

        return released;
    }

    public boolean beamActive(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftBeamActive : this.rightBeamActive;
    }

    public boolean anyBeamActive() {
        return this.leftBeamActive || this.rightBeamActive;
    }

    public void setBeamActive(WeaponTrigger trigger, boolean active) {
        if (trigger == WeaponTrigger.LEFT) {
            this.leftBeamActive = active;
        } else {
            this.rightBeamActive = active;
        }
    }

    public void tickWeaponInputTimeout() {
        if (this.weaponInputTimeoutTicks > 0) {
            this.weaponInputTimeoutTicks--;
        }

        if (this.weaponInputTimeoutTicks == 0 && this.anyWeaponHeld()) {
            this.updateWeaponInput(false, false);
        }
    }

    public void clearWeaponInput() {
        if (this.anyWeaponHeld() || this.anyBeamActive() || this.weaponChargeTicks(WeaponTrigger.LEFT) > 0 || this.weaponChargeTicks(WeaponTrigger.RIGHT) > 0) {
            this.dirty = true;
        }

        this.leftWeaponHeld = false;
        this.rightWeaponHeld = false;
        this.leftWeaponPressed = false;
        this.rightWeaponPressed = false;
        this.leftWeaponReleased = false;
        this.rightWeaponReleased = false;
        this.leftBeamActive = false;
        this.rightBeamActive = false;
        this.resetHandCannonCharge(WeaponTrigger.LEFT);
        this.resetHandCannonCharge(WeaponTrigger.RIGHT);
        this.weaponInputTimeoutTicks = 0;
    }

    public HandCannonChargeTracker.Step tickHandCannonCharge(WeaponTrigger trigger, boolean equipped, boolean held, boolean pressed, boolean ready) {
        return this.handCannonCharge(trigger).tick(equipped, held, pressed, ready);
    }

    public int weaponChargeTicks(WeaponTrigger trigger) {
        return this.handCannonCharge(trigger).chargeTicks();
    }

    public void resetHandCannonCharge(WeaponTrigger trigger) {
        this.handCannonCharge(trigger).reset();
    }

    private HandCannonChargeTracker handCannonCharge(WeaponTrigger trigger) {
        return trigger == WeaponTrigger.LEFT ? this.leftHandCannonCharge : this.rightHandCannonCharge;
    }

    private void updateWeaponInput(boolean leftHeld, boolean rightHeld) {
        if (leftHeld && !this.leftWeaponHeld) {
            this.leftWeaponPressed = true;
        }

        if (rightHeld && !this.rightWeaponHeld) {
            this.rightWeaponPressed = true;
        }

        if (!leftHeld && this.leftWeaponHeld) {
            this.leftWeaponReleased = true;
        }

        if (!rightHeld && this.rightWeaponHeld) {
            this.rightWeaponReleased = true;
        }

        if (this.leftWeaponHeld != leftHeld || this.rightWeaponHeld != rightHeld) {
            this.dirty = true;
        }

        this.leftWeaponHeld = leftHeld;
        this.rightWeaponHeld = rightHeld;
    }

    public WeaponGroup weaponGroup() {
        return this.selectedWeaponGroup;
    }

    public SuitWeaponAbility selectedWeapon() {
        return this.selectedWeapon(WeaponTrigger.RIGHT);
    }

    public SuitWeaponAbility selectedWeapon(WeaponGroup group) {
        return this.selectedWeapon(group, WeaponTrigger.RIGHT);
    }

    public SuitWeaponAbility selectedWeapon(WeaponTrigger trigger) {
        return this.selectedWeapon(this.selectedWeaponGroup, trigger);
    }

    public SuitWeaponAbility selectedWeapon(WeaponGroup group, WeaponTrigger trigger) {
        return (trigger == WeaponTrigger.LEFT ? this.leftWeapons : this.rightWeapons).get(group);
    }

    public void selectWeaponGroup(WeaponGroup group) {
        this.selectedWeaponGroup = group;
        this.resetHandCannonCharge(WeaponTrigger.LEFT);
        this.resetHandCannonCharge(WeaponTrigger.RIGHT);
        this.dirty = true;
    }

    public void selectWeapon(SuitWeaponAbility ability) {
        this.assignWeapon(WeaponTrigger.RIGHT, ability);
    }

    public void assignWeapon(WeaponTrigger trigger, SuitWeaponAbility ability) {
        (trigger == WeaponTrigger.LEFT ? this.leftWeapons : this.rightWeapons).put(ability.group(), ability);
        this.resetHandCannonCharge(trigger);
        this.selectedWeaponGroup = ability.group();
        this.dirty = true;
    }

    public List<Integer> weaponQuickSlots() {
        List<Integer> slots = new ArrayList<>(this.weaponQuickSlots.length);

        for (int abilityId : this.weaponQuickSlots) {
            slots.add(abilityId);
        }

        return List.copyOf(slots);
    }

    public List<Integer> weaponQuickSlotTriggers() {
        List<Integer> triggers = new ArrayList<>(this.weaponQuickSlotTriggers.length);

        for (int triggerId : this.weaponQuickSlotTriggers) {
            triggers.add(triggerId);
        }

        return List.copyOf(triggers);
    }

    public SuitWeaponAbility weaponQuickSlot(int slot) {
        return slot >= 1 && slot <= this.weaponQuickSlots.length ? SuitWeaponAbility.find(this.weaponQuickSlots[slot - 1]).orElse(null) : null;
    }

    public WeaponTrigger weaponQuickSlotTrigger(int slot) {
        return slot >= 1 && slot <= this.weaponQuickSlotTriggers.length ? WeaponTrigger.byId(this.weaponQuickSlotTriggers[slot - 1]) : WeaponTrigger.RIGHT;
    }

    public void assignWeaponQuickSlot(int slot, SuitWeaponAbility ability) {
        this.assignWeaponQuickSlot(slot, ability, WeaponTrigger.RIGHT);
    }

    public void assignWeaponQuickSlot(int slot, SuitWeaponAbility ability, WeaponTrigger trigger) {
        if (slot >= 1 && slot <= this.weaponQuickSlots.length) {
            this.weaponQuickSlots[slot - 1] = ability.id();
            this.weaponQuickSlotTriggers[slot - 1] = trigger.id();
            this.dirty = true;
        } else {
            throw new IllegalArgumentException("Weapon quick slot must be between 1 and 6");
        }
    }

    public boolean beaconActive() {
        return this.beaconActive;
    }

    public int beaconX() {
        return this.beaconX;
    }

    public int beaconY() {
        return this.beaconY;
    }

    public int beaconZ() {
        return this.beaconZ;
    }

    public boolean beaconIn(ResourceKey<Level> dimension) {
        return this.beaconActive && this.beaconDimension != null && this.beaconDimension.equals(dimension);
    }

    public void setBeacon(ResourceKey<Level> dimension, int x, int y, int z) {
        this.beaconDimension = Objects.requireNonNull(dimension, "dimension");
        this.beaconX = x;
        this.beaconY = y;
        this.beaconZ = z;
        this.beaconActive = true;
        this.dirty = true;
    }

    public void clearBeacon() {
        this.beaconActive = false;
        this.beaconDimension = null;
        this.dirty = true;
    }

    public byte forwardInput() {
        return this.forwardInput;
    }

    public byte strafeInput() {
        return this.strafeInput;
    }

    public byte verticalInput() {
        return this.verticalInput;
    }

    public boolean boostInput() {
        return this.boostInput;
    }

    public void setFlightInput(byte forward, byte strafe, byte vertical, boolean boost) {
        this.forwardInput = (byte)Math.clamp(forward, -1, 1);
        this.strafeInput = (byte)Math.clamp(strafe, -1, 1);
        this.verticalInput = (byte)Math.clamp(vertical, -1, 1);
        this.boostInput = boost;
    }

    public boolean landingAssistActive() {
        return this.landingAssistActive;
    }

    public void beginLandingAssist(int ticks) {
        this.landingAssistActive = true;
        this.emergencyDescentTicks = Math.max(this.emergencyDescentTicks, ticks);
        this.flightEnabled = false;
        this.dirty = true;
    }

    public int emergencyDescentTicks() {
        return this.emergencyDescentTicks;
    }

    public void tickEmergencyDescent() {
        if (this.emergencyDescentTicks > 0) {
            this.emergencyDescentTicks--;
        }
    }

    public void endLandingAssist() {
        this.landingAssistActive = false;
        this.emergencyDescentTicks = 0;
        this.dirty = true;
    }

    public boolean suitChangedNoGravity() {
        return this.suitChangedNoGravity;
    }

    public boolean previousNoGravity() {
        return this.previousNoGravity;
    }

    public void markNoGravityChanged(boolean previous) {
        this.suitChangedNoGravity = true;
        this.previousNoGravity = previous;
    }

    public void clearNoGravityChanged() {
        this.suitChangedNoGravity = false;
    }

    public boolean fullSuitEquippedLastTick() {
        return this.fullSuitEquippedLastTick;
    }

    public void setFullSuitEquippedLastTick(boolean value) {
        this.fullSuitEquippedLastTick = value;
    }

    public boolean dirty() {
        return this.dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void clearDirty() {
        this.dirty = false;
    }

    private static void replaceIds(List<Integer> destination, Collection<Integer> source) {
        destination.clear();
        if (source != null) {
            for (Integer entityId : source) {
                if (entityId != null && entityId >= 0 && !destination.contains(entityId)) {
                    destination.add(entityId);
                }

                if (destination.size() >= 8) {
                    break;
                }
            }
        }
    }

    private static String normalizeTypeFilter(String value) {
        if (value == null) {
            return "";
        }

        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.length() <= 64 ? normalized : normalized.substring(0, 64);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("System", this.selectedSystem.ordinal());

        for (SuitSystem system : SuitSystem.values()) {
            tag.putInt("Function" + system.name(), this.selectedFunctions.get(system).ordinal());
        }

        tag.putInt("FlightMode", this.flightMode.ordinal());
        tag.putInt("TargetFilter", this.targetFilter.ordinal());
        tag.putBoolean("HelmetClosed", this.helmetClosed);
        tag.putInt("ZoomStep", this.zoomStep);
        tag.putInt("SpeedStep", this.speedStep);
        tag.putInt("HudMode", this.hudMode);
        tag.putBoolean("SprintAssist", this.sprintAssist);
        tag.putBoolean("WaterPropulsion", this.waterPropulsion);
        tag.putBoolean("AutoBrace", this.autoBrace);
        tag.putBoolean("ImpactDampeners", this.impactDampeners);
        tag.putBoolean("AutoLanding", this.autoLanding);
        tag.putBoolean("AutoHover", this.autoHover);
        tag.putBoolean("JarvisVoice", this.jarvisVoice);
        tag.putInt("WeaponGroup", this.selectedWeaponGroup.id());

        for (WeaponGroup group : WeaponGroup.values()) {
            tag.putInt("WeaponAbility" + group.name(), this.rightWeapons.get(group).id());
            tag.putInt("WeaponAbilityLeft" + group.name(), this.leftWeapons.get(group).id());
        }

        tag.putIntArray("WeaponQuickSlots", this.weaponQuickSlots);
        tag.putIntArray("WeaponQuickSlotTriggers", this.weaponQuickSlotTriggers);
        return tag;
    }

    public static SuitState load(CompoundTag tag) {
        SuitState state = new SuitState();
        if (tag != null && !tag.isEmpty()) {
            state.selectedSystem = SuitSystem.byOrdinal(tag.getInt("System"));

            for (SuitSystem system : SuitSystem.values()) {
                SuitFunction function = SuitFunction.byOrdinal(tag.getInt("Function" + system.name()));
                if (function.system() == system) {
                    state.selectedFunctions.put(system, function);
                }
            }

            state.flightMode = FlightMode.byOrdinal(tag.getInt("FlightMode"));
            state.targetFilter = TargetFilter.byOrdinal(tag.getInt("TargetFilter"));
            state.helmetClosed = !tag.contains("HelmetClosed") || tag.getBoolean("HelmetClosed");
            state.zoomStep = tag.contains("ZoomStep") ? Math.clamp(tag.getInt("ZoomStep"), 1, 3) : 1;
            state.speedStep = tag.contains("SpeedStep") ? Math.clamp(tag.getInt("SpeedStep"), 0, 3) : 2;
            state.hudMode = tag.contains("HudMode") ? Math.clamp(tag.getInt("HudMode"), 0, 2) : 2;
            state.sprintAssist = tag.getBoolean("SprintAssist");
            state.waterPropulsion = tag.getBoolean("WaterPropulsion");
            state.autoBrace = !tag.contains("AutoBrace") || tag.getBoolean("AutoBrace");
            state.impactDampeners = !tag.contains("ImpactDampeners") || tag.getBoolean("ImpactDampeners");
            state.autoLanding = !tag.contains("AutoLanding") || tag.getBoolean("AutoLanding");
            state.autoHover = !tag.contains("AutoHover") || tag.getBoolean("AutoHover");
            state.jarvisVoice = !tag.contains("JarvisVoice") || tag.getBoolean("JarvisVoice");
            state.selectedWeaponGroup = WeaponGroup.byId(tag.getInt("WeaponGroup"));

            for (WeaponGroup group : WeaponGroup.values()) {
                SuitWeaponAbility right = SuitWeaponAbility.byId(tag.getInt("WeaponAbility" + group.name()));
                if (right.group() == group) {
                    state.rightWeapons.put(group, right);
                }

                String leftKey = "WeaponAbilityLeft" + group.name();
                if (tag.contains(leftKey)) {
                    SuitWeaponAbility left = SuitWeaponAbility.byId(tag.getInt(leftKey));
                    if (left.group() == group) {
                        state.leftWeapons.put(group, left);
                    }
                }
            }

            if (tag.contains("WeaponQuickSlots")) {
                int[] slots = tag.getIntArray("WeaponQuickSlots");

                for (int slot = 0; slot < Math.min(slots.length, state.weaponQuickSlots.length); slot++) {
                    state.weaponQuickSlots[slot] = SuitWeaponAbility.find(slots[slot]).isPresent() ? slots[slot] : 0;
                }

                if (!tag.contains("WeaponQuickSlotTriggers")) {
                    for (int slot = 0; slot < state.weaponQuickSlotTriggers.length; slot++) {
                        state.weaponQuickSlotTriggers[slot] = WeaponTrigger.RIGHT.id();
                    }
                }
            }

            if (tag.contains("WeaponQuickSlotTriggers")) {
                int[] triggers = tag.getIntArray("WeaponQuickSlotTriggers");

                for (int slot = 0; slot < Math.min(triggers.length, state.weaponQuickSlotTriggers.length); slot++) {
                    state.weaponQuickSlotTriggers[slot] = WeaponTrigger.byId(triggers[slot]).id();
                }
            }

            state.dirty = true;
            return state;
        } else {
            return state;
        }
    }
}
