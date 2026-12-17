package net.efkrdnz.minefinitygauntlet.network;

import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.stone.RealitySizeController;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class RealitySizeNetwork {
    private RealitySizeNetwork() {
    }

    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            RealitySizeNetwork.ScrollMessage.TYPE, RealitySizeNetwork.ScrollMessage.STREAM_CODEC, RealitySizeNetwork.ScrollMessage::handleData
        );
    }

    public record ScrollMessage(int steps) implements CustomPacketPayload {
        public static final Type<RealitySizeNetwork.ScrollMessage> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_scroll")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, RealitySizeNetwork.ScrollMessage> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> buffer.writeByte(message.steps()), buffer -> new RealitySizeNetwork.ScrollMessage(buffer.readByte())
        );

        @Override
        public Type<RealitySizeNetwork.ScrollMessage> type() {
            return TYPE;
        }

        private static void handleData(RealitySizeNetwork.ScrollMessage message, IPayloadContext context) {
            if (context.flow() == PacketFlow.SERVERBOUND) {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        RealitySizeController.adjust(player, message.steps());
                    }
                });
            }
        }
    }
}
