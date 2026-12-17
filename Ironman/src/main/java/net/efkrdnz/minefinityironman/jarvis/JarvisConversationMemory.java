package net.efkrdnz.minefinityironman.jarvis;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisChatMessage;

public final class JarvisConversationMemory {
    private static final int MAX_TURNS = 4;
    private static final Map<UUID, Deque<JarvisConversationMemory.Turn>> HISTORY = new ConcurrentHashMap<>();

    private JarvisConversationMemory() {
    }

    public static List<JarvisChatMessage> messages(UUID playerId, String systemPrompt, String telemetry, String transcript) {
        List<JarvisChatMessage> messages = new ArrayList<>();
        messages.add(JarvisChatMessage.system(systemPrompt));
        if (telemetry != null && !telemetry.isBlank()) {
            messages.add(JarvisChatMessage.system("Private current game context. Use only the detail explicitly requested; do not summarize it:\n" + telemetry));
        }

        Deque<JarvisConversationMemory.Turn> history = HISTORY.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
        synchronized (history) {
            for (JarvisConversationMemory.Turn turn : history) {
                messages.add(JarvisChatMessage.user(turn.user()));
                messages.add(JarvisChatMessage.assistant(turn.assistant()));
            }
        }

        messages.add(JarvisChatMessage.user(transcript));
        return messages;
    }

    public static void remember(UUID playerId, String transcript, String response) {
        Deque<JarvisConversationMemory.Turn> history = HISTORY.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
        synchronized (history) {
            history.addLast(new JarvisConversationMemory.Turn(transcript, response));

            while (history.size() > 4) {
                history.removeFirst();
            }
        }
    }

    public static void forget(UUID playerId) {
        HISTORY.remove(playerId);
    }

    private record Turn(String user, String assistant) {
    }
}
