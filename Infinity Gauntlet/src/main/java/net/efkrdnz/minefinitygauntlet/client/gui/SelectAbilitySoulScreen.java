package net.efkrdnz.minefinitygauntlet.client.gui;

import java.util.HashMap;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.selection.AbilitySelectionScreen;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilitySoulButtonMessage;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySoulMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilitySoulScreen extends AbilitySelectionScreen<SelectAbilitySoulMenu> {
    private final int x;
    private final int y;
    private final int z;

    public SelectAbilitySoulScreen(SelectAbilitySoulMenu menu, Inventory inventory, Component title) {
        super(
            menu,
            inventory,
            title,
            menu.entity,
            StoneTheme.SOUL,
            4,
            Component.literal("Soul Stone"),
            catalogAbilities(StoneType.SOUL, 6, 7, 8, 9, 10),
            new int[]{0, 1, 2, 3, 4, 5},
            List.of(tab(0, 12), tab(1, 11), tab(2, 15), tab(3, 13), tab(4, -1), tab(5, 14))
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
        PacketDistributor.sendToServer(new SelectAbilitySoulButtonMessage(actionId, this.x, this.y, this.z, state));
        SelectAbilitySoulButtonMessage.handleButtonAction(this.entity, actionId, this.x, this.y, this.z, state);
    }
}
