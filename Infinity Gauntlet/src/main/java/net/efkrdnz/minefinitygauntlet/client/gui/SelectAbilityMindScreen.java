package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityMindButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityMindMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityMindScreen extends AbilitySelectionScreen<SelectAbilityMindMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilityMindScreen(SelectAbilityMindMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.MIND,
            5,
            Component.literal("Mind Stone"),
            catalogAbilities(StoneType.MIND, 6),
            new int[]{0, 1, 2, 3, 4, 5},
            List.of(tab(0, 8), tab(1, 7), tab(2, 10), tab(3, 9), tab(4, 11), tab(5, -1))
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
        PacketDistributor.sendToServer(new SelectAbilityMindButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilityMindButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
