package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.beam.BeamAbility;
import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.minecraft.world.entity.Entity;

public class So2VampiricBeamUseProcedure {
    public static void execute(Entity entity) {
        BeamAbility.start(entity, BeamAbilityType.SOUL);
    }
}
