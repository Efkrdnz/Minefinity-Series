package net.efkrdnz.minefinityironman.suit.navigation;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.efkrdnz.minefinityironman.suit.FlightMode;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.efkrdnz.minefinityironman.suit.SuitState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class SuitAutopilot {
    private static final Map<UUID, SuitAutopilot.Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, SuitAutopilot.TerminalConfirmation> TERMINAL_CONFIRMATIONS = new ConcurrentHashMap<>();
    private static final int REQUIRED_FLIGHT_HARDWARE = 9;
    private static final int MAX_BLOCKED_TICKS = 100;
    private static final int MAX_UNLOADED_TICKS = 200;
    private static final int MAX_STALLED_TICKS = 400;
    private static final double MAX_ROUTE_DISTANCE = 4096.0;
    private static final double MIN_PROGRESS = 0.035;
    private static final double ROUTE_LOOKAHEAD_TICKS = 5.0;

    private SuitAutopilot() {
    }

    public static SuitAutopilot.StartResult start(
        ServerPlayer player, SuitState state, ResourceKey<Level> dimension, BlockPos destination, String destinationName
    ) {
        return start(player, state, dimension, destination, destinationName, SuitAutopilot.CruiseProfile.STANDARD);
    }

    public static SuitAutopilot.StartResult start(
        ServerPlayer player,
        SuitState state,
        ResourceKey<Level> dimension,
        BlockPos destination,
        String destinationName,
        SuitAutopilot.CruiseProfile cruiseProfile
    ) {
        Objects.requireNonNull(destination, "destination");
        return start(player, state, dimension, new Vec3(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5), destinationName, cruiseProfile);
    }

    public static SuitAutopilot.StartResult start(ServerPlayer player, SuitState state, ResourceKey<Level> dimension, Vec3 destination, String destinationName) {
        return start(player, state, dimension, destination, destinationName, SuitAutopilot.CruiseProfile.STANDARD);
    }

    public static SuitAutopilot.StartResult start(
        ServerPlayer player, SuitState state, ResourceKey<Level> dimension, Vec3 destination, String destinationName, SuitAutopilot.CruiseProfile cruiseProfile
    ) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(cruiseProfile, "cruiseProfile");
        if (player.isAlive() && !player.isSpectator()) {
            if (!player.level().dimension().equals(dimension)) {
                return SuitAutopilot.StartResult.rejected("Autopilot cannot navigate to a different dimension.");
            }

            if (IronManSuitAccess.meets(player, 9) && IronManSuitAccess.hasHelmet(player) && state.helmetClosed()) {
                if (state.reactorLoad() >= 95.0F) {
                    return SuitAutopilot.StartResult.rejected("Autopilot unavailable; reactor load is critical.");
                }

                boolean hasLeggings = IronManSuitAccess.hasLeggings(player);
                if (cruiseProfile == SuitAutopilot.CruiseProfile.MAXIMUM && !maximumCruiseAvailable(hasLeggings, state.reactorLoad())) {
                    return SuitAutopilot.StartResult.rejected(
                        !hasLeggings
                            ? "Maximum-speed autopilot requires the Iron Man leggings."
                            : "Maximum-speed autopilot unavailable; reactor load is too high."
                    );
                }

                if (!finite(destination)) {
                    return SuitAutopilot.StartResult.rejected("Autopilot rejected an invalid destination.");
                }

                ServerLevel level = player.serverLevel();
                BlockPos destinationBlock = BlockPos.containing(destination);
                if (destinationBlock.getY() > level.getMinBuildHeight()
                    && destinationBlock.getY() < level.getMaxBuildHeight() - 1
                    && level.getWorldBorder().isWithinBounds(destinationBlock)) {
                    String name = cleanName(destinationName, destinationBlock);
                    double maximumCruiseY = level.getMaxBuildHeight() - 4.0;
                    double cruiseAltitude = Math.min(maximumCruiseY, Math.max(Math.max(player.getY(), destination.y) + 10.0, player.getY() + 6.0));
                    double routeLength = player.position().distanceTo(destination);
                    if (routeLength > 4096.0) {
                        return SuitAutopilot.StartResult.rejected("Autopilot destination exceeds the 4096-block route limit.");
                    }

                    long startedAt = level.getGameTime();
                    long maximumDuration = Math.clamp(1200L + (long)Math.ceil(routeLength * 2.0), 1200L, 6000L);
                    UUID routeToken = UUID.randomUUID();
                    SuitAutopilot.Session session = new SuitAutopilot.Session(
                        routeToken, dimension, destination, name, cruiseAltitude, cruiseProfile, startedAt, startedAt + maximumDuration
                    );
                    AutopilotSteering.Guidance initialGuidance = AutopilotSteering.guide(
                        new AutopilotSteering.Input(
                            AutopilotPhase.TAKEOFF,
                            player.position(),
                            player.getDeltaMovement(),
                            destination,
                            cruiseAltitude,
                            player.onGround(),
                            session.cruiseSpeedCap()
                        )
                    );
                    if (!routeLoaded(level, player.position(), initialGuidance.velocity())) {
                        return SuitAutopilot.StartResult.rejected("Autopilot cannot start at the loaded-world boundary.");
                    }

                    if (chooseSafeVelocity(player, AutopilotPhase.TAKEOFF, initialGuidance.velocity()) == null) {
                        return SuitAutopilot.StartResult.rejected("Autopilot cannot find a clear launch path.");
                    }

                    SESSIONS.put(player.getUUID(), session);
                    state.endLandingAssist();
                    state.setFlightInput((byte)0, (byte)0, (byte)0, false);
                    state.setFlightMode(flightModeFor(cruiseProfile));
                    state.setFlightEnabled(true);
                    state.setAutopilotActive(true);
                    player.setSprinting(false);
                    String message = cruiseProfile == SuitAutopilot.CruiseProfile.MAXIMUM
                        ? "Maximum-speed autopilot engaged. Navigating to " + name + "."
                        : "Autopilot engaged. Navigating to " + name + ".";
                    return SuitAutopilot.StartResult.started(message, routeToken);
                } else {
                    return SuitAutopilot.StartResult.rejected("Autopilot destination is outside the world boundary.");
                }
            } else {
                return SuitAutopilot.StartResult.rejected("Autopilot requires the Iron Man chestplate, boots, and a closed helmet.");
            }
        } else {
            return SuitAutopilot.StartResult.rejected("Autopilot unavailable while the pilot is inactive.");
        }
    }

    public static SuitAutopilot.TickResult tick(ServerPlayer player, SuitState state) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(state, "state");
        SuitAutopilot.Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            if (state.autopilotActive()) {
                state.setAutopilotActive(false);
                player.setSprinting(false);
            }

            return SuitAutopilot.TickResult.inactive();
        } else {
            if (!state.autopilotActive()) {
                return terminate(player, state, session, AutopilotStopReason.FLIGHT_DISENGAGED, !state.flightEnabled(), false);
            }

            if (player.isAlive() && !player.isSpectator() && !player.isRemoved()) {
                if (!player.level().dimension().equals(session.dimension)) {
                    return terminate(player, state, session, AutopilotStopReason.DIMENSION_CHANGED, true, true);
                }

                if (!IronManSuitAccess.meets(player, 9)) {
                    return terminate(player, state, session, AutopilotStopReason.SUIT_UNAVAILABLE, true, true);
                }

                if (!IronManSuitAccess.hasHelmet(player) || !state.helmetClosed()) {
                    return terminate(player, state, session, AutopilotStopReason.SENSORS_UNAVAILABLE, false, true);
                }

                if (!state.flightEnabled()) {
                    return terminate(player, state, session, AutopilotStopReason.FLIGHT_DISENGAGED, true, false);
                }

                if (hasManualInput(state)) {
                    return terminate(player, state, session, AutopilotStopReason.MANUAL_OVERRIDE, false, false);
                }

                if (state.reactorLoad() >= 100.0F) {
                    return terminate(player, state, session, AutopilotStopReason.REACTOR_CRITICAL, false, true);
                }

                ServerLevel level = player.serverLevel();
                long gameTime = level.getGameTime();
                if (gameTime >= session.deadlineTick) {
                    return terminate(player, state, session, AutopilotStopReason.TIMED_OUT, false, true);
                }

                ensureNoGravity(player, state);
                player.fallDistance = 0.0F;
                String speedStatus = session.updateCruiseAvailability(player, state);
                AutopilotSteering.Guidance guidance = AutopilotSteering.guide(
                    new AutopilotSteering.Input(
                        session.phase,
                        player.position(),
                        player.getDeltaMovement(),
                        session.destination,
                        session.cruiseAltitude,
                        player.onGround(),
                        session.cruiseSpeedCap()
                    )
                );
                if (guidance.arrivalCandidate()) {
                    SuitAutopilot.LandingZone landingZone = inspectLandingZone(level, session.destination);
                    if (landingZone == SuitAutopilot.LandingZone.UNLOADED) {
                        return holdAtUnloadedBoundary(player, state, session);
                    } else {
                        return landingZone == SuitAutopilot.LandingZone.UNSAFE
                            ? terminate(player, state, session, AutopilotStopReason.UNSAFE_LANDING_ZONE, false, true)
                            : terminate(player, state, session, AutopilotStopReason.ARRIVED, true, true);
                    }
                } else {
                    if (guidance.phase() == AutopilotPhase.LANDING && session.phase != AutopilotPhase.LANDING) {
                        SuitAutopilot.LandingZone landingZone = inspectLandingZone(level, session.destination);
                        if (landingZone == SuitAutopilot.LandingZone.UNLOADED) {
                            return holdAtUnloadedBoundary(player, state, session);
                        }

                        if (landingZone == SuitAutopilot.LandingZone.UNSAFE) {
                            return terminate(player, state, session, AutopilotStopReason.UNSAFE_LANDING_ZONE, false, true);
                        }
                    }

                    if (guidance.phase() != session.phase) {
                        session.changePhase(guidance.phase(), player.position());
                    }

                    if (!routeLoaded(level, player.position(), guidance.velocity())) {
                        return holdAtUnloadedBoundary(player, state, session);
                    } else {
                        Vec3 safeVelocity = chooseSafeVelocity(player, session.phase, guidance.velocity());
                        if (safeVelocity == null) {
                            session.blockedTicks++;
                            player.setSprinting(false);
                            AutopilotMotionSync.apply(player, Vec3.ZERO);
                            return session.blockedTicks >= 100
                                ? terminate(player, state, session, AutopilotStopReason.ROUTE_BLOCKED, false, true)
                                : SuitAutopilot.TickResult.navigating(
                                    session.phase,
                                    !speedStatus.isEmpty()
                                        ? speedStatus
                                        : (session.blockedTicks == 1 ? "Autopilot holding; the route ahead is obstructed." : "")
                                );
                        } else {
                            boolean resumed = session.blockedTicks > 0 || session.unloadedTicks > 0;
                            session.blockedTicks = 0;
                            session.unloadedTicks = 0;
                            AutopilotMotionSync.apply(player, safeVelocity);
                            player.setSprinting(shouldSprint(session.maximumCruiseActive, session.phase, safeVelocity.lengthSqr()));
                            player.fallDistance = 0.0F;
                            state.addReactorLoadRuntime(session.reactorLoadPerTick());
                            double metric = AutopilotSteering.progressMetric(session.phase, player.position(), session.destination, session.cruiseAltitude);
                            return session.noteProgress(metric, gameTime)
                                ? terminate(player, state, session, AutopilotStopReason.NO_PROGRESS, false, true)
                                : SuitAutopilot.TickResult.navigating(
                                    session.phase, !speedStatus.isEmpty() ? speedStatus : (resumed ? "Route clear. Autopilot resuming." : "")
                                );
                        }
                    }
                }
            } else {
                return terminate(player, state, session, AutopilotStopReason.PLAYER_UNAVAILABLE, true, true);
            }
        }
    }

    public static SuitAutopilot.TickResult notifyManualInput(ServerPlayer player, SuitState state, byte forward, byte strafe, byte vertical, boolean boost) {
        SuitAutopilot.Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return SuitAutopilot.TickResult.inactive();
        } else if (session.manualOverride.accept(forward, strafe, vertical, boost) == AutopilotManualOverrideLatch.Decision.CONTINUE) {
            state.setFlightInput((byte)0, (byte)0, (byte)0, false);
            return SuitAutopilot.TickResult.navigating(session.phase);
        } else {
            return terminate(player, state, session, AutopilotStopReason.MANUAL_OVERRIDE, false, false);
        }
    }

    public static SuitAutopilot.TickResult cancel(ServerPlayer player, SuitState state) {
        SuitAutopilot.Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            state.setAutopilotActive(false);
            return SuitAutopilot.TickResult.inactive();
        } else {
            return terminate(player, state, session, AutopilotStopReason.USER_CANCELLED, false, true);
        }
    }

    public static void forget(ServerPlayer player, SuitState state) {
        SuitAutopilot.Session session = SESSIONS.remove(player.getUUID());
        TERMINAL_CONFIRMATIONS.remove(player.getUUID());
        state.setAutopilotActive(false);
        if (session != null) {
            state.clearBeacon();
            player.setSprinting(false);
            restoreGravity(player, state);
        }
    }

    public static boolean isActive(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    public static Optional<SuitAutopilot.Snapshot> snapshot(ServerPlayer player) {
        SuitAutopilot.Session session = SESSIONS.get(player.getUUID());
        return session == null
            ? Optional.empty()
            : Optional.of(
                new SuitAutopilot.Snapshot(
                    session.destinationName, session.dimension, session.destination, session.phase, player.position().distanceTo(session.destination)
                )
            );
    }

    public static String confirmationMessage(ServerPlayer player, SuitState state, UUID expectedRouteToken, String affirmativeMessage) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(expectedRouteToken, "expectedRouteToken");
        SuitAutopilot.Session active = SESSIONS.get(player.getUUID());
        SuitAutopilot.TerminalConfirmation terminal = TERMINAL_CONFIRMATIONS.get(player.getUUID());
        return resolveConfirmation(
            expectedRouteToken,
            affirmativeMessage,
            active != null && state.autopilotActive() ? active.routeToken : null,
            terminal == null ? null : terminal.routeToken,
            terminal == null ? "" : terminal.message
        );
    }

    static String resolveConfirmation(
        UUID expectedRouteToken, String affirmativeMessage, UUID activeRouteToken, UUID terminalRouteToken, String terminalMessage
    ) {
        if (expectedRouteToken.equals(activeRouteToken)) {
            return affirmativeMessage;
        } else {
            return expectedRouteToken.equals(terminalRouteToken) && terminalMessage != null && !terminalMessage.isBlank()
                ? terminalMessage
                : "Autopilot route changed before JARVIS could confirm it. Check the suit status and try again.";
        }
    }

    private static SuitAutopilot.TickResult terminate(
        ServerPlayer player, SuitState state, SuitAutopilot.Session session, AutopilotStopReason reason, boolean disableFlight, boolean controlledMovement
    ) {
        SESSIONS.remove(player.getUUID(), session);
        state.setAutopilotActive(false);
        player.setSprinting(false);
        state.clearBeacon();
        if (reason != AutopilotStopReason.MANUAL_OVERRIDE) {
            state.setFlightInput((byte)0, (byte)0, (byte)0, false);
        }

        if (disableFlight) {
            state.setFlightEnabled(false);
            state.endLandingAssist();
        } else if (state.flightEnabled()) {
            state.setFlightMode(FlightMode.HOVER);
        }

        if (controlledMovement) {
            AutopilotMotionSync.apply(player, Vec3.ZERO);
        }

        if (disableFlight) {
            restoreGravity(player, state);
        }

        String message = reason == AutopilotStopReason.ARRIVED ? "Arrived at " + session.destinationName + "." : reason.message();
        TERMINAL_CONFIRMATIONS.put(player.getUUID(), new SuitAutopilot.TerminalConfirmation(session.routeToken, message));
        return SuitAutopilot.TickResult.stopped(reason, session.phase, controlledMovement, message);
    }

    private static SuitAutopilot.TickResult holdAtUnloadedBoundary(ServerPlayer player, SuitState state, SuitAutopilot.Session session) {
        session.unloadedTicks++;
        player.setSprinting(false);
        AutopilotMotionSync.apply(player, Vec3.ZERO);
        return session.unloadedTicks >= 200
            ? terminate(player, state, session, AutopilotStopReason.ROUTE_UNLOADED, false, true)
            : SuitAutopilot.TickResult.navigating(session.phase, session.unloadedTicks == 1 ? "Autopilot holding at the loaded-world boundary." : "");
    }

    private static Vec3 chooseSafeVelocity(ServerPlayer player, AutopilotPhase phase, Vec3 desired) {
        if (phase == AutopilotPhase.LANDING && landingVelocitySafe(player, desired)) {
            return desired;
        }

        if (velocitySafe(player, desired)) {
            return desired;
        }

        Vec3 horizontal = new Vec3(desired.x, 0.0, desired.z);
        Vec3 heading = horizontal.lengthSqr() > 1.0E-6 ? horizontal.normalize() : player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        if (heading.lengthSqr() < 1.0E-6) {
            heading = new Vec3(0.0, 0.0, 1.0);
        }

        double horizontalSpeed = Math.min(0.3, Math.max(0.12, horizontal.length() * 0.55));
        Vec3 climb = heading.scale(horizontalSpeed).add(0.0, 0.28, 0.0);
        if (velocitySafe(player, climb)) {
            return clampToPhase(climb, phase);
        }

        Vec3 right = new Vec3(-heading.z, 0.0, heading.x);
        Vec3 rightBypass = right.scale(0.24).add(0.0, 0.1, 0.0);
        if (velocitySafe(player, rightBypass)) {
            return clampToPhase(rightBypass, phase);
        }

        Vec3 leftBypass = right.scale(-0.24).add(0.0, 0.1, 0.0);
        return velocitySafe(player, leftBypass) ? clampToPhase(leftBypass, phase) : null;
    }

    private static boolean landingVelocitySafe(ServerPlayer player, Vec3 desired) {
        Vec3 horizontal = new Vec3(desired.x, 0.0, desired.z);
        return horizontal.lengthSqr() < 1.0E-7 || velocitySafe(player, horizontal);
    }

    private static boolean velocitySafe(ServerPlayer player, Vec3 velocity) {
        if (velocity.lengthSqr() < 1.0E-8) {
            return true;
        }

        ServerLevel level = player.serverLevel();
        if (!routeLoaded(level, player.position(), velocity)) {
            return false;
        }

        if (!level.noCollision(player, player.getBoundingBox().move(velocity))) {
            return false;
        }

        Vec3 origin = player.getBoundingBox().getCenter();
        double lookahead = Math.max(1.25, velocity.length() * 5.0);
        Vec3 end = origin.add(velocity.normalize().scale(lookahead));
        HitResult hit = level.clip(new ClipContext(origin, end, Block.COLLIDER, Fluid.NONE, player));
        return hit.getType() == Type.MISS;
    }

    private static boolean routeLoaded(ServerLevel level, Vec3 position, Vec3 velocity) {
        Vec3 projected = position.add(velocity.scale(5.0));
        BlockPos projectedBlock = BlockPos.containing(projected);
        return projectedBlock.getY() >= level.getMinBuildHeight()
            && projectedBlock.getY() < level.getMaxBuildHeight()
            && level.getWorldBorder().isWithinBounds(projectedBlock)
            && chunkLoaded(level, projectedBlock);
    }

    public static boolean isSafeLandingPosition(ServerLevel level, BlockPos feetPosition) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(feetPosition, "feetPosition");
        return inspectLandingZone(level, new Vec3(feetPosition.getX() + 0.5, feetPosition.getY(), feetPosition.getZ() + 0.5)) == SuitAutopilot.LandingZone.SAFE;
    }

    private static SuitAutopilot.LandingZone inspectLandingZone(ServerLevel level, Vec3 destination) {
        BlockPos feet = BlockPos.containing(destination);
        BlockPos floor = feet.below();
        BlockPos head = feet.above();
        if (!landingWithinBounds(feet, level.getMinBuildHeight(), level.getMaxBuildHeight(), level.getWorldBorder().isWithinBounds(feet))) {
            return SuitAutopilot.LandingZone.UNSAFE;
        }

        if (chunkLoaded(level, feet) && chunkLoaded(level, floor) && chunkLoaded(level, head)) {
            BlockState floorState = level.getBlockState(floor);
            if (floorState.getFluidState().isEmpty() && floorState.isFaceSturdy(level, floor, Direction.UP) && !hazardousFloor(floorState)) {
                return clearBodyBlock(level, feet) && clearBodyBlock(level, head) ? SuitAutopilot.LandingZone.SAFE : SuitAutopilot.LandingZone.UNSAFE;
            } else {
                return SuitAutopilot.LandingZone.UNSAFE;
            }
        } else {
            return SuitAutopilot.LandingZone.UNLOADED;
        }
    }

    static boolean landingWithinBounds(BlockPos feet, int minimumBuildHeight, int maximumBuildHeight, boolean withinWorldBorder) {
        Objects.requireNonNull(feet, "feet");
        return withinWorldBorder && feet.getY() > minimumBuildHeight && feet.getY() < maximumBuildHeight - 1;
    }

    private static boolean clearBodyBlock(ServerLevel level, BlockPos position) {
        BlockState state = level.getBlockState(position);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, position).isEmpty();
    }

    private static boolean hazardousFloor(BlockState state) {
        return state.is(Blocks.MAGMA_BLOCK)
            || state.is(Blocks.CACTUS)
            || state.is(Blocks.CAMPFIRE)
            || state.is(Blocks.SOUL_CAMPFIRE)
            || state.is(Blocks.FIRE)
            || state.is(Blocks.SOUL_FIRE)
            || state.is(Blocks.POWDER_SNOW)
            || state.is(Blocks.SWEET_BERRY_BUSH)
            || state.is(Blocks.WITHER_ROSE);
    }

    private static boolean chunkLoaded(ServerLevel level, BlockPos position) {
        return level.getChunkSource().hasChunk(position.getX() >> 4, position.getZ() >> 4);
    }

    private static Vec3 clampToPhase(Vec3 velocity, AutopilotPhase phase) {
        double maximum = AutopilotSteering.speedCap(phase);
        return velocity.lengthSqr() <= maximum * maximum ? velocity : velocity.normalize().scale(maximum);
    }

    private static boolean hasManualInput(SuitState state) {
        return state.forwardInput() != 0 || state.strafeInput() != 0 || state.verticalInput() != 0 || state.boostInput();
    }

    private static boolean finite(Vec3 value) {
        return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    static boolean maximumCruiseAvailable(boolean hasLeggings, float reactorLoad) {
        return hasLeggings && reactorLoad < 90.0F;
    }

    static FlightMode flightModeFor(SuitAutopilot.CruiseProfile cruiseProfile) {
        return cruiseProfile == SuitAutopilot.CruiseProfile.MAXIMUM ? FlightMode.CRUISE : FlightMode.HOVER;
    }

    static boolean shouldSprint(boolean maximumCruiseActive, AutopilotPhase phase, double velocityLengthSquared) {
        return maximumCruiseActive && phase == AutopilotPhase.CRUISE && Double.isFinite(velocityLengthSquared) && velocityLengthSquared > 0.04;
    }

    private static String cleanName(String name, BlockPos position) {
        String cleaned = name == null ? "" : name.strip().replaceAll("[\\p{Cntrl}]", "");
        if (cleaned.isBlank()) {
            cleaned = "destination " + position.toShortString();
        }

        return cleaned.length() <= 48 ? cleaned : cleaned.substring(0, 48);
    }

    private static void ensureNoGravity(ServerPlayer player, SuitState state) {
        if (!state.suitChangedNoGravity()) {
            state.markNoGravityChanged(player.isNoGravity());
        }

        player.setNoGravity(true);
    }

    private static void restoreGravity(ServerPlayer player, SuitState state) {
        if (state.suitChangedNoGravity()) {
            player.setNoGravity(state.previousNoGravity());
            state.clearNoGravityChanged();
        }
    }

    public enum CruiseProfile {
        STANDARD,
        MAXIMUM;
    }

    private enum LandingZone {
        SAFE,
        UNSAFE,
        UNLOADED;
    }

    private static final class Session {
        private final UUID routeToken;
        private final ResourceKey<Level> dimension;
        private final Vec3 destination;
        private final String destinationName;
        private final double cruiseAltitude;
        private final long deadlineTick;
        private boolean maximumCruiseActive;
        private AutopilotPhase phase = AutopilotPhase.TAKEOFF;
        private double bestProgress = Double.POSITIVE_INFINITY;
        private long lastProgressTick;
        private int blockedTicks;
        private int unloadedTicks;
        private final AutopilotManualOverrideLatch manualOverride = new AutopilotManualOverrideLatch();

        private Session(
            UUID routeToken,
            ResourceKey<Level> dimension,
            Vec3 destination,
            String destinationName,
            double cruiseAltitude,
            SuitAutopilot.CruiseProfile cruiseProfile,
            long startedAt,
            long deadlineTick
        ) {
            this.routeToken = routeToken;
            this.dimension = dimension;
            this.destination = destination;
            this.destinationName = destinationName;
            this.cruiseAltitude = cruiseAltitude;
            this.maximumCruiseActive = cruiseProfile == SuitAutopilot.CruiseProfile.MAXIMUM;
            this.deadlineTick = deadlineTick;
            this.lastProgressTick = startedAt;
        }

        private double cruiseSpeedCap() {
            return this.maximumCruiseActive ? 1.4 : 0.72;
        }

        private float reactorLoadPerTick() {
            if (this.phase != AutopilotPhase.CRUISE) {
                return 0.06F;
            } else {
                return this.maximumCruiseActive ? 0.9F : 0.12F;
            }
        }

        private String updateCruiseAvailability(ServerPlayer player, SuitState state) {
            if (this.maximumCruiseActive && !SuitAutopilot.maximumCruiseAvailable(IronManSuitAccess.hasLeggings(player), state.reactorLoad())) {
                this.maximumCruiseActive = false;
                return "Maximum-speed cruise unavailable; autopilot reduced to standard speed.";
            } else {
                return "";
            }
        }

        private void changePhase(AutopilotPhase phase, Vec3 position) {
            this.phase = phase;
            this.bestProgress = AutopilotSteering.progressMetric(phase, position, this.destination, this.cruiseAltitude);
            this.lastProgressTick = Long.MIN_VALUE;
        }

        private boolean noteProgress(double metric, long gameTime) {
            if (this.lastProgressTick == Long.MIN_VALUE) {
                this.lastProgressTick = gameTime;
                this.bestProgress = metric;
                return false;
            }

            if (metric <= this.bestProgress - 0.035) {
                this.bestProgress = metric;
                this.lastProgressTick = gameTime;
            }

            return gameTime - this.lastProgressTick >= 400L;
        }
    }

    public record Snapshot(String destinationName, ResourceKey<Level> dimension, Vec3 destination, AutopilotPhase phase, double distance) {
    }

    public record StartResult(boolean started, String message, Optional<UUID> routeToken) {
        private static SuitAutopilot.StartResult started(String message, UUID routeToken) {
            return new SuitAutopilot.StartResult(true, message, Optional.of(routeToken));
        }

        private static SuitAutopilot.StartResult rejected(String message) {
            return new SuitAutopilot.StartResult(false, message, Optional.empty());
        }
    }

    private record TerminalConfirmation(UUID routeToken, String message) {
    }

    public record TickResult(SuitAutopilot.TickStatus status, AutopilotPhase phase, AutopilotStopReason reason, boolean controlledMovement, String message) {
        private static SuitAutopilot.TickResult inactive() {
            return new SuitAutopilot.TickResult(SuitAutopilot.TickStatus.INACTIVE, null, null, false, "Autopilot is not active.");
        }

        private static SuitAutopilot.TickResult navigating(AutopilotPhase phase) {
            return new SuitAutopilot.TickResult(SuitAutopilot.TickStatus.NAVIGATING, phase, null, true, "");
        }

        private static SuitAutopilot.TickResult navigating(AutopilotPhase phase, String message) {
            return new SuitAutopilot.TickResult(SuitAutopilot.TickStatus.NAVIGATING, phase, null, true, message == null ? "" : message);
        }

        private static SuitAutopilot.TickResult stopped(AutopilotStopReason reason, AutopilotPhase phase, boolean controlledMovement) {
            return stopped(reason, phase, controlledMovement, reason.message());
        }

        private static SuitAutopilot.TickResult stopped(AutopilotStopReason reason, AutopilotPhase phase, boolean controlledMovement, String message) {
            return new SuitAutopilot.TickResult(SuitAutopilot.TickStatus.STOPPED, phase, reason, controlledMovement, message);
        }

        public boolean active() {
            return this.status == SuitAutopilot.TickStatus.NAVIGATING;
        }

        public boolean terminal() {
            return this.status == SuitAutopilot.TickStatus.STOPPED;
        }
    }

    public enum TickStatus {
        INACTIVE,
        NAVIGATING,
        STOPPED;
    }
}
