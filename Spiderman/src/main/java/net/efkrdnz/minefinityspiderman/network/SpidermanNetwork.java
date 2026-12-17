package net.efkrdnz.minefinityspiderman.network;

import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.client.gui.WebShooterScreenClient;
import net.efkrdnz.minefinityspiderman.client.link.WebLinkClientState;
import net.efkrdnz.minefinityspiderman.client.sense.SpiderSenseClientState;
import net.efkrdnz.minefinityspiderman.client.spin.WebSpinClientState;
import net.efkrdnz.minefinityspiderman.client.stretch.WebStretchClientState;
import net.efkrdnz.minefinityspiderman.client.suit.SuitClientState;
import net.efkrdnz.minefinityspiderman.client.symbiote.SymbioteReachRenderer;
import net.efkrdnz.minefinityspiderman.client.wall.WallClientHandler;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.client.zip.WebZipClientState;
import net.efkrdnz.minefinityspiderman.server.SuitAbilityHandler;
import net.efkrdnz.minefinityspiderman.server.WallMovementHandler;
import net.efkrdnz.minefinityspiderman.server.WebShooterHandler;
import net.efkrdnz.minefinityspiderman.server.WebSwingHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class SpidermanNetwork {
    private SpidermanNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(WebSwingPayload.TYPE, WebSwingPayload.STREAM_CODEC, WebSwingHandler::handleWebSwing);
        registrar.playToServer(WebShooterFirePayload.TYPE, WebShooterFirePayload.STREAM_CODEC, WebShooterHandler::handleFire);
        registrar.playToServer(WebLoadoutEquipPayload.TYPE, WebLoadoutEquipPayload.STREAM_CODEC, WebShooterHandler::handleEquip);
        registrar.playToServer(SuitAbilityTogglePayload.TYPE, SuitAbilityTogglePayload.STREAM_CODEC, SuitAbilityHandler::handleToggle);
        registrar.playToServer(WallActionPayload.TYPE, WallActionPayload.STREAM_CODEC, WallMovementHandler::handleAction);
        registrar.playToServer(WallStateUpdatePayload.TYPE, WallStateUpdatePayload.STREAM_CODEC, WallMovementHandler::handleStateUpdate);
        registrar.playToClient(WebStrandPayload.TYPE, WebStrandPayload.STREAM_CODEC, SpidermanNetwork::handleWebStrand);
        registrar.playToClient(WebShooterStatePayload.TYPE, WebShooterStatePayload.STREAM_CODEC, SpidermanNetwork::handleShooterState);
        registrar.playToClient(WebShooterFireEffectPayload.TYPE, WebShooterFireEffectPayload.STREAM_CODEC, SpidermanNetwork::handleShooterFireEffect);
        registrar.playToClient(WebLoadoutSyncPayload.TYPE, WebLoadoutSyncPayload.STREAM_CODEC, SpidermanNetwork::handleLoadoutSync);
        registrar.playToClient(WebLinkSyncPayload.TYPE, WebLinkSyncPayload.STREAM_CODEC, SpidermanNetwork::handleLinkSync);
        registrar.playToClient(WebStretchPayload.TYPE, WebStretchPayload.STREAM_CODEC, SpidermanNetwork::handleStretch);
        registrar.playToClient(WebSpinPayload.TYPE, WebSpinPayload.STREAM_CODEC, SpidermanNetwork::handleSpin);
        registrar.playToClient(SuitTogglesSyncPayload.TYPE, SuitTogglesSyncPayload.STREAM_CODEC, SpidermanNetwork::handleToggleSync);
        registrar.playToClient(SpiderSensePayload.TYPE, SpiderSensePayload.STREAM_CODEC, SpidermanNetwork::handleSpiderSense);
        registrar.playToClient(WallStatePayload.TYPE, WallStatePayload.STREAM_CODEC, SpidermanNetwork::handleWallState);
        registrar.playToClient(WebZipPayload.TYPE, WebZipPayload.STREAM_CODEC, SpidermanNetwork::handleWebZip);
        registrar.playToClient(SymbioteReachPayload.TYPE, SymbioteReachPayload.STREAM_CODEC, SpidermanNetwork::handleSymbioteReach);
        registrar.playToClient(OpenWebShooterScreenPayload.TYPE, OpenWebShooterScreenPayload.STREAM_CODEC, SpidermanNetwork::handleOpenScreen);
    }

    private static void handleWebStrand(WebStrandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebStrandRenderer.accept(payload));
    }

    private static void handleShooterState(WebShooterStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebShooterClientState.accept(payload));
    }

    private static void handleShooterFireEffect(WebShooterFireEffectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebShooterClientState.accept(payload));
    }

    private static void handleLoadoutSync(WebLoadoutSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebShooterScreenClient.syncLoadout(payload));
    }

    private static void handleOpenScreen(OpenWebShooterScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebShooterScreenClient.open(payload));
    }

    private static void handleLinkSync(WebLinkSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebLinkClientState.accept(payload));
    }

    private static void handleStretch(WebStretchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebStretchClientState.accept(payload));
    }

    private static void handleSpin(WebSpinPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebSpinClientState.accept(payload));
    }

    private static void handleToggleSync(SuitTogglesSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SuitClientState.accept(payload));
    }

    private static void handleSpiderSense(SpiderSensePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SpiderSenseClientState.accept(payload));
    }

    private static void handleWallState(WallStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WallClientHandler.acceptState(payload));
    }

    private static void handleWebZip(WebZipPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WebZipClientState.accept(payload));
    }

    private static void handleSymbioteReach(SymbioteReachPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SymbioteReachRenderer.accept(payload));
    }
}
