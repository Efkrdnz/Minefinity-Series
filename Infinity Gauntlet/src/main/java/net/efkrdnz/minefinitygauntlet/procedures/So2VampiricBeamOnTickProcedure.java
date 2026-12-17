package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.beam.BeamAbility;
import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class So2VampiricBeamOnTickProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        BeamAbility.tick(world, entity, BeamAbilityType.SOUL);
    }
}
