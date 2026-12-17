package net.efkrdnz.minefinity.api.network;

import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationNetwork;
import net.efkrdnz.minefinity.api.input.MinefinityInputRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class MinefinityInputNetwork {
    private MinefinityInputNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(MinefinityInputPayload.TYPE, MinefinityInputPayload.STREAM_CODEC, MinefinityInputNetwork::handleInput);
        MinefinityAnimationNetwork.registerPayloads(registrar);
    }

    private static void handleInput(MinefinityInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.level().hasChunkAt(player.blockPosition())) {
                MinefinityInputRegistry.dispatch(player, payload.action());
            }
        });
    }
}
