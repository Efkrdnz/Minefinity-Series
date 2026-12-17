package net.efkrdnz.minefinityironman.jarvis.command;

import java.util.Objects;
import java.util.regex.Pattern;

public record JarvisEntityQuery(String entityType) {
    private static final Pattern VALID_ENTITY_TYPE = Pattern.compile("[a-z0-9_.-]+(?::[a-z0-9_./-]+)?");

    public JarvisEntityQuery {
        Objects.requireNonNull(entityType, "entityType");
        if (!VALID_ENTITY_TYPE.matcher(entityType).matches()) {
            throw new IllegalArgumentException("Invalid normalized entity type: " + entityType);
        }
    }
}
