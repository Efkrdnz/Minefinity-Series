package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.efkrdnz.minefinityironman.jarvis.JarvisSuitAccess;
import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationPayload;
import net.efkrdnz.minefinityironman.network.jarvis.OpenAutopilotScreenPayload;
import net.efkrdnz.minefinityironman.suit.SuitController;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.efkrdnz.minefinityironman.suit.SuitStateManager;
import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class JarvisAutopilotScreenService {
    private JarvisAutopilotScreenService() {
    }

    public static String open(ServerPlayer player) {
        if (JarvisPlayerMemory.hasUnsupportedFormat(player)) {
            return "JARVIS memory belongs to a newer mod version and cannot be displayed.";
        }

        ResourceLocation dimension = player.level().dimension().location();
        BlockPos current = player.blockPosition();
        List<OpenAutopilotScreenPayload.SavedDestination> destinations = destinationsForDimension(
            dimension, JarvisPlayerMemory.getHome(player), JarvisPlayerMemory.listPlaces(player)
        );
        PacketDistributor.sendToPlayer(player, new OpenAutopilotScreenPayload(dimension, current.getX(), current.getY(), current.getZ(), destinations));
        return destinations.isEmpty()
            ? "Autopilot interface opened. Enter destination coordinates."
            : "Autopilot interface opened with " + destinations.size() + (destinations.size() == 1 ? " saved destination." : " saved destinations.");
    }

    public static JarvisAutopilotScreenService.NavigationResult navigate(ServerPlayer player, AutopilotDestinationPayload request) {
        if (!JarvisSuitAccess.isAuthorized(player)) {
            return rejected("JARVIS is offline. Equip the Iron Man Chestplate.");
        }

        ResourceLocation currentDimension = player.level().dimension().location();
        if (!currentDimension.equals(request.dimension())) {
            return rejected("The dimension changed while the route screen was open. Open it again.");
        }

        BlockPos destination = new BlockPos(request.x(), request.y(), request.z());
        if (!JarvisHomeMemory.isValidPosition(destination)) {
            return rejected("Those navigation coordinates are outside Minecraft's coordinate limits.");
        }

        ServerLevel level = player.serverLevel();
        if (destination.getY() <= level.getMinBuildHeight() || destination.getY() >= level.getMaxBuildHeight() - 1) {
            return rejected("Those navigation coordinates are outside this dimension's build height.");
        }

        if (!level.getWorldBorder().isWithinBounds(destination)) {
            return rejected("Those navigation coordinates are outside this dimension's world border.");
        }

        String destinationName = matchingDestinationName(player, currentDimension, destination).orElse("coordinates " + destination.toShortString());
        SuitState state = SuitStateManager.get(player);
        SuitAutopilot.CruiseProfile profile = request.maximumSpeed() ? SuitAutopilot.CruiseProfile.MAXIMUM : SuitAutopilot.CruiseProfile.STANDARD;
        SuitAutopilot.StartResult result = SuitAutopilot.start(player, state, player.level().dimension(), destination, destinationName, profile);
        if (result.started()) {
            state.setHelmetVision(true);
            state.setBeacon(player.level().dimension(), destination.getX(), destination.getY(), destination.getZ());
        }

        SuitStateManager.save(player, state);
        SuitController.sync(player, state, true);
        SuitController.status(player, result.message());
        return new JarvisAutopilotScreenService.NavigationResult(result.started(), result.message());
    }

    static List<OpenAutopilotScreenPayload.SavedDestination> destinationsForDimension(
        ResourceLocation dimension, Optional<JarvisPlayerMemory.HomeLocation> home, List<JarvisPlayerMemory.SavedPlace> places
    ) {
        List<OpenAutopilotScreenPayload.SavedDestination> destinations = new ArrayList<>();
        home.filter(saved -> saved.dimension().equals(dimension)).ifPresent(saved -> destinations.add(destination("Home Base", saved.position(), true)));
        if (places != null) {
            for (JarvisPlayerMemory.SavedPlace place : places) {
                if (place != null && place.dimension().equals(dimension)) {
                    destinations.add(destination(place.name(), place.position(), false));
                }

                if (destinations.size() >= 129) {
                    break;
                }
            }
        }

        return List.copyOf(destinations);
    }

    private static Optional<String> matchingDestinationName(ServerPlayer player, ResourceLocation dimension, BlockPos destination) {
        return destinationsForDimension(dimension, JarvisPlayerMemory.getHome(player), JarvisPlayerMemory.listPlaces(player))
            .stream()
            .filter(saved -> saved.x() == destination.getX() && saved.y() == destination.getY() && saved.z() == destination.getZ())
            .map(OpenAutopilotScreenPayload.SavedDestination::name)
            .findFirst();
    }

    private static OpenAutopilotScreenPayload.SavedDestination destination(String name, BlockPos position, boolean home) {
        return new OpenAutopilotScreenPayload.SavedDestination(name, position.getX(), position.getY(), position.getZ(), home);
    }

    private static JarvisAutopilotScreenService.NavigationResult rejected(String message) {
        return new JarvisAutopilotScreenService.NavigationResult(false, message);
    }

    public record NavigationResult(boolean started, String message) {
    }
}
