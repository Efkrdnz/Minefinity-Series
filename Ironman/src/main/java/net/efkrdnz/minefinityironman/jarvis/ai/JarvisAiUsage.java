package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class JarvisAiUsage {
    private static final Map<JarvisAiRole, AtomicInteger> CALLS = new EnumMap<>(JarvisAiRole.class);
    private static final Map<JarvisAiRole, AtomicInteger> FAILURES = new EnumMap<>(JarvisAiRole.class);

    private JarvisAiUsage() {
    }

    public static void recordSuccess(JarvisAiRole role) {
        CALLS.get(role).incrementAndGet();
    }

    public static void recordFailure(JarvisAiRole role) {
        CALLS.get(role).incrementAndGet();
        FAILURES.get(role).incrementAndGet();
    }

    public static int calls(JarvisAiRole role) {
        return CALLS.get(role).get();
    }

    public static int failures(JarvisAiRole role) {
        return FAILURES.get(role).get();
    }

    public static void reset() {
        for (JarvisAiRole role : JarvisAiRole.values()) {
            CALLS.get(role).set(0);
            FAILURES.get(role).set(0);
        }
    }

    static {
        for (JarvisAiRole role : JarvisAiRole.values()) {
            CALLS.put(role, new AtomicInteger());
            FAILURES.put(role, new AtomicInteger());
        }
    }
}
