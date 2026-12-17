package net.efkrdnz.minefinityironman.network.weapon;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WeaponInputPayload(int sequence, byte heldMask) implements CustomPacketPayload {
    private static final int LEFT_MASK = 1;
    private static final int RIGHT_MASK = 2;
    public static final Type<WeaponInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "weapon_trigger"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponInputPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeInt(payload.sequence);
        buffer.writeByte(payload.heldMask);
    }, buffer -> new WeaponInputPayload(buffer.readInt(), buffer.readByte()));

    public WeaponInputPayload {
        heldMask = (byte)(heldMask & 3);
    }

    public static WeaponInputPayload of(int sequence, boolean leftHeld, boolean rightHeld) {
        return new WeaponInputPayload(sequence, (byte)((leftHeld ? 1 : 0) | (rightHeld ? 2 : 0)));
    }

    public boolean leftHeld() {
        return (this.heldMask & 1) != 0;
    }

    public boolean rightHeld() {
        return (this.heldMask & 2) != 0;
    }

    @Override
    public Type<WeaponInputPayload> type() {
        return TYPE;
    }
}
