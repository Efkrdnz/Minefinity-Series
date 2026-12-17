package net.efkrdnz.minefinitygauntlet.block.entity;

import net.efkrdnz.minefinitygauntlet.ability.stone.IllusionBlockRegistry;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class IllusionBlockEntity extends BlockEntity {
    public static final String MIMICKED_STATE = "MimickedState";
    public static final String REVERSED = "Reversed";
    private BlockState mimickedState = Blocks.STONE.defaultBlockState();
    private boolean reversed;

    public IllusionBlockEntity(BlockPos pos, BlockState state) {
        super(MinefinityGauntletModBlockEntities.ILLUSION_BLOCK.get(), pos, state);
    }

    public BlockState getMimickedState() {
        return this.mimickedState;
    }

    public boolean isReversed() {
        return this.reversed;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("MimickedState", 10)) {
            this.mimickedState = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("MimickedState"));
        }

        if (this.mimickedState.isAir()) {
            this.mimickedState = Blocks.STONE.defaultBlockState();
        }

        this.reversed = tag.getBoolean("Reversed");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("MimickedState", NbtUtils.writeBlockState(this.mimickedState));
        tag.putBoolean("Reversed", this.reversed);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            IllusionBlockRegistry.register(serverLevel, this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level instanceof ServerLevel serverLevel) {
            IllusionBlockRegistry.unregister(serverLevel, this.worldPosition);
        }

        super.setRemoved();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            this.loadCustomOnly(tag, registries);
        }
    }
}
