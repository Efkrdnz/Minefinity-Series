package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.ability.StoneAbility;
import net.efkrdnz.minefinitygauntlet.ability.StoneAbilityCatalog;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class ReturnPowerNameProcedure {
    public static String execute(Entity entity) {
        if (entity instanceof LivingEntity living && living.isHolding(MinefinityGauntletModItems.INFINITY_GAUNTLET.get())) {
            MinefinityGauntletModVariables.PlayerVariables variables = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            int stone = (int)Math.round(variables.SelectedStone);
            int power = (int)Math.round(variables.SelectedPower);
            return stone == 2 && power == 3 && entity.isShiftKeyDown()
                ? "Heal (Self)"
                : StoneAbilityCatalog.find(stone, power).map(StoneAbility::name).orElse("");
        } else {
            return "";
        }
    }
}
