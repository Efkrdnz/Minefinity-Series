package net.efkrdnz.minefinityironman.suit;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;

public enum SuitFunction {
    FLIGHT_TOGGLE(SuitSystem.FLIGHT, "Flight Power", 9, true),
    HOVER_MODE(SuitSystem.FLIGHT, "Hover Mode", 9, false),
    CRUISE_MODE(SuitSystem.FLIGHT, "Cruise Mode", 13, false),
    PRECISION_MODE(SuitSystem.FLIGHT, "Precision Mode", 9, false),
    EMERGENCY_BRAKE(SuitSystem.FLIGHT, "Emergency Brake", 9, false),
    SPEED_LIMIT(SuitSystem.FLIGHT, "Speed Limiter", 1, true),
    REPULSOR_LEAP(SuitSystem.MOBILITY, "Repulsor Leap", 9, false),
    AIR_DASH(SuitSystem.MOBILITY, "Air Dash", 13, false),
    SPRINT_ASSIST(SuitSystem.MOBILITY, "Sprint Assistance", 13, false),
    WATER_PROPULSION(SuitSystem.MOBILITY, "Water Propulsion", 15, false),
    STABILIZER_RESET(SuitSystem.MOBILITY, "Stabilizer Reset", 1, false),
    BRACE_MODE(SuitSystem.DEFENSE, "Brace Mode", 13, false),
    AUTO_BRACE(SuitSystem.DEFENSE, "Automatic Brace", 5, false),
    FIRE_SUPPRESSION(SuitSystem.DEFENSE, "Fire Suppression", 1, false),
    IMPACT_DAMPENERS(SuitSystem.DEFENSE, "Impact Dampeners", 15, false),
    HELMET_VISION(SuitSystem.SENSORS, "Helmet Vision", 3, true),
    OPTICAL_ZOOM(SuitSystem.SENSORS, "Optical Zoom", 3, true),
    TARGET_LOCK(SuitSystem.SENSORS, "Target Lock", 3, false),
    TARGET_FILTER(SuitSystem.SENSORS, "Target Filter", 3, false),
    DIAGNOSTICS(SuitSystem.SENSORS, "Suit Diagnostics", 1, false),
    SPOTLIGHT(SuitSystem.UTILITY, "Spotlight", 3, true),
    TARGET_EXTINGUISH(SuitSystem.UTILITY, "Target Extinguish", 1, false),
    RESCUE_HOVER(SuitSystem.UTILITY, "Rescue Hover", 15, false),
    LOCATION_BEACON(SuitSystem.UTILITY, "Location Beacon", 3, false),
    HELMET_TOGGLE(SuitSystem.CONTROLS, "Open / Close Helmet", 3, true),
    AUTO_LANDING(SuitSystem.CONTROLS, "Automatic Landing", 9, true),
    AUTO_HOVER(SuitSystem.CONTROLS, "Automatic Hover", 9, true),
    HUD_MODE(SuitSystem.CONTROLS, "HUD Mode", 3, false),
    JARVIS_VOICE(SuitSystem.CONTROLS, "JARVIS Voice", 1, true),
    MULTI_TARGET_LOCK(SuitSystem.SENSORS, "Multi-Target Lock", 3, false),
    REPULSOR_BLAST(SuitSystem.WEAPONS, "Repulsor Blast", 1, false),
    UNIBEAM(SuitSystem.WEAPONS, "Unibeam", 1, false),
    MICRO_MISSILE(SuitSystem.WEAPONS, "Micro-Missile", 3, false),
    MISSILE_SALVO(SuitSystem.WEAPONS, "Homing Missile Salvo", 3, true),
    CLEAR_TARGETS(SuitSystem.WEAPONS, "Clear Target Locks", 3, false),
    NIGHT_VISION(SuitSystem.SENSORS, "Night Vision", 3, false),
    CONCUSSION_GRENADE(SuitSystem.WEAPONS, "Concussion Grenade", 1, false),
    EMP_GRENADE(SuitSystem.WEAPONS, "EMP Grenade", 3, false),
    POWER_PUNCH(SuitSystem.WEAPONS, "Power Punch", 15, false),
    GROUND_SLAM(SuitSystem.WEAPONS, "Ground Slam", 15, false),
    HAND_CANNON(SuitSystem.WEAPONS, "Arc Hand Cannon", 15, false);

    private static final List<SuitFunction> QUICK_CONTROLS = List.of(
        FLIGHT_TOGGLE, HELMET_TOGGLE, HELMET_VISION, OPTICAL_ZOOM, MISSILE_SALVO, SPEED_LIMIT, AUTO_LANDING, AUTO_HOVER, JARVIS_VOICE
    );
    private final SuitSystem system;
    private final String displayName;
    private final int requiredEquipment;
    private final boolean quickControl;

    SuitFunction(SuitSystem system, String displayName, int requiredEquipment, boolean quickControl) {
        this.system = system;
        this.displayName = displayName;
        this.requiredEquipment = requiredEquipment;
        this.quickControl = quickControl;
    }

    public SuitSystem system() {
        return this.system;
    }

    public String displayName() {
        return this.displayName;
    }

    public int requiredEquipment() {
        return this.requiredEquipment;
    }

    public boolean quickControl() {
        return this.quickControl;
    }

    public boolean availableTo(LivingEntity wearer) {
        return IronManSuitAccess.meets(wearer, this.requiredEquipment);
    }

    public static List<SuitFunction> quickControls() {
        return QUICK_CONTROLS;
    }

    public static SuitFunction byOrdinal(int ordinal) {
        SuitFunction[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }
}
