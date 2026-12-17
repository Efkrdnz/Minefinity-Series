package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.efkrdnz.minefinityironman.jarvis.JarvisSuitAccess;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitStateManager;
import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

public final class JarvisNavigationCommandExecutor {
    private JarvisNavigationCommandExecutor() {
    }

    public static JarvisNavigationCommandExecutor.ScheduledExecution schedule(
        MinecraftServer server, UUID playerId, JarvisNavigationIntent intent, JarvisNavigationOrigin origin
    ) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(origin, "origin");
        JarvisNavigationCommandExecutor.ScheduledExecution scheduled = new JarvisNavigationCommandExecutor.ScheduledExecution();
        server.execute(() -> {
            if (scheduled.begin()) {
                try {
                    ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                    if (player == null) {
                        scheduled.complete(new JarvisNavigationCommandExecutor.ExecutionResult("Navigation command cancelled. The wearer is offline."));
                        return;
                    }

                    if (!JarvisSuitAccess.isAuthorized(player)) {
                        scheduled.complete(new JarvisNavigationCommandExecutor.ExecutionResult("JARVIS is offline. Equip the Iron Man Chestplate."));
                        return;
                    }

                    SuitState state = SuitStateManager.get(player);
                    JarvisNavigationCommandExecutor.ExecutionResult result = execute(player, state, intent, origin);
                    SuitStateManager.save(player, state);
                    SuitController.sync(player, state, true);
                    if (!result.response().isBlank()) {
                        SuitController.status(player, result.response());
                    }

                    scheduled.complete(result);
                } catch (RuntimeException exception) {
                    scheduled.completeExceptionally(exception);
                }
            }
        });
        return scheduled;
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult execute(
        ServerPlayer player, SuitState state, JarvisNavigationIntent intent, JarvisNavigationOrigin origin
    ) {
        return switch (intent.type()) {
            case REMEMBER_HOME_HERE -> JarvisNavigationCommandExecutor.ExecutionResult.plain(rememberHome(player, origin, origin.position()));
            case REMEMBER_HOME_AT -> JarvisNavigationCommandExecutor.ExecutionResult.plain(rememberHome(player, origin, intent.coordinates().orElseThrow()));
            case REMEMBER_PLACE_HERE -> JarvisNavigationCommandExecutor.ExecutionResult.plain(
                rememberPlace(player, origin, intent.placeName(), origin.position())
            );
            case REMEMBER_PLACE_AT -> JarvisNavigationCommandExecutor.ExecutionResult.plain(
                rememberPlace(player, origin, intent.placeName(), intent.coordinates().orElseThrow())
            );
            case LIST_PLACES -> JarvisNavigationCommandExecutor.ExecutionResult.plain(listPlaces(player));
            case REPORT_PLACE -> JarvisNavigationCommandExecutor.ExecutionResult.plain(reportPlace(player, intent.placeName().orElseThrow()));
            case NAVIGATE_PLACE -> navigatePlace(player, state, intent.placeName().orElseThrow(), intent.pace());
            case NAVIGATE_BEACON -> navigateBeacon(player, state, intent.pace());
            case NAVIGATE_COORDINATES -> navigateCoordinates(player, state, origin, intent.coordinates().orElseThrow(), intent.pace());
            case OPEN_AUTOPILOT_SCREEN -> JarvisNavigationCommandExecutor.ExecutionResult.plain(JarvisAutopilotScreenService.open(player));
            case FORGET_PLACE -> JarvisNavigationCommandExecutor.ExecutionResult.plain(forgetPlace(player, intent.placeName().orElseThrow()));
            case SET_HOME_FROM_PLACE -> JarvisNavigationCommandExecutor.ExecutionResult.plain(setHomeFromPlace(player, intent.placeName().orElseThrow()));
            case NAVIGATE_HOME -> navigateHome(player, state, intent.pace());
            case REPORT_HOME -> JarvisNavigationCommandExecutor.ExecutionResult.plain(reportHome(player));
            case CANCEL_NAVIGATION -> JarvisNavigationCommandExecutor.ExecutionResult.plain(cancelNavigation(player, state));
        };
    }

