package net.efkrdnz.minefinitygauntlet.world.inventory;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.client.gui.SelectAbilityRealityScreen;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMenus;
import net.efkrdnz.minefinitygauntlet.network.SelectAbilityRealityButtonMessage;
import net.efkrdnz.minefinitygauntlet.procedures.SelectAbilityThisGUIIsClosedProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;

public class SelectAbilityRealityMenu extends AbstractContainerMenu implements Supplier<Map<Integer, Slot>> {
    public static final HashMap<String, Object> guistate = new HashMap<>();
    public final Level world;
    public final Player entity;
    public int x;
    public int y;
    public int z;
    private ContainerLevelAccess access = ContainerLevelAccess.NULL;
    private IItemHandler internal;
    private final Map<Integer, Slot> customSlots = new HashMap<>();
    private boolean bound = false;
    private Supplier<Boolean> boundItemMatcher = null;
    private Entity boundEntity = null;
    private BlockEntity boundBlockEntity = null;

    public SelectAbilityRealityMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
        super(MinefinityGauntletModMenus.SELECT_ABILITY_REALITY.get(), id);
        this.entity = inv.player;
        this.world = inv.player.level();
        this.internal = new ItemStackHandler(0);
        BlockPos pos = null;
        if (extraData != null) {
            pos = extraData.readBlockPos();
            this.x = pos.getX();
            this.y = pos.getY();
            this.z = pos.getZ();
            this.access = ContainerLevelAccess.create(this.world, pos);
        }

        SelectAbilityThisGUIIsClosedProcedure.execute(this.entity);
    }

    @Override
    public boolean stillValid(Player player) {
        if (!GauntletAccess.isHoldingGauntlet(player)) {
            return false;
        }

        if (!GauntletStones.canUseStone(player, 2)) {
            return false;
        }

        if (this.bound) {
            if (this.boundItemMatcher != null) {
                return this.boundItemMatcher.get();
            }

            if (this.boundBlockEntity != null) {
                return AbstractContainerMenu.stillValid(this.access, player, this.boundBlockEntity.getBlockState().getBlock());
            }

            if (this.boundEntity != null) {
                return this.boundEntity.isAlive();
            }
        }

        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player playerIn, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player playerIn) {
        super.removed(playerIn);
        this.removeAction();
    }

    private void removeAction() {
        if (this.world != null && this.world.isClientSide()) {
            PacketDistributor.sendToServer(
                new SelectAbilityRealityButtonMessage(-2, this.x, this.y, this.z, SelectAbilityRealityScreen.getEditBoxAndCheckBoxValues())
            );
            SelectAbilityRealityButtonMessage.handleButtonAction(
                this.entity, -2, this.x, this.y, this.z, SelectAbilityRealityScreen.getEditBoxAndCheckBoxValues()
            );
        }
    }

    public Map<Integer, Slot> get() {
        return this.customSlots;
    }
}
