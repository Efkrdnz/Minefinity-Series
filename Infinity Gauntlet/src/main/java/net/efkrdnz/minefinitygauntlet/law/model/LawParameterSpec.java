package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.List;
import java.util.Objects;

public record LawParameterSpec(String key, LawParameterType type, boolean required, double minimum, double maximum, int maxLength, List<String> choices) {
    public LawParameterSpec {
        key = Objects.requireNonNull(key, "key");
        type = Objects.requireNonNull(type, "type");
        choices = choices == null ? List.of() : List.copyOf(choices);
    }

    public static LawParameterSpec bool(String key, boolean required) {
        return new LawParameterSpec(key, LawParameterType.BOOLEAN, required, 0.0, 0.0, 0, List.of());
    }

    public static LawParameterSpec integer(String key, boolean required, int minimum, int maximum) {
        return new LawParameterSpec(key, LawParameterType.INTEGER, required, minimum, maximum, 0, List.of());
    }

    public static LawParameterSpec decimal(String key, boolean required, double minimum, double maximum) {
        return new LawParameterSpec(key, LawParameterType.DECIMAL, required, minimum, maximum, 0, List.of());
    }

    public static LawParameterSpec text(String key, boolean required, int maxLength) {
        return new LawParameterSpec(key, LawParameterType.TEXT, required, 0.0, 0.0, maxLength, List.of());
    }

    public static LawParameterSpec uuid(String key, boolean required) {
        return new LawParameterSpec(key, LawParameterType.UUID, required, 0.0, 0.0, 64, List.of());
    }

    public static LawParameterSpec resource(String key, boolean required) {
        return new LawParameterSpec(key, LawParameterType.RESOURCE_LOCATION, required, 0.0, 0.0, 256, List.of());
    }

    public static LawParameterSpec choice(String key, boolean required, String... choices) {
        return new LawParameterSpec(key, LawParameterType.CHOICE, required, 0.0, 0.0, 64, List.of(choices));
    }

    public static LawParameterSpec matcher(String key, boolean required) {
        return new LawParameterSpec(key, LawParameterType.MATCHER, required, 0.0, 0.0, 0, List.of());
    }
}