    private static String rememberHome(ServerPlayer player, JarvisNavigationOrigin origin, BlockPos position) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Home memory unavailable; the Iron Man helmet is required.";
        }

        String invalid = validateOriginPosition(player, origin.dimension(), position);
        if (!invalid.isEmpty()) {
            return invalid;
        }

        JarvisPlayerMemory.HomeSaveResult result = JarvisPlayerMemory.saveHome(player, origin.dimension(), position);

        return switch (result.status()) {
            case CREATED -> "Home Base saved at " + locationText(result.home().location()) + ".";
            case UPDATED -> "Home Base updated to " + locationText(result.home().location()) + ".";
            case UNCHANGED -> "Home Base is already saved at " + locationText(result.home().location()) + ".";
            case UNSUPPORTED_FORMAT -> unsupportedMemoryMessage();
        };
    }

    private static String rememberPlace(ServerPlayer player, JarvisNavigationOrigin origin, Optional<String> requestedName, BlockPos position) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Place memory unavailable; the Iron Man helmet is required.";
        }

        String invalid = validateOriginPosition(player, origin.dimension(), position);
        if (!invalid.isEmpty()) {
            return invalid;
        }

        JarvisPlayerMemory.PlaceSaveResult result = requestedName.isPresent()
            ? JarvisPlayerMemory.savePlace(player, requestedName.get(), origin.dimension(), position)
            : JarvisPlayerMemory.saveAutomaticPlace(player, origin.dimension(), position);
        String name = readableName(result.name());

        return switch (result.status()) {
            case CREATED -> "Saved this place as " + name + " at " + locationText(result.location()) + ".";
            case UPDATED -> name + " updated to " + locationText(result.location()) + ".";
            case UNCHANGED -> name + " is already saved at " + locationText(result.location()) + ".";
            case ALREADY_SAVED -> "This place is already saved as " + name + ".";
            case CAPACITY_REACHED -> "Place memory is full. Forget a saved place before adding another.";
            case UNSUPPORTED_FORMAT -> unsupportedMemoryMessage();
        };
    }

    private static String listPlaces(ServerPlayer player) {
        if (JarvisPlayerMemory.hasUnsupportedFormat(player)) {
            return unsupportedMemoryMessage();
        }

        Optional<JarvisPlayerMemory.HomeLocation> home = JarvisPlayerMemory.getHome(player);
        List<JarvisPlayerMemory.SavedPlace> places = JarvisPlayerMemory.listPlaces(player);
        int total = places.size() + (home.isPresent() ? 1 : 0);
        if (total == 0) {
            return "No places are stored. Say, remember this place as workshop.";
        }

        StringBuilder response = new StringBuilder("Stored places: ");
        int shown = 0;
        if (home.isPresent()) {
            response.append("Home Base");
            shown++;
        }

        for (JarvisPlayerMemory.SavedPlace place : places) {
            String name = readableName(place.name());
            int suffixReserve = 24;
            if (response.length() + name.length() + 2 + suffixReserve > 150) {
                break;
            }

            if (shown > 0) {
                response.append(", ");
            }

            response.append(name);
            shown++;
        }

        int remaining = total - shown;
        if (remaining > 0) {
            response.append(", plus ").append(remaining).append(" more");
        }

        return response.append('.').toString();
    }

    private static String reportPlace(ServerPlayer player, String requestedName) {
        return JarvisPlayerMemory.hasUnsupportedFormat(player)
            ? unsupportedMemoryMessage()
            : JarvisPlayerMemory.getPlace(player, requestedName)
                .map(place -> readableName(place.name()) + " is at " + locationText(place.location()) + ".")
                .orElse("No saved place named " + readableName(requestedName) + " was found.");
    }

    private static String forgetPlace(ServerPlayer player, String requestedName) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Place memory unavailable; the Iron Man helmet is required.";
        }

        Optional<JarvisPlayerMemory.SavedPlace> existing = JarvisPlayerMemory.getPlace(player, requestedName);
        JarvisPlayerMemory.ForgetPlaceStatus result = JarvisPlayerMemory.forgetPlace(player, requestedName);

        return switch (result) {
            case REMOVED -> "Forgot " + (String)existing.<String>map(place -> readableName(place.name())).orElseGet(() -> readableName(requestedName)) + ".";
            case NOT_FOUND -> "No saved place named " + readableName(requestedName) + " was found.";
            case UNSUPPORTED_FORMAT -> unsupportedMemoryMessage();
        };
    }

    private static String setHomeFromPlace(ServerPlayer player, String requestedName) {
        if (!IronManSuitAccess.hasHelmet(player)) {
            return "Home memory unavailable; the Iron Man helmet is required.";
        }

        if (JarvisPlayerMemory.hasUnsupportedFormat(player)) {
            return unsupportedMemoryMessage();
        }

        Optional<JarvisPlayerMemory.SavedPlace> place = JarvisPlayerMemory.getPlace(player, requestedName);
        if (place.isEmpty()) {
            return "No saved place named " + readableName(requestedName) + " was found.";
        }

        JarvisPlayerMemory.HomeSaveResult result = JarvisPlayerMemory.saveHome(player, place.get().dimension(), place.get().position());
        return result.status() == JarvisPlayerMemory.HomeSaveStatus.UNSUPPORTED_FORMAT
            ? unsupportedMemoryMessage()
            : "Home Base "
                + (result.status() == JarvisPlayerMemory.HomeSaveStatus.UNCHANGED ? "already points to " : "now points to ")
                + readableName(place.get().name())
                + ".";
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigateHome(ServerPlayer player, SuitState state, JarvisNavigationIntent.TravelPace pace) {
        if (JarvisPlayerMemory.hasUnsupportedFormat(player)) {
            return JarvisNavigationCommandExecutor.ExecutionResult.plain(unsupportedMemoryMessage());
        }

        Optional<JarvisPlayerMemory.HomeLocation> optionalHome = JarvisPlayerMemory.getHome(player);
        return optionalHome.isEmpty()
            ? JarvisNavigationCommandExecutor.ExecutionResult.plain("No Home Base is stored. Say, change my home base to here.")
            : navigateLocation(player, state, "Home Base", optionalHome.get().location(), pace);
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigatePlace(
        ServerPlayer player, SuitState state, String requestedName, JarvisNavigationIntent.TravelPace pace
    ) {
        if (JarvisPlayerMemory.hasUnsupportedFormat(player)) {
            return JarvisNavigationCommandExecutor.ExecutionResult.plain(unsupportedMemoryMessage());
        }

        Optional<JarvisPlayerMemory.SavedPlace> place = JarvisPlayerMemory.getPlace(player, requestedName);
        return place.isEmpty()
            ? JarvisNavigationCommandExecutor.ExecutionResult.plain("No saved place named " + readableName(requestedName) + " was found.")
            : navigateLocation(player, state, readableName(place.get().name()), place.get().location(), pace);
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigateBeacon(ServerPlayer player, SuitState state, JarvisNavigationIntent.TravelPace pace) {
        if (!state.beaconActive()) {
            return JarvisNavigationCommandExecutor.ExecutionResult.plain("No navigation beacon is active. Set one through the suit interface first.");
        } else if (!state.beaconIn(player.level().dimension())) {
            state.clearBeacon();
            return JarvisNavigationCommandExecutor.ExecutionResult.plain("The navigation beacon belongs to another dimension and was cleared.");
        } else {
            return navigateCurrentPosition(player, state, "Navigation Beacon", new BlockPos(state.beaconX(), state.beaconY(), state.beaconZ()), pace);
        }
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigateCoordinates(
        ServerPlayer player, SuitState state, JarvisNavigationOrigin origin, BlockPos destination, JarvisNavigationIntent.TravelPace pace
    ) {
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, origin.dimension());
        if (!player.level().dimension().equals(dimension)) {
            return JarvisNavigationCommandExecutor.ExecutionResult.plain(
                "You changed dimensions while JARVIS processed that request. No autopilot route was started."
            );
        }

        String invalid = validateNavigationPosition(player, dimension, destination);
        return !invalid.isEmpty()
            ? JarvisNavigationCommandExecutor.ExecutionResult.plain(invalid)
            : navigatePosition(player, state, dimension, "coordinates " + destination.toShortString(), destination, pace);
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigateLocation(
        ServerPlayer player, SuitState state, String name, JarvisPlayerMemory.StoredLocation location, JarvisNavigationIntent.TravelPace pace
    ) {
        return !player.level().dimension().location().equals(location.dimension())
            ? JarvisNavigationCommandExecutor.ExecutionResult.plain(
                name + " is in " + readableDimension(location.dimension()) + ". Autopilot cannot cross dimensions; enter that dimension and ask again."
            )
            : navigateCurrentPosition(player, state, name, location.position(), pace);
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigateCurrentPosition(
        ServerPlayer player, SuitState state, String name, BlockPos destination, JarvisNavigationIntent.TravelPace pace
    ) {
        return navigatePosition(player, state, player.level().dimension(), name, destination, pace);
    }

    private static JarvisNavigationCommandExecutor.ExecutionResult navigatePosition(
        ServerPlayer player, SuitState state, ResourceKey<Level> dimension, String name, BlockPos destination, JarvisNavigationIntent.TravelPace pace
    ) {
        SuitAutopilot.StartResult result = SuitAutopilot.start(player, state, dimension, destination, name, cruiseProfile(pace));
        if (result.started()) {
            state.setHelmetVision(true);
            state.setBeacon(dimension, destination.getX(), destination.getY(), destination.getZ());
        }

        return new JarvisNavigationCommandExecutor.ExecutionResult(result.message(), result.routeToken());
    }

    private static String reportHome(ServerPlayer player) {
        return JarvisPlayerMemory.hasUnsupportedFormat(player)
            ? unsupportedMemoryMessage()
            : JarvisPlayerMemory.getHome(player)
                .map(home -> "Home Base is at " + locationText(home.location()) + ".")
                .orElse("No Home Base is stored. Say, change my home base to here.");
    }

    private static String cancelNavigation(ServerPlayer player, SuitState state) {
        SuitAutopilot.TickResult result = SuitAutopilot.cancel(player, state);
        return result.terminal() ? result.message() : "Autopilot is not active.";
    }

    private static String validateOriginPosition(ServerPlayer player, ResourceLocation dimension, BlockPos position) {
        ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, dimension);
        ServerLevel level = player.getServer().getLevel(dimensionKey);
        if (level == null) {
            return "That dimension is unavailable; no location was saved.";
        } else if (position.getY() < level.getMinBuildHeight() || position.getY() >= level.getMaxBuildHeight()) {
            return "Those coordinates are outside that dimension's build height.";
        } else {
            return !level.getWorldBorder().isWithinBounds(position) ? "Those coordinates are outside that dimension's world border." : "";
        }
    }

    static SuitAutopilot.CruiseProfile cruiseProfile(JarvisNavigationIntent.TravelPace pace) {
        return pace == JarvisNavigationIntent.TravelPace.FAST ? SuitAutopilot.CruiseProfile.MAXIMUM : SuitAutopilot.CruiseProfile.STANDARD;
    }

    private static String validateNavigationPosition(ServerPlayer player, ResourceKey<Level> dimension, BlockPos position) {
        ServerLevel level = player.getServer().getLevel(dimension);
        if (level == null) {
            return "That dimension is unavailable; no autopilot route was started.";
        } else if (position.getY() <= level.getMinBuildHeight() || position.getY() >= level.getMaxBuildHeight() - 1) {
            return "Those navigation coordinates are outside that dimension's build height.";
        } else {
            return !level.getWorldBorder().isWithinBounds(position) ? "Those navigation coordinates are outside that dimension's world border." : "";
        }
    }

    private static String locationText(JarvisPlayerMemory.StoredLocation location) {
        return location.position().toShortString() + " in " + readableDimension(location.dimension());
    }

    private static String readableName(String name) {
        if (name != null && !name.isBlank()) {
            String cleaned = name.strip();
            return Character.toUpperCase(cleaned.charAt(0)) + cleaned.substring(1);
        } else {
            return "that place";
        }
    }

    private static String unsupportedMemoryMessage() {
        return "JARVIS memory belongs to a newer mod version and was left unchanged.";
    }

    private static String readableDimension(ResourceLocation dimension) {
        if (dimension == null) {
            return "that dimension";
        }

        String path = readableWords(dimension.getPath());
        return dimension.getNamespace().equals("minecraft") ? path : readableWords(dimension.getNamespace()) + " " + path;
    }

    private static String readableWords(String value) {
        if (value != null && !value.isBlank()) {
            String words = value.replace('_', ' ').replace('-', ' ').toLowerCase(Locale.ROOT);
            return Character.toUpperCase(words.charAt(0)) + words.substring(1);
        } else {
            return "Unknown";
        }
    }

    public record ExecutionResult(String response, Optional<UUID> routeToken) {
        public ExecutionResult(String response) {
            this(response, Optional.empty());
        }

        private static JarvisNavigationCommandExecutor.ExecutionResult plain(String response) {
            return new JarvisNavigationCommandExecutor.ExecutionResult(response);
        }
    }

    public static final class ScheduledExecution {
        private final CompletableFuture<JarvisNavigationCommandExecutor.ExecutionResult> future = new CompletableFuture<>();
        private boolean started;
        private boolean cancelled;

        synchronized boolean begin() {
            if (this.cancelled) {
                return false;
            }

            this.started = true;
            return true;
        }

        public synchronized boolean cancelBeforeStart() {
            if (this.started) {
                return false;
            }

            this.cancelled = true;
            this.future.cancel(false);
            return true;
        }

        public CompletableFuture<JarvisNavigationCommandExecutor.ExecutionResult> future() {
            return this.future;
        }

        void complete(JarvisNavigationCommandExecutor.ExecutionResult result) {
            this.future.complete(result);
        }

        private void completeExceptionally(RuntimeException exception) {
            this.future.completeExceptionally(exception);
        }
    }
}
