package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilitySpaceButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySpaceMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilitySpaceScreen extends AbilitySelectionScreen<SelectAbilitySpaceMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilitySpaceScreen(SelectAbilitySpaceMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.SPACE,
            0,
            Component.literal("Space Stone"),
            catalogAbilities(StoneType.SPACE, 0, 1, 2, 3, 4, 11, 12, 13),
            new int[]{5, 6, 7, 8, 9, 10},
            List.of(tab(0, -1), tab(1, 14), tab(2, 15), tab(3, 16), tab(4, 18), tab(5, 17))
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
        PacketDistributor.sendToServer(new SelectAbilitySpaceButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilitySpaceButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
