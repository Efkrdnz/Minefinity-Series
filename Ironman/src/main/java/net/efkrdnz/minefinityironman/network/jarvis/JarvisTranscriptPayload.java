package net.efkrdnz.minefinityironman.network.jarvis;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record JarvisTranscriptPayload(String transcript) implements CustomPacketPayload {
    public static final Type<JarvisTranscriptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "jarvis_transcript"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JarvisTranscriptPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeUtf(payload.transcript, 700), buffer -> new JarvisTranscriptPayload(buffer.readUtf(700))
    );

    @Override
    public Type<JarvisTranscriptPayload> type() {
        return TYPE;
    }
}
