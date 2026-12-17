package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;

public record JarvisNavigationIntent(
    JarvisNavigationIntent.Type type, Optional<String> placeName, Optional<BlockPos> coordinates, JarvisNavigationIntent.TravelPace pace
) {
    public JarvisNavigationIntent {
        type = Objects.requireNonNull(type, "type");
        placeName = Objects.requireNonNull(placeName, "placeName")
            .map(name -> JarvisHomeMemory.normalizePlaceName(name).orElseThrow(() -> new IllegalArgumentException("Invalid or reserved place name")));
        coordinates = Objects.requireNonNull(coordinates, "coordinates").map(BlockPos::immutable);
        pace = Objects.requireNonNull(pace, "pace");

        boolean requiresName = switch (type) {
            case REMEMBER_PLACE_AT, REPORT_PLACE, NAVIGATE_PLACE, FORGET_PLACE, SET_HOME_FROM_PLACE -> true;
            default -> false;
        };
        boolean permitsName = requiresName || type == JarvisNavigationIntent.Type.REMEMBER_PLACE_HERE;
        boolean requiresCoordinates = type == JarvisNavigationIntent.Type.REMEMBER_HOME_AT
            || type == JarvisNavigationIntent.Type.REMEMBER_PLACE_AT
            || type == JarvisNavigationIntent.Type.NAVIGATE_COORDINATES;
        boolean routeIntent = type == JarvisNavigationIntent.Type.NAVIGATE_HOME
            || type == JarvisNavigationIntent.Type.NAVIGATE_PLACE
            || type == JarvisNavigationIntent.Type.NAVIGATE_BEACON
            || type == JarvisNavigationIntent.Type.NAVIGATE_COORDINATES;
        if (requiresName && placeName.isEmpty()) {
            throw new IllegalArgumentException(type + " requires a place name");
        }

        if (!permitsName && placeName.isPresent()) {
            throw new IllegalArgumentException(type + " does not accept a place name");
        }

        if (coordinates.isPresent() != requiresCoordinates) {
            throw new IllegalArgumentException(type + (requiresCoordinates ? " requires coordinates" : " does not accept coordinates"));
        }

        if (coordinates.isPresent() && !JarvisHomeMemory.isValidPosition(coordinates.get())) {
            throw new IllegalArgumentException("Coordinates are outside Minecraft bounds");
        }

        if (pace != JarvisNavigationIntent.TravelPace.NORMAL && !routeIntent) {
            throw new IllegalArgumentException(type + " does not accept a travel pace");
        }
    }

    public JarvisNavigationIntent(JarvisNavigationIntent.Type type, Optional<String> placeName, Optional<BlockPos> coordinates) {
        this(type, placeName, coordinates, JarvisNavigationIntent.TravelPace.NORMAL);
    }

    public JarvisNavigationIntent(JarvisNavigationIntent.Type type, Optional<BlockPos> coordinates) {
        this(type, Optional.empty(), coordinates);
    }

    public static JarvisNavigationIntent simple(JarvisNavigationIntent.Type type) {
        return new JarvisNavigationIntent(type, Optional.empty(), Optional.empty());
    }

    public static JarvisNavigationIntent named(JarvisNavigationIntent.Type type, String placeName) {
        return new JarvisNavigationIntent(type, Optional.ofNullable(placeName), Optional.empty());
    }

    public static JarvisNavigationIntent rememberAt(BlockPos position) {
        return new JarvisNavigationIntent(JarvisNavigationIntent.Type.REMEMBER_HOME_AT, Optional.empty(), Optional.of(position));
    }

    public static JarvisNavigationIntent rememberPlaceHere() {
        return simple(JarvisNavigationIntent.Type.REMEMBER_PLACE_HERE);
    }

    public static JarvisNavigationIntent rememberPlaceHere(String placeName) {
        return named(JarvisNavigationIntent.Type.REMEMBER_PLACE_HERE, placeName);
    }

    public static JarvisNavigationIntent rememberPlaceAt(String placeName, BlockPos position) {
        return new JarvisNavigationIntent(JarvisNavigationIntent.Type.REMEMBER_PLACE_AT, Optional.ofNullable(placeName), Optional.ofNullable(position));
    }

    public static JarvisNavigationIntent navigateTo(BlockPos position) {
        return new JarvisNavigationIntent(JarvisNavigationIntent.Type.NAVIGATE_COORDINATES, Optional.empty(), Optional.ofNullable(position));
    }

    public static JarvisNavigationIntent navigateTo(BlockPos position, JarvisNavigationIntent.TravelPace pace) {
        return new JarvisNavigationIntent(JarvisNavigationIntent.Type.NAVIGATE_COORDINATES, Optional.empty(), Optional.ofNullable(position), pace);
    }

    public JarvisNavigationIntent withPace(JarvisNavigationIntent.TravelPace pace) {
        return new JarvisNavigationIntent(this.type, this.placeName, this.coordinates, pace);
    }

    public enum TravelPace {
        NORMAL,
        FAST;
    }

    public enum Type {
        REMEMBER_HOME_HERE,
        REMEMBER_HOME_AT,
        REMEMBER_PLACE_HERE,
        REMEMBER_PLACE_AT,
        LIST_PLACES,
        REPORT_PLACE,
        NAVIGATE_PLACE,
        NAVIGATE_BEACON,
        NAVIGATE_COORDINATES,
        OPEN_AUTOPILOT_SCREEN,
        FORGET_PLACE,
        SET_HOME_FROM_PLACE,
        NAVIGATE_HOME,
        REPORT_HOME,
        CANCEL_NAVIGATION;
    }
}
