package net.efkrdnz.minefinityspiderman.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SuitAbilityTogglePayload(ResourceLocation abilityId, boolean enabled) implements CustomPacketPayload {
    public static final Type<SuitAbilityTogglePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "suit_ability_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitAbilityTogglePayload> STREAM_CODEC = StreamCodec.of(
        SuitAbilityTogglePayload::encode, SuitAbilityTogglePayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, SuitAbilityTogglePayload payload) {
        buffer.writeResourceLocation(payload.abilityId);
        buffer.writeBoolean(payload.enabled);
    }

    private static SuitAbilityTogglePayload decode(RegistryFriendlyByteBuf buffer) {
        return new SuitAbilityTogglePayload(buffer.readResourceLocation(), buffer.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
