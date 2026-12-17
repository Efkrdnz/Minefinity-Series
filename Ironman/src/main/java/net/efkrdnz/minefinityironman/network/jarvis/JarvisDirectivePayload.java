package net.efkrdnz.minefinityironman.network.jarvis;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record JarvisDirectivePayload(JarvisDirectivePayload.Kind kind, String spoken, String telemetry, String warning) implements CustomPacketPayload {
    public static final int MAX_TELEMETRY_LENGTH = 1000;
    public static final int MAX_WARNING_LENGTH = 500;
    public static final Type<JarvisDirectivePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "jarvis_directive"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JarvisDirectivePayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeVarInt(payload.kind.ordinal());
            buffer.writeUtf(payload.spoken, 175);
            buffer.writeUtf(payload.telemetry, 1000);
            buffer.writeUtf(payload.warning, 500);
        },
        buffer -> new JarvisDirectivePayload(
            JarvisDirectivePayload.Kind.byOrdinal(buffer.readVarInt()), buffer.readUtf(175), buffer.readUtf(1000), buffer.readUtf(500)
        )
    );

    public JarvisDirectivePayload {
        kind = kind == null ? JarvisDirectivePayload.Kind.DENIED : kind;
        spoken = spoken == null ? "" : spoken;
        telemetry = telemetry == null ? "" : telemetry;
        warning = warning == null ? "" : warning;
    }

    public static JarvisDirectivePayload speak(String spoken) {
        return new JarvisDirectivePayload(JarvisDirectivePayload.Kind.SPEAK, spoken, "", "");
    }

    public static JarvisDirectivePayload chat(String telemetry) {
        return new JarvisDirectivePayload(JarvisDirectivePayload.Kind.CHAT, "", telemetry, "");
    }

    public static JarvisDirectivePayload denied(String warning) {
        return new JarvisDirectivePayload(JarvisDirectivePayload.Kind.DENIED, "", "", warning);
    }

    @Override
    public Type<JarvisDirectivePayload> type() {
        return TYPE;
    }

    public enum Kind {
        SPEAK,
        CHAT,
        DENIED;

        static JarvisDirectivePayload.Kind byOrdinal(int ordinal) {
            JarvisDirectivePayload.Kind[] values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : DENIED;
        }
    }
}
