package net.efkrdnz.minefinityironman.network;

import net.efkrdnz.minefinityironman.client.gui.weapon.WeaponScreenClient;
import net.efkrdnz.minefinityironman.client.suit.IronManClientState;
import net.efkrdnz.minefinityironman.client.suit.SuitScreenClient;
import net.efkrdnz.minefinityironman.client.weaponfx.WeaponFxClientState;
import net.efkrdnz.minefinityironman.network.suit.FlightInputPayload;
import net.efkrdnz.minefinityironman.network.suit.OpenSuitRadialPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitCommandPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitRadialSelectionPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.suit.TargetingSnapshotPayload;
import net.efkrdnz.minefinityironman.network.weapon.OpenWeaponScreenPayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponInputPayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponLoadoutActionPayload;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitFunction;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitStateManager;
import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponRuntime;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class IronManNetwork {
    private IronManNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("11");
        registrar.playToClient(
            SuitStatePayload.TYPE, SuitStatePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> IronManClientState.accept(payload))
        );
        registrar.playToClient(
            TargetingSnapshotPayload.TYPE,
            TargetingSnapshotPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> IronManClientState.acceptTargets(payload.targets()))
        );
        registrar.playToClient(
            OpenWeaponScreenPayload.TYPE,
            OpenWeaponScreenPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> WeaponScreenClient.open(payload.screen()))
        );
        registrar.playToClient(
            OpenSuitRadialPayload.TYPE,
            OpenSuitRadialPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> SuitScreenClient.open(payload.radialType()))
        );
        registrar.playToClient(
            WeaponFxPayload.TYPE, WeaponFxPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> WeaponFxClientState.accept(payload))
        );
        registrar.playToServer(SuitRadialSelectionPayload.TYPE, SuitRadialSelectionPayload.STREAM_CODEC, IronManNetwork::handleRadialSelection);
        registrar.playToServer(FlightInputPayload.TYPE, FlightInputPayload.STREAM_CODEC, IronManNetwork::handleFlightInput);
        registrar.playToServer(SuitCommandPayload.TYPE, SuitCommandPayload.STREAM_CODEC, IronManNetwork::handleCommand);
        registrar.playToServer(WeaponLoadoutActionPayload.TYPE, WeaponLoadoutActionPayload.STREAM_CODEC, IronManNetwork::handleWeaponLoadoutAction);
        registrar.playToServer(WeaponInputPayload.TYPE, WeaponInputPayload.STREAM_CODEC, IronManNetwork::handleWeaponInput);
    }

    private static void handleRadialSelection(SuitRadialSelectionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && IronManSuitAccess.hasChestplate(player)) {
                SuitController.handleRadialSelection(player, payload.radialType(), payload.selection());
            }
        });
    }

    private static void handleFlightInput(FlightInputPayload payload, IPayloadContext context) {
        context.enqueueWork(
            () -> {
                if (context.player() instanceof ServerPlayer player && IronManSuitAccess.hasChestplate(player)) {
                    SuitState state = SuitStateManager.get(player);
                    SuitAutopilot.TickResult result = SuitAutopilot.notifyManualInput(
                        player, state, payload.forward(), payload.strafe(), payload.vertical(), payload.boost()
                    );
                    if (!result.active()) {
                        state.setFlightInput(payload.forward(), payload.strafe(), payload.vertical(), payload.boost());
                    }

                    if (result.terminal()) {
                        SuitController.status(player, result.message());
                        SuitController.sync(player, state, true);
                    }
                }
            }
        );
    }

    private static void handleCommand(SuitCommandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && IronManSuitAccess.hasChestplate(player)) {
                SuitState state = SuitStateManager.get(player);
                switch (payload.command()) {
                    case CYCLE_SYSTEM:
                        SuitController.cycleSystem(player, state);
                        break;
                    case ACTIVATE_SELECTED:
                        SuitController.activateSelected(player, state);
                        break;
                    case TOGGLE_FLIGHT:
                        SuitController.activate(player, state, SuitFunction.FLIGHT_TOGGLE);
                        break;
                    case ZOOM_DELTA:
                        if (state.zoomEnabled() && IronManSuitAccess.hasHelmet(player) && state.helmetClosed()) {
                            state.changeZoomStep(Integer.signum(payload.value()));
                        }
                        break;
                    case CLEAR_LOCK:
                        state.clearLock();
                }

                if (payload.command() == SuitCommandPayload.Command.ZOOM_DELTA || payload.command() == SuitCommandPayload.Command.CLEAR_LOCK) {
                    SuitController.sync(player, state, true);
                }
            }
        });
    }

    private static void handleWeaponLoadoutAction(WeaponLoadoutActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && IronManWeaponAccess.canUse(player)) {
                SuitState state = SuitStateManager.get(player);
                switch (payload.action()) {
                    case SELECT_GROUP:
                        WeaponGroup group = WeaponGroup.byId(payload.value());
                        state.selectWeaponGroup(group);
                        SuitController.status(player, group.displayName() + " selected");
                        break;
                    case SELECT_ABILITY:
                        SuitWeaponAbility.find(payload.value()).ifPresent(ability -> {
                            state.selectWeapon(ability);
                            SuitController.status(player, "Right Click • " + ability.displayName());
                        });
                        break;
                    case ASSIGN_SLOT:
                        SuitWeaponAbility.find(payload.secondary()).ifPresent(ability -> {
                            if (payload.value() >= 1 && payload.value() <= 6) {
                                state.assignWeaponQuickSlot(payload.value(), ability);
                                SuitController.status(player, "Slot " + payload.value() + " • " + ability.displayName());
                            }
                        });
                        break;
                    case RECALL_SLOT:
                        recallWeaponSlot(player, state, payload.value());
                        break;
                    case ASSIGN_TRIGGER:
                        SuitWeaponAbility.find(payload.value()).ifPresent(ability -> {
                            WeaponTrigger trigger = WeaponTrigger.byId(payload.secondary());
                            if (ability.group() == state.weaponGroup()) {
                                state.assignWeapon(trigger, ability);
                                SuitController.status(player, trigger.displayName() + " • " + ability.displayName());
                            }
                        });
                        break;
                    case ASSIGN_SLOT_TRIGGER:
                        assignWeaponSlot(player, state, payload);
                }

                SuitStateManager.save(player, state);
                SuitController.sync(player, state, true);
            }
        });
    }

    private static void recallWeaponSlot(ServerPlayer player, SuitState state, int slot) {
        SuitWeaponAbility ability = state.weaponQuickSlot(slot);
        if (ability == null) {
            SuitController.status(player, "Slot " + slot + " is empty");
        } else {
            WeaponTrigger trigger = state.weaponQuickSlotTrigger(slot);
            state.assignWeapon(trigger, ability);
            SuitController.status(player, "Slot " + slot + " • " + trigger.displayName() + " • " + ability.displayName());
        }
    }

    private static void assignWeaponSlot(ServerPlayer player, SuitState state, WeaponLoadoutActionPayload payload) {
        if (payload.value() >= 1 && payload.value() <= 6) {
            SuitWeaponAbility.find(WeaponLoadoutActionPayload.unpackAbilityId(payload.secondary())).ifPresent(ability -> {
                WeaponTrigger trigger = WeaponLoadoutActionPayload.unpackTrigger(payload.secondary());
                state.assignWeaponQuickSlot(payload.value(), ability, trigger);
                SuitController.status(player, "Slot " + payload.value() + " • " + trigger.displayName() + " • " + ability.displayName());
            });
        }
    }

    private static void handleWeaponInput(WeaponInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && IronManWeaponAccess.canUse(player)) {
                SuitState state = SuitStateManager.get(player);
                SuitWeaponRuntime.updateInput(state, payload.sequence(), payload.leftHeld(), payload.rightHeld());
            }
        });
    }
}
