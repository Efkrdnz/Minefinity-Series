package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityTimeButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityTimeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityTimeScreen extends AbilitySelectionScreen<SelectAbilityTimeMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilityTimeScreen(SelectAbilityTimeMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.TIME,
            3,
            Component.literal("Time Stone"),
            catalogAbilities(StoneType.TIME, 7, 6),
            new int[]{0, 1, 2, 3, 4, 5},
            List.of(tab(0, 9), tab(1, 8), tab(2, 10), tab(3, -1), tab(4, 12), tab(5, 11))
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
        PacketDistributor.sendToServer(new SelectAbilityTimeButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilityTimeButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
