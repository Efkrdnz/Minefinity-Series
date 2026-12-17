package net.efkrdnz.minefinityironman.network;

import net.efkrdnz.minefinityironman.client.gui.jarvis.JarvisAutopilotScreenClient;
import net.efkrdnz.minefinityironman.client.jarvis.JarvisClientPipeline;
import net.efkrdnz.minefinityironman.jarvis.JarvisCommandService;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisAutopilotScreenService;
import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationPayload;
import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationResultPayload;
import net.efkrdnz.minefinityironman.network.jarvis.JarvisDirectivePayload;
import net.efkrdnz.minefinityironman.network.jarvis.JarvisTranscriptPayload;
import net.efkrdnz.minefinityironman.network.jarvis.OpenAutopilotScreenPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class JarvisNetwork {
    private JarvisNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("11");
        registrar.playToServer(JarvisTranscriptPayload.TYPE, JarvisTranscriptPayload.STREAM_CODEC, JarvisNetwork::handleTranscript);
        registrar.playToClient(
            JarvisDirectivePayload.TYPE,
            JarvisDirectivePayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> JarvisClientPipeline.acceptDirective(payload))
        );
        registrar.playToClient(
            OpenAutopilotScreenPayload.TYPE,
            OpenAutopilotScreenPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> JarvisAutopilotScreenClient.open(payload))
        );
        registrar.playToClient(
            AutopilotDestinationResultPayload.TYPE,
            AutopilotDestinationResultPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> JarvisAutopilotScreenClient.acceptResult(payload))
        );
        registrar.playToServer(AutopilotDestinationPayload.TYPE, AutopilotDestinationPayload.STREAM_CODEC, JarvisNetwork::handleDestination);
    }

    private static void handleTranscript(JarvisTranscriptPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                JarvisCommandService.submit(player, payload.transcript());
            }
        });
    }

    private static void handleDestination(AutopilotDestinationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                JarvisAutopilotScreenService.NavigationResult var4 = JarvisAutopilotScreenService.navigate(player, payload);
                PacketDistributor.sendToPlayer(player, new AutopilotDestinationResultPayload(var4.started(), var4.message()));
            }
        });
    }
}
