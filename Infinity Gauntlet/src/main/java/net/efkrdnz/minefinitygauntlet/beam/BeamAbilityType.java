package net.efkrdnz.minefinitygauntlet.beam;

import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;

public enum BeamAbilityType {
    POWER(48.0, 0.42, 7, 3),
    SOUL(32.0, 0.75, 4, 4);

    private final double range;
    private final double hitRadius;
    private final int chargeTicks;
    private final int damageInterval;

    BeamAbilityType(double range, double hitRadius, int chargeTicks, int damageInterval) {
        this.range = range;
        this.hitRadius = hitRadius;
        this.chargeTicks = chargeTicks;
        this.damageInterval = damageInterval;
    }

    public double range() {
        return this.range;
    }

    public double hitRadius() {
        return this.hitRadius;
    }

    public int chargeTicks() {
        return this.chargeTicks;
    }

    public int damageInterval() {
        return this.damageInterval;
    }

    public boolean isActive(Entity entity) {
        MinefinityGauntletModVariables.PlayerVariables variables = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        return this == POWER ? variables.beamPower : variables.beamSoul;
    }

    public static boolean isAnyActive(Entity entity) {
        MinefinityGauntletModVariables.PlayerVariables variables = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        return variables.beamPower || variables.beamSoul;
    }
}
