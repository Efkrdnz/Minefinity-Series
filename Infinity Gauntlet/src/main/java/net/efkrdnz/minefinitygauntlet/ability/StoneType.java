package net.efkrdnz.minefinitygauntlet.ability;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public enum StoneType {
    SPACE(0, "space", "Space"),
    POWER(1, "power", "Power"),
    REALITY(2, "reality", "Reality"),
    TIME(3, "time", "Time"),
    SOUL(4, "soul", "Soul"),
    MIND(5, "mind", "Mind"),
    INFINITY(6, "infinity", "Infinity");

    private static final Map<Integer, StoneType> BY_ID;
    private static final Map<String, StoneType> BY_KEY;
    private final int id;
    private final String key;
    private final String displayName;

    StoneType(int id, String key, String displayName) {
        this.id = id;
        this.key = key;
        this.displayName = displayName;
    }

    public int id() {
        return this.id;
    }

    public String key() {
        return this.key;
    }

    public String displayName() {
        return this.displayName;
    }

    public static Optional<StoneType> byId(int id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Optional<StoneType> byKey(String key) {
        return key == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(key.toLowerCase(Locale.ROOT)));
    }

    public static StoneType require(int id) {
        return byId(id).orElseThrow(() -> new IllegalArgumentException("Unknown stone ID " + id));
    }

    static {
        Map<Integer, StoneType> byId = new HashMap<>();
        Map<String, StoneType> byKey = new HashMap<>();

        for (StoneType stone : values()) {
            if (byId.put(stone.id, stone) != null) {
                throw new IllegalStateException("Duplicate stone ID " + stone.id);
            }

            if (byKey.put(stone.key, stone) != null) {
                throw new IllegalStateException("Duplicate stone key " + stone.key);
            }
        }

        BY_ID = Collections.unmodifiableMap(byId);
        BY_KEY = Collections.unmodifiableMap(byKey);
    }
}
