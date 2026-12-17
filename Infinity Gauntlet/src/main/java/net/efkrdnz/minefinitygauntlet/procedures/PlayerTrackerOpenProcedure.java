package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.PlayerTrackerGUI;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class PlayerTrackerOpenProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        if (entity != null) {
            if (world.isClientSide()) {
                if (Minecraft.getInstance().player != null
                    && Minecraft.getInstance().player.equals(entity)
                    && GauntletAccess.isHoldingGauntlet(Minecraft.getInstance().player)) {
                    PlayerTrackerGUI.openGUI();
                }
            }
        }
    }
}
