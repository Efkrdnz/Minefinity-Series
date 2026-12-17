package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class MainOverlayDisplayOverlayIngameProcedure {
    public static boolean execute(Entity entity) {
        return entity == null ? false : entity instanceof Player player && GauntletStones.canUseSelected(player);
    }
}
