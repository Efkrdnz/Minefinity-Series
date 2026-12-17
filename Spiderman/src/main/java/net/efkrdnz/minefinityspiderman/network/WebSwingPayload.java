package net.efkrdnz.minefinityspiderman.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebSwingPayload(WebSwingPayload.Action action) implements CustomPacketPayload {
    public static final Type<WebSwingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_swing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebSwingPayload> STREAM_CODEC = StreamCodec.of(WebSwingPayload::encode, WebSwingPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, WebSwingPayload payload) {
        buffer.writeByte(payload.action.ordinal());
    }

    private static WebSwingPayload decode(RegistryFriendlyByteBuf buffer) {
        int actionId = buffer.readUnsignedByte();
        if (actionId >= WebSwingPayload.Action.values().length) {
            throw new IllegalArgumentException("Invalid web-swing action: " + actionId);
        } else {
            return new WebSwingPayload(WebSwingPayload.Action.values()[actionId]);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        START,
        STOP,
        BURST;
    }
}
