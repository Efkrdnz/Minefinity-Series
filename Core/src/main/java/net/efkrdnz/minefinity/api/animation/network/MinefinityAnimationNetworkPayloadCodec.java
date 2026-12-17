package net.efkrdnz.minefinity.api.animation.network;

import io.netty.handler.codec.DecoderException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

final class MinefinityAnimationNetworkPayloadCodec {
    private MinefinityAnimationNetworkPayloadCodec() {
    }

    static void writeClipJson(FriendlyByteBuf buffer, String clipJson) {
        byte[] encoded = requireClipJson(clipJson).getBytes(StandardCharsets.UTF_8);
        buffer.writeVarInt(encoded.length);
        buffer.writeBytes(encoded);
    }

    static String readClipJson(FriendlyByteBuf buffer) {
        int byteCount = buffer.readVarInt();
        if (byteCount >= 1 && byteCount <= 524288) {
            byte[] encoded = new byte[byteCount];
            buffer.readBytes(encoded);

            try {
                return requireClipJson(
                    StandardCharsets.UTF_8
                        .newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(encoded))
                        .toString()
                );
            } catch (CharacterCodingException exception) {
                throw new DecoderException("Minefinity animation JSON is not valid UTF-8", exception);
            }
        } else {
            throw new DecoderException("Minefinity animation JSON byte count must be between 1 and 524288");
        }
    }

    static String requireClipJson(String clipJson) {
        Objects.requireNonNull(clipJson, "clipJson");
        int byteCount = clipJson.getBytes(StandardCharsets.UTF_8).length;
        if (byteCount >= 1 && byteCount <= 524288) {
            return clipJson;
        } else {
            throw new IllegalArgumentException("Minefinity animation JSON byte count must be between 1 and 524288");
        }
    }

    static double requireSpeed(double speed) {
        if (Double.isFinite(speed) && !(speed < 0.05) && !(speed > 8.0)) {
            return speed;
        } else {
            throw new IllegalArgumentException("Animation speed must be between 0.05 and 8.0");
        }
    }

    static long requireInitialPlayhead(long initialPlayheadMicros) {
        if (initialPlayheadMicros >= 0L && initialPlayheadMicros <= 600000000L) {
            return initialPlayheadMicros;
        } else {
            throw new IllegalArgumentException("Initial animation playhead is outside the supported range");
        }
    }

    static UUID requirePlayerId(UUID playerId) {
        return Objects.requireNonNull(playerId, "playerId");
    }
}
