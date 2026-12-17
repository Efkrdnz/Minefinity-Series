package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityRealityButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityRealityMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityRealityScreen extends AbilitySelectionScreen<SelectAbilityRealityMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilityRealityScreen(SelectAbilityRealityMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.REALITY,
            2,
            Component.literal("Reality Stone"),
            catalogAbilities(StoneType.REALITY, 6, 7, 8, 9),
            new int[]{0, 1, 2, 3, 4, 5},
            List.of(tab(0, 11), tab(1, 10), tab(2, -1), tab(3, 12), tab(4, 14), tab(5, 13))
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
        PacketDistributor.sendToServer(new SelectAbilityRealityButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilityRealityButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
