package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.beam.BeamAbility;
import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.minecraft.world.entity.Entity;

public class P3OnPlayerStoppedUsingProcedure {
    public static void execute(Entity entity) {
        BeamAbility.stop(entity, BeamAbilityType.POWER);
    }
}
