package net.efkrdnz.minefinityironman.network.weapon;

import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

@Deprecated(forRemoval = true)
public record WeaponTriggerPayload(WeaponTrigger trigger) implements CustomPacketPayload {
    public static final Type<WeaponTriggerPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "legacy_weapon_trigger_unregistered")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponTriggerPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeByte(payload.trigger.id()), buffer -> new WeaponTriggerPayload(WeaponTrigger.byId(buffer.readUnsignedByte()))
    );

    public WeaponTriggerPayload {
        trigger = trigger == null ? WeaponTrigger.RIGHT : trigger;
    }

    @Override
    public Type<WeaponTriggerPayload> type() {
        return TYPE;
    }
}
