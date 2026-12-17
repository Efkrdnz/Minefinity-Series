package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class SoulBarrierConProcedure {
    public static boolean execute(Entity entity) {
        return entity == null
            ? false
            : entity instanceof Player player
                && GauntletStones.hasCarriedStone(player, 4)
                && entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).soul_barrier
                && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON;
    }
}
