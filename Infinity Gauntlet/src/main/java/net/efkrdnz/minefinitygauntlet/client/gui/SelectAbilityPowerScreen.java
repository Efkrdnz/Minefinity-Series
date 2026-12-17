package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityPowerButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityPowerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityPowerScreen extends AbilitySelectionScreen<SelectAbilityPowerMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilityPowerScreen(SelectAbilityPowerMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.POWER,
            1,
            Component.literal("Power Stone"),
            catalogAbilities(StoneType.POWER, 0, 1, 2, 9),
            new int[]{3, 4, 5, 6, 7, 8},
            List.of(tab(0, 10), tab(1, -1), tab(2, 11), tab(3, 12), tab(4, 14), tab(5, 13))
        );
        this.x = menu.x;
        this.y = menu.y;
        this.z = menu.z;
    }

    public static HashMap<String, String> getEditBoxAndCheckBoxValues() {
        return new HashMap<>();
    }

    @Override
    protected void dispatchAction(int actionId) {
        HashMap<String, String> state = getEditBoxAndCheckBoxValues();
        PacketDistributor.sendToServer(new SelectAbilityPowerButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilityPowerButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
