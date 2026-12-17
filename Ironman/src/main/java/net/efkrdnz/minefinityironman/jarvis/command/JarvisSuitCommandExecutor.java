package net.efkrdnz.minefinityironman.jarvis.command;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.efkrdnz.minefinityironman.jarvis.JarvisSuitAccess;
import net.efkrdnz.minefinityironman.suit.FlightMode;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitStateManager;
import net.efkrdnz.minefinityironman.suit.SuitTargeting;
import net.efkrdnz.minefinityironman.suit.SuitWeapons;
import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class JarvisSuitCommandExecutor {
    private JarvisSuitCommandExecutor() {
    }

    public static CompletableFuture<JarvisSuitCommandExecutor.ExecutionResult> schedule(MinecraftServer server, UUID playerId, List<JarvisSuitIntent> intents) {
        if (intents != null && !intents.isEmpty()) {
            CompletableFuture<JarvisSuitCommandExecutor.ExecutionResult> future = new CompletableFuture<>();
            server.execute(() -> {
                try {
                    ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                    if (player == null) {
                        future.complete(new JarvisSuitCommandExecutor.ExecutionResult(true, "Suit command cancelled. The wearer is offline."));
                        return;
                    }

                    if (!JarvisSuitAccess.isAuthorized(player)) {
                        future.complete(new JarvisSuitCommandExecutor.ExecutionResult(true, "JARVIS is offline. Equip the Iron Man Chestplate."));
                        return;
                    }

                    SuitState state = SuitStateManager.get(player);
                    List<String> responses = new ArrayList<>();

                    for (JarvisSuitIntent intent : intents) {
                        responses.add(executeOne(player, state, intent));
                    }

                    SuitStateManager.save(player, state);
                    SuitController.sync(player, state, true);
                    String response = conciseJoin(responses);
                    if (!response.isBlank()) {
                        SuitController.status(player, response);
                    }

                    future.complete(new JarvisSuitCommandExecutor.ExecutionResult(true, response));
                } catch (RuntimeException exception) {
                    future.completeExceptionally(exception);
                }
            });
            return future;
        } else {
            return CompletableFuture.completedFuture(JarvisSuitCommandExecutor.ExecutionResult.notHandled());
        }
    }

    private static String executeOne(ServerPlayer player, SuitState state, JarvisSuitIntent intent) {
        return switch (intent.type()) {
            case ENABLE_FLIGHT -> setFlight(player, state, true);
            case DISABLE_FLIGHT -> setFlight(player, state, false);
            case TOGGLE_FLIGHT -> setFlight(player, state, !state.flightEnabled());
            case SET_FLIGHT_MODE -> setFlightMode(player, state, intent.flightMode().orElse(FlightMode.HOVER));
            case ENABLE_DEFENSES -> setDefenses(player, state, true);
            case DISABLE_DEFENSES -> setDefenses(player, state, false);
            case OPEN_HELMET -> setHelmet(player, state, false);
            case CLOSE_HELMET -> setHelmet(player, state, true);
            case ENABLE_HELMET_VISION -> setHelmetVision(player, state, true);
            case DISABLE_HELMET_VISION -> setHelmetVision(player, state, false);
            case TOGGLE_HELMET_VISION -> setHelmetVision(player, state, !state.helmetVision());
            case ENABLE_NIGHT_VISION -> setNightVision(player, state, true);
            case DISABLE_NIGHT_VISION -> setNightVision(player, state, false);
            case TOGGLE_NIGHT_VISION -> toggleNightVision(player, state);
            case LOCK_TARGETS -> lockTargets(player, state, intent);
            case CLEAR_TARGET_LOCKS -> clearTargets(player, state);
            case FIRE_MISSILES -> fireMissiles(player, state, intent);
        };
    }

    private static String setFlight(ServerPlayer player, SuitState state, boolean enabled) {
        if (!IronManSuitAccess.meets(player, 9)) {
            return "Flight unavailable; boots are required.";
        }

        if (enabled) {
            if (state.flightEnabled()) {
                return "Flight mode is already online.";
            }

            if (state.reactorLoad() >= 95.0F) {
                return "Flight unavailable; reactor load is critical.";
            }

            state.endLandingAssist();
            state.setFlightEnabled(true);
            return state.flightMode().displayName() + " flight enabled.";
        } else {
            if (SuitAutopilot.isActive(player)) {
                SuitAutopilot.cancel(player, state);
            }

            if (!state.flightEnabled() && !state.landingAssistActive()) {
                return "Flight mode is already offline.";
            } else if (!player.onGround() && state.autoLanding()) {
                state.beginLandingAssist(80);
                return "Flight disengaged. Controlled landing enabled.";
            } else {
                state.setFlightEnabled(false);
                return "Flight mode disabled.";
            }
        }
    }

    private static String setFlightMode(ServerPlayer player, SuitState state, FlightMode mode) {
        int required = 9;
        if (mode == FlightMode.CRUISE) {
            required |= 4;
        }

        if (!IronManSuitAccess.meets(player, required)) {
            return mode.displayName() + " flight unavailable; required suit hardware is missing.";
        }

        if (state.reactorLoad() >= 95.0F && !state.flightEnabled()) {
            return "Flight unavailable; reactor load is critical.";
        }

        if (SuitAutopilot.isActive(player)) {
            SuitAutopilot.cancel(player, state);
        }

        state.setFlightMode(mode);
        state.endLandingAssist();
        state.setFlightEnabled(true);
        return mode.displayName() + " flight engaged.";
    }

    private static String setDefenses(ServerPlayer player, SuitState state, boolean enabled) {
        if (!IronManSuitAccess.hasChestplate(player)) {
            return "Defenses unavailable; chest armor is required.";
        }

        state.setBraceMode(enabled);
        state.setAutoBrace(enabled);
        state.setImpactDampeners(enabled);
        return enabled ? "Defenses deployed." : "Defenses retracted.";
    }

    private static String setHelmet(ServerPlayer player, SuitState state, boolean closed) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Mask controls unavailable; helmet is not equipped.";
        }

        if (state.helmetClosed() == closed) {
            return closed ? "Mask is already down." : "Mask is already up.";
        }

        state.setHelmetClosed(closed);
        return closed ? "Mask down. Helmet sealed." : "Mask up. Vision systems offline.";
    }

    private static String setHelmetVision(ServerPlayer player, SuitState state, boolean enabled) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Helmet vision unavailable; helmet is not equipped.";
        }

        if (enabled && !state.helmetClosed()) {
            return "Helmet vision unavailable while the mask is up.";
        }

        if (state.helmetVision() == enabled) {
            return enabled ? "Helmet vision is already online." : "Helmet vision is already offline.";
        }

        state.setHelmetVision(enabled);
        if (!enabled) {
            state.setZoomEnabled(false);
            state.clearLock();
            SuitTargeting.sendSnapshot(player, state);
        }

        return enabled ? "Helmet vision enabled." : "Helmet vision disabled.";
    }

    private static String setNightVision(ServerPlayer player, SuitState state, boolean enabled) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Night vision unavailable; helmet is not equipped.";
        }

        if (enabled && !state.helmetClosed()) {
            return "Night vision unavailable while the mask is up.";
        }

        if (state.nightVision() == enabled) {
            return enabled ? "Night vision is already online." : "Night vision is already offline.";
        }

        state.setNightVision(enabled);
        return enabled ? "Night vision activated." : "Night vision deactivated.";
    }

    private static String toggleNightVision(ServerPlayer player, SuitState state) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Night vision unavailable; helmet is not equipped.";
        }

        if (!state.nightVision() && !state.helmetClosed()) {
            return "Night vision unavailable while the mask is up.";
        }

        state.toggleNightVision();
        return state.nightVision() ? "Night vision activated." : "Night vision deactivated.";
    }

    private static String lockTargets(ServerPlayer player, SuitState state, JarvisSuitIntent intent) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Targeting unavailable; helmet is not equipped.";
        } else if (!state.helmetClosed()) {
            return "Targeting unavailable while the mask is up.";
        } else {
            String query = intent.entityQuery().map(JarvisEntityQuery::entityType).orElse("");
            boolean multiple = intent.multiple() || intent.entityQuery().isPresent();
            List<LivingEntity> targets = SuitTargeting.acquireImmediately(player, state, query, multiple);
            if (targets.isEmpty()) {
                return SuitTargeting.explainNoTargets(player, state, query, multiple);
            } else {
                return targets.size() == 1
                    ? "Locked on " + targets.getFirst().getName().getString() + "."
                    : targets.size() + " " + (query.isBlank() ? "targets" : readableType(query)) + " locked.";
            }
        }
    }

    private static String clearTargets(ServerPlayer player, SuitState state) {
        state.clearLock();
        SuitTargeting.sendSnapshot(player, state);
        return "Target locks cleared.";
    }

    private static String fireMissiles(ServerPlayer player, SuitState state, JarvisSuitIntent intent) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Missiles unavailable; targeting helmet is not equipped.";
        }

        if (intent.entityQuery().isPresent()) {
            String query = intent.entityQuery().get().entityType();
            List<LivingEntity> acquired = SuitTargeting.acquireImmediately(player, state, query, intent.multiple());
            if (acquired.isEmpty()) {
                return SuitTargeting.explainNoTargets(player, state, query, intent.multiple());
            }
        }

        SuitWeapons.WeaponResult result = intent.multiple() ? SuitWeapons.fireMissileSalvo(player, state) : SuitWeapons.fireMicroMissile(player, state);
        return result.message() + (result.message().endsWith(".") ? "" : ".");
    }

    private static String conciseJoin(List<String> responses) {
        StringBuilder joined = new StringBuilder();

        for (String response : responses) {
            if (response != null && !response.isBlank()) {
                if (!joined.isEmpty()) {
                    joined.append(' ');
                }

                joined.append(response);
                if (joined.length() >= 170) {
                    break;
                }
            }
        }

        return joined.length() <= 175 ? joined.toString() : joined.substring(0, 174).trim() + "…";
    }

    private static String readableType(String query) {
        int separator = query.indexOf(58);
        String path = separator >= 0 ? query.substring(separator + 1) : query;
        return path.replace('_', ' ');
    }

    public record ExecutionResult(boolean handled, String response) {
        public static JarvisSuitCommandExecutor.ExecutionResult notHandled() {
            return new JarvisSuitCommandExecutor.ExecutionResult(false, "");
        }
    }
}
