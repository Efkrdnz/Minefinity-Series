package net.efkrdnz.minefinitygauntlet.client.tooltip;

import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record StoneTooltipData(StoneType stone, int installedMask, boolean gauntlet) implements TooltipComponent {
}
