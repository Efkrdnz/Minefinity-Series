package net.efkrdnz.minefinityironman.jarvis;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.jarvis.command.JarvisSuitCommandExecutor;
import net.efkrdnz.minefinityironman.jarvis.command.JarvisSuitIntent;
import net.efkrdnz.minefinityironman.jarvis.command.JarvisSuitIntentParser;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisNavigationCommandExecutor;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisNavigationIntent;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisNavigationIntentParser;
import net.efkrdnz.minefinityironman.jarvis.navigation.JarvisNavigationOrigin;
import net.efkrdnz.minefinityironman.network.jarvis.JarvisDirectivePayload;
import net.efkrdnz.minefinityironman.suit.SuitTargeting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class JarvisCommandService {
    private static final String CHESTPLATE_REQUIRED = "JARVIS is offline. Equip the Iron Man Chestplate.";
    private static final String NAVIGATION_UNRECOGNIZED = "Navigation command not recognized. Say, fly to beacon, fly to 100 64 -20, or take me to a saved place.";
    private static final long REQUEST_COOLDOWN_MILLIS = 3000L;
    private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();

    private JarvisCommandService() {
    }

    public static void submit(ServerPlayer player, String rawTranscript) {
        if (!JarvisSuitAccess.isAuthorized(player)) {
            send(player, JarvisDirectivePayload.denied("JARVIS is offline. Equip the Iron Man Chestplate."));
        } else {
            String transcript = JarvisText.normalize(rawTranscript, 700);
            if (transcript.isBlank()) {
                send(player, JarvisDirectivePayload.denied("JARVIS heard nothing to act on."));
            } else {
                long now = System.currentTimeMillis();
                Long previous = LAST_REQUEST.put(player.getUUID(), now);
                if (previous != null && now - previous < 3000L) {
                    send(player, JarvisDirectivePayload.denied("JARVIS is cooling down. Please wait a moment."));
                } else {
                    MinecraftServer server = player.getServer();
                    if (server != null) {
                        List<String> candidates = candidates(transcript);

                        for (int attempt = 0; attempt < candidates.size(); attempt++) {
                            String candidate = candidates.get(attempt);
                            boolean repaired = attempt > 0;
                            Optional<JarvisNavigationIntent> navigationIntent = JarvisNavigationIntentParser.parse(candidate);
                            if (navigationIntent.isPresent()) {
                                executeNavigation(server, player, navigationIntent.get());
                                return;
                            }

                            List<JarvisSuitIntent> intents = JarvisSuitIntentParser.parse(candidate);
                            if (!intents.isEmpty() && (!repaired || namesRealTargets(intents))) {
                                executeSuitCommands(server, player, intents);
                                return;
                            }
                        }

                        if (JarvisResponsePolicy.requestsNavigationAction(transcript)) {
                            send(
                                player,
                                JarvisDirectivePayload.speak(
                                    JarvisText.spoken(
                                        "Navigation command not recognized. Say, fly to beacon, fly to 100 64 -20, or take me to a saved place.", false
                                    )
                                )
                            );
                        } else {
                            boolean telemetryRequested = JarvisResponsePolicy.requestsTelemetry(transcript);
                            String telemetry = telemetryRequested ? JarvisText.normalize(JarvisTelemetry.capture(player).asPrompt(), 1000) : "";
                            send(player, JarvisDirectivePayload.chat(telemetry));
                        }
                    }
                }
            }
        }
    }

    private static List<String> candidates(String transcript) {
        String corrected = JarvisTranscriptCorrection.correct(transcript);
        return corrected.equalsIgnoreCase(transcript) ? List.of(transcript) : List.of(transcript, corrected);
    }

    private static boolean namesRealTargets(List<JarvisSuitIntent> intents) {
        for (JarvisSuitIntent intent : intents) {
            String type = intent.entityQuery().map(query -> query.entityType()).orElse("");
            if (!type.isBlank() && !SuitTargeting.isKnownEntityType(type)) {
                return false;
            }
        }

        return true;
    }

    private static void executeNavigation(MinecraftServer server, ServerPlayer player, JarvisNavigationIntent intent) {
        UUID playerId = player.getUUID();
        JarvisNavigationOrigin origin = JarvisNavigationOrigin.capture(player);
        JarvisNavigationCommandExecutor.schedule(server, playerId, intent, origin)
            .future()
            .whenComplete((result, error) -> respond(server, playerId, result == null ? null : result.response(), error, "navigation"));
    }

    private static void executeSuitCommands(MinecraftServer server, ServerPlayer player, List<JarvisSuitIntent> intents) {
        UUID playerId = player.getUUID();
        JarvisSuitCommandExecutor.schedule(server, playerId, intents)
            .whenComplete((result, error) -> respond(server, playerId, result == null ? null : result.response(), error, "suit control"));
    }

    private static void respond(MinecraftServer server, UUID playerId, String response, Throwable error, String operation) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player != null) {
            if (error != null) {
                MinefinityIronmanMod.LOGGER.error("JARVIS {} failed for player {}", operation, playerId, error);
                send(player, JarvisDirectivePayload.denied("JARVIS " + operation + " failed."));
            } else if (!JarvisSuitAccess.isAuthorized(player)) {
                send(player, JarvisDirectivePayload.denied("JARVIS is offline. Equip the Iron Man Chestplate."));
            } else {
                String spoken = JarvisText.spoken(response == null ? "" : response, false);
                send(player, spoken.isBlank() ? JarvisDirectivePayload.denied("JARVIS had nothing to report.") : JarvisDirectivePayload.speak(spoken));
            }
        }
    }

    public static void forget(UUID playerId) {
        LAST_REQUEST.remove(playerId);
    }

    private static void send(ServerPlayer player, JarvisDirectivePayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
