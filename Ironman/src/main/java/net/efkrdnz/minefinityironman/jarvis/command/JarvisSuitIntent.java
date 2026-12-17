package net.efkrdnz.minefinityironman.jarvis.command;

import java.util.Objects;
import java.util.Optional;
import net.efkrdnz.minefinityironman.suit.FlightMode;

public record JarvisSuitIntent(JarvisSuitIntentType type, Optional<JarvisEntityQuery> entityQuery, Optional<FlightMode> flightMode, boolean multiple) {
    public JarvisSuitIntent {
        Objects.requireNonNull(type, "type");
        entityQuery = Objects.requireNonNull(entityQuery, "entityQuery");
        flightMode = Objects.requireNonNull(flightMode, "flightMode");
        if (entityQuery.isPresent() && type != JarvisSuitIntentType.LOCK_TARGETS && type != JarvisSuitIntentType.FIRE_MISSILES) {
            throw new IllegalArgumentException("Entity queries are only valid for targeting and weapon intents");
        }

        if (flightMode.isPresent() != (type == JarvisSuitIntentType.SET_FLIGHT_MODE)) {
            throw new IllegalArgumentException("A flight mode is required only for SET_FLIGHT_MODE");
        }

        if (multiple && type != JarvisSuitIntentType.LOCK_TARGETS && type != JarvisSuitIntentType.FIRE_MISSILES) {
            throw new IllegalArgumentException("Multiple is only valid for targeting and weapon intents");
        }
    }

    public static JarvisSuitIntent simple(JarvisSuitIntentType type) {
        return new JarvisSuitIntent(type, Optional.empty(), Optional.empty(), false);
    }

    public static JarvisSuitIntent flightMode(FlightMode mode) {
        return new JarvisSuitIntent(JarvisSuitIntentType.SET_FLIGHT_MODE, Optional.empty(), Optional.of(mode), false);
    }

    public static JarvisSuitIntent lock(Optional<JarvisEntityQuery> query, boolean multiple) {
        return new JarvisSuitIntent(JarvisSuitIntentType.LOCK_TARGETS, query, Optional.empty(), multiple);
    }

    public static JarvisSuitIntent fireMissiles(Optional<JarvisEntityQuery> query, boolean multiple) {
        return new JarvisSuitIntent(JarvisSuitIntentType.FIRE_MISSILES, query, Optional.empty(), multiple);
    }
}
