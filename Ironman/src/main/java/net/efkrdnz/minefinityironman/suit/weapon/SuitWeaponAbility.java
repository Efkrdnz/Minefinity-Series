package net.efkrdnz.minefinityironman.suit.weapon;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.efkrdnz.minefinityironman.suit.SuitFunction;

public enum SuitWeaponAbility {
    REPULSOR_BLAST(1, WeaponGroup.ENERGY, SuitFunction.REPULSOR_BLAST, "Repulsor Blast", "Focused palm channel with steady knockback."),
    UNIBEAM(2, WeaponGroup.ENERGY, SuitFunction.UNIBEAM, "Unibeam", "Dense high-output arm channel that pierces targets."),
    MICRO_MISSILE(3, WeaponGroup.ORDNANCE, SuitFunction.MICRO_MISSILE, "Micro-Missile", "Launches one homing missile at the primary target lock."),
    MISSILE_SALVO(4, WeaponGroup.ORDNANCE, SuitFunction.MISSILE_SALVO, "Missile Salvo", "Launches at every lock, or fires four unguided missiles."),
    CONCUSSION_GRENADE(
        5, WeaponGroup.GRENADES, SuitFunction.CONCUSSION_GRENADE, "Concussion Grenade", "Ballistic grenade with a powerful non-destructive shockwave."
    ),
    EMP_GRENADE(6, WeaponGroup.GRENADES, SuitFunction.EMP_GRENADE, "EMP Grenade", "Disrupts and weakens nearby enemies without damaging blocks."),
    POWER_PUNCH(7, WeaponGroup.MELEE, SuitFunction.POWER_PUNCH, "Power Punch", "Short-range powered strike with heavy knockback."),
    GROUND_SLAM(8, WeaponGroup.MELEE, SuitFunction.GROUND_SLAM, "Ground Slam", "Radial repulsor shockwave centered on the suit."),
    HAND_CANNON(9, WeaponGroup.ENERGY, SuitFunction.HAND_CANNON, "Arc Hand Cannon", "Charge for one second, then launch an explosive energy round.");

    private final int id;
    private final WeaponGroup group;
    private final SuitFunction function;
    private final String displayName;
    private final String description;

    SuitWeaponAbility(int id, WeaponGroup group, SuitFunction function, String displayName, String description) {
        this.id = id;
        this.group = group;
        this.function = function;
        this.displayName = displayName;
        this.description = description;
    }

    public int id() {
        return this.id;
    }

    public WeaponGroup group() {
        return this.group;
    }

    public SuitFunction function() {
        return this.function;
    }

    public String displayName() {
        return this.displayName;
    }

    public String description() {
        return this.description;
    }

    public float reactorCost() {
        return switch (this) {
            case REPULSOR_BLAST -> 8.0F;
            case UNIBEAM -> 30.0F;
            case MICRO_MISSILE -> 9.0F;
            case MISSILE_SALVO -> 28.0F;
            case CONCUSSION_GRENADE -> 11.0F;
            case EMP_GRENADE -> 16.0F;
            case POWER_PUNCH -> 6.0F;
            case GROUND_SLAM -> 22.0F;
            case HAND_CANNON -> 18.0F;
        };
    }

    public String loadoutCostLabel() {
        return switch (this) {
            case REPULSOR_BLAST -> "0.7 ARC/tick";
            case UNIBEAM -> "1.0 ARC/tick";
            case HAND_CANNON -> "18% ARC / charged shot";
            default -> Math.round(this.reactorCost()) + "% ARC";
        };
    }

    public int animationTicks() {
        return switch (this) {
            case REPULSOR_BLAST -> 8;
            case UNIBEAM -> 18;
            case MICRO_MISSILE -> 10;
            case MISSILE_SALVO -> 18;
            case CONCUSSION_GRENADE, EMP_GRENADE -> 13;
            case POWER_PUNCH -> 10;
            case GROUND_SLAM -> 20;
            case HAND_CANNON -> 16;
        };
    }

    public static List<SuitWeaponAbility> forGroup(WeaponGroup group) {
        return Arrays.stream(values()).filter(ability -> ability.group == group).toList();
    }

    public static Optional<SuitWeaponAbility> find(int id) {
        return Arrays.stream(values()).filter(ability -> ability.id == id).findFirst();
    }

    public static SuitWeaponAbility byId(int id) {
        return find(id).orElse(REPULSOR_BLAST);
    }
}
