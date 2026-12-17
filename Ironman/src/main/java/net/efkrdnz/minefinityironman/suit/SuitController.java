package net.efkrdnz.minefinityironman.suit;

import java.util.List;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.navigation.SuitAutopilot;
import net.efkrdnz.minefinityironman.suit.weapon.IronManWeaponAccess;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponRuntime;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponTrigger;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SuitController {
    private static final ResourceLocation SPRINT_ASSIST_ID = ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "sprint_assist");
    private static final AttributeModifier SPRINT_ASSIST_MODIFIER = new AttributeModifier(SPRINT_ASSIST_ID, 0.25, Operation.ADD_MULTIPLIED_TOTAL);
    private static final int NIGHT_VISION_DURATION_TICKS = 320;
    private static final int NIGHT_VISION_REFRESH_TICKS = 240;

    private SuitController() {
    }

    public static void tickServer(ServerPlayer player) {
        SuitState state = SuitStateManager.getIfPresent(player);
        boolean hasChest = IronManSuitAccess.hasChestplate(player);
        if (state != null || hasChest) {
            if (state == null) {
                state = SuitStateManager.get(player);
            }

            IronManWeaponAccess.tickIssuedWeapon(player, state);
            if (!IronManSuitAccess.hasHelmet(player) || !state.helmetClosed()) {
                if (state.helmetVision()) {
                    state.setHelmetVision(false);
                }

                if (state.zoomEnabled()) {
                    state.setZoomEnabled(false);
                }

                if (state.lockedTargetId() >= 0 || state.lockCandidateId() >= 0) {
                    state.clearLock();
                }
            }

            if (state.flightEnabled() && (!hasChest || !IronManSuitAccess.hasBoots(player))) {
                state.setFlightEnabled(false);
            }

            if (state.flightEnabled() && state.flightMode() == FlightMode.CRUISE && !IronManSuitAccess.hasLeggings(player)) {
                state.setFlightMode(FlightMode.HOVER);
            }

            if (state.beaconActive() && !state.beaconIn(player.level().dimension())) {
                state.clearBeacon();
            }

            SuitAutopilot.TickResult autopilot = SuitAutopilot.tick(player, state);
            if (autopilot.status() != SuitAutopilot.TickStatus.INACTIVE && !autopilot.message().isBlank()) {
                status(player, autopilot.message());
            }

            if (!autopilot.controlledMovement()) {
                if (state.flightEnabled()) {
                    tickFlight(player, state);
                } else if (state.landingAssistActive() && hasChest && IronManSuitAccess.hasBoots(player)) {
                    tickLandingAssist(player, state);
                } else {
                    if (state.landingAssistActive()) {
                        state.endLandingAssist();
                    }

                    restoreGravity(player, state);
                }
            }

            if (hasChest) {
                tickGroundSystems(player, state);
            } else {
                removeSprintAssist(player);
            }

            tickNightVision(player, state, hasChest);
            state.tickWeaponCooldowns();
            SuitWeaponRuntime.tick(player, state);
            if (hasChest) {
                SuitTargeting.tick(player, state);
            }

            if (state.helmetVision() && player.tickCount % 5 == 0) {
                SuitTargeting.sendSnapshot(player, state);
            }

            float dissipation = !state.flightEnabled() && !state.landingAssistActive() ? 0.5F : 0.35F;
            state.dissipateReactorLoad(dissipation);
            sync(player, state, false);
        }
    }

    public static void cycleSystem(ServerPlayer player, SuitState state) {
        state.selectSystem(state.selectedSystem().next());
        status(player, state.selectedSystem().displayName() + " • " + state.selectedFunction().displayName());
        sync(player, state, true);
    }

    public static void activateSelected(ServerPlayer player, SuitState state) {
        activate(player, state, state.selectedFunction());
    }

    public static void activateWeapon(ServerPlayer player, SuitState state) {
        activateWeapon(player, state, WeaponTrigger.RIGHT);
    }

    public static void activateWeapon(ServerPlayer player, SuitState state, WeaponTrigger trigger) {
        if (!IronManSuitAccess.meets(player, 15)) {
            status(player, "Weapon interface unavailable • complete suit required");
        } else {
            SuitWeaponAbility ability = state.selectedWeapon(trigger);

            SuitWeapons.WeaponResult result = switch (ability) {
                case REPULSOR_BLAST -> SuitWeapons.fireRepulsor(player, state, trigger);
                case UNIBEAM -> SuitWeapons.fireUnibeam(player, state, trigger);
                case MICRO_MISSILE -> SuitWeapons.fireMicroMissile(player, state, trigger);
                case MISSILE_SALVO -> SuitWeapons.fireMissileSalvo(player, state, trigger);
                case CONCUSSION_GRENADE, EMP_GRENADE -> SuitWeapons.fireGrenade(player, state, trigger, ability);
                case POWER_PUNCH -> SuitWeapons.powerPunch(player, state, trigger);
                case GROUND_SLAM -> SuitWeapons.groundSlam(player, state, trigger);
                case HAND_CANNON -> SuitWeapons.fireHandCannon(player, state, trigger);
            };
            reportWeaponResult(player, result);
            SuitStateManager.save(player, state);
            sync(player, state, true);
        }
    }

    public static void handleRadialSelection(ServerPlayer player, SuitRadialType type, int selection) {
        SuitState state = SuitStateManager.get(player);
        if (selection >= 0) {
            switch (type) {
                case SYSTEM:
                    SuitSystem[] systems = SuitSystem.values();
                    if (selection < systems.length) {
                        state.selectSystem(systems[selection]);
                        status(player, systems[selection].displayName() + " selected");
                    }
                    break;
                case FUNCTION:
                    List<SuitFunction> functionsx = state.selectedSystem().functions();
                    if (selection < functionsx.size()) {
                        SuitFunction function = functionsx.get(selection);
                        if (!function.availableTo(player)) {
                            status(player, "Unavailable • requires " + missingEquipment(player, function.requiredEquipment()));
                            return;
                        }

                        state.selectFunction(function);
                        activate(player, state, function);
                        return;
                    }
                    break;
                case QUICK:
                    List<SuitFunction> functions = SuitFunction.quickControls();
                    if (selection < functions.size()) {
                        activate(player, state, functions.get(selection));
                        return;
                    }
            }

            sync(player, state, true);
        }
    }

    public static void activate(ServerPlayer player, SuitState state, SuitFunction function) {
        if (!function.availableTo(player)) {
            status(player, "Unavailable • requires " + missingEquipment(player, function.requiredEquipment()));
        } else {
            switch (function) {
                case FLIGHT_TOGGLE:
                    toggleFlight(player, state);
                    break;
                case HOVER_MODE:
                    setFlightMode(player, state, FlightMode.HOVER);
                    break;
                case CRUISE_MODE:
                    setFlightMode(player, state, FlightMode.CRUISE);
                    break;
                case PRECISION_MODE:
                    setFlightMode(player, state, FlightMode.PRECISION);
                    break;
                case EMERGENCY_BRAKE:
                    player.setDeltaMovement(Vec3.ZERO);
                    player.hurtMarked = true;
                    state.addReactorLoad(10.0F);
                    status(player, "Emergency stabilization complete");
                    break;
                case SPEED_LIMIT:
                    state.cycleSpeedStep();
                    status(player, "Flight speed limit • " + FlightPhysics.speedPercent(state.speedStep()) + "%");
                    break;
                case REPULSOR_LEAP:
                    repulsorLeap(player, state);
                    break;
                case AIR_DASH:
                    airDash(player, state);
                    break;
                case SPRINT_ASSIST:
                    state.toggleSprintAssist();
                    statusToggle(player, "Sprint assistance", state.sprintAssist());
                    break;
                case WATER_PROPULSION:
                    state.toggleWaterPropulsion();
                    statusToggle(player, "Water propulsion", state.waterPropulsion());
                    break;
                case STABILIZER_RESET:
                    player.setDeltaMovement(Vec3.ZERO);
                    player.hurtMarked = true;
                    status(player, "Stabilizers reset");
                    break;
                case BRACE_MODE:
                    state.toggleBraceMode();
                    statusToggle(player, "Brace mode", state.braceMode());
                    break;
                case AUTO_BRACE:
                    state.toggleAutoBrace();
                    statusToggle(player, "Automatic brace", state.autoBrace());
                    break;
                case FIRE_SUPPRESSION:
                    player.extinguishFire();
                    state.addReactorLoad(4.0F);
                    status(player, "Fire suppression discharged");
                    break;
                case IMPACT_DAMPENERS:
                    state.toggleImpactDampeners();
                    statusToggle(player, "Impact dampeners", state.impactDampeners());
                    break;
                case HELMET_VISION:
                    toggleHelmetVision(player, state);
                    break;
                case NIGHT_VISION:
                    toggleNightVision(player, state);
                    break;
                case OPTICAL_ZOOM:
                    toggleZoom(player, state);
                    break;
                case TARGET_LOCK:
                    if (!state.helmetVision()) {
                        state.setHelmetVision(true);
                    }

                    SuitTargeting.beginLock(player, state);
                    break;
                case MULTI_TARGET_LOCK:
                    if (!state.helmetVision()) {
                        state.setHelmetVision(true);
                    }

                    SuitTargeting.beginMultiLock(player, state);
                    break;
                case TARGET_FILTER:
                    state.setTargetFilter(state.targetFilter().next());
                    state.clearLock();
                    status(player, "Target filter • " + state.targetFilter().displayName());
                    break;
                case DIAGNOSTICS:
                    status(player, diagnostics(player, state));
                    break;
                case SPOTLIGHT:
                    state.toggleSpotlight();
                    statusToggle(player, "Spotlight", state.spotlight());
                    break;
                case TARGET_EXTINGUISH:
                    extinguishTarget(player, state);
                    break;
                case RESCUE_HOVER:
                    state.toggleRescueHover();
                    if (state.rescueHover()) {
                        state.setFlightMode(FlightMode.HOVER);
                    }

                    statusToggle(player, "Rescue hover", state.rescueHover());
                    break;
                case LOCATION_BEACON:
                    toggleBeacon(player, state);
                    break;
                case HELMET_TOGGLE:
                    state.setHelmetClosed(!state.helmetClosed());
                    if (!state.helmetClosed()) {
                        removeSuitNightVision(player, state);
                    }

                    status(player, state.helmetClosed() ? "Helmet sealed" : "Helmet open • sensors offline");
                    break;
                case AUTO_LANDING:
                    state.toggleAutoLanding();
                    statusToggle(player, "Automatic landing", state.autoLanding());
                    break;
                case AUTO_HOVER:
                    state.toggleAutoHover();
                    statusToggle(player, "Automatic hover", state.autoHover());
                    break;
                case HUD_MODE:
                    state.cycleHudMode();

                    status(player, "HUD mode • " + switch (state.hudMode()) {
                        case 0 -> "Off";
                        case 1 -> "Minimal";
                        default -> "Full";
                    });
                    break;
                case JARVIS_VOICE:
                    state.toggleJarvisVoice();
                    statusToggle(player, "JARVIS voice", state.jarvisVoice());
                    break;
                case REPULSOR_BLAST:
                    reportWeaponResult(player, SuitWeapons.fireRepulsor(player, state, WeaponTrigger.RIGHT));
                    break;
                case UNIBEAM:
                    reportWeaponResult(player, SuitWeapons.fireUnibeam(player, state, WeaponTrigger.RIGHT));
                    break;
                case MICRO_MISSILE:
                    reportWeaponResult(player, SuitWeapons.fireMicroMissile(player, state, WeaponTrigger.RIGHT));
                    break;
                case MISSILE_SALVO:
                    reportWeaponResult(player, SuitWeapons.fireMissileSalvo(player, state, WeaponTrigger.RIGHT));
                    break;
                case CONCUSSION_GRENADE:
                    reportWeaponResult(player, SuitWeapons.fireGrenade(player, state, WeaponTrigger.RIGHT, SuitWeaponAbility.CONCUSSION_GRENADE));
                    break;
                case EMP_GRENADE:
                    reportWeaponResult(player, SuitWeapons.fireGrenade(player, state, WeaponTrigger.RIGHT, SuitWeaponAbility.EMP_GRENADE));
                    break;
                case POWER_PUNCH:
                    reportWeaponResult(player, SuitWeapons.powerPunch(player, state, WeaponTrigger.RIGHT));
                    break;
                case GROUND_SLAM:
                    reportWeaponResult(player, SuitWeapons.groundSlam(player, state, WeaponTrigger.RIGHT));
                    break;
                case HAND_CANNON:
                    state.assignWeapon(WeaponTrigger.RIGHT, SuitWeaponAbility.HAND_CANNON);
                    status(player, "Right Click • Arc Hand Cannon • hold for one second");
                    break;
                case CLEAR_TARGETS:
                    state.clearLock();
                    SuitTargeting.sendSnapshot(player, state);
                    status(player, "Target locks cleared");
            }

            SuitStateManager.save(player, state);
            sync(player, state, true);
        }
    }

    private static void reportWeaponResult(ServerPlayer player, SuitWeapons.WeaponResult result) {
        status(player, result.message());
    }

    private static void toggleFlight(ServerPlayer player, SuitState state) {
        if (SuitAutopilot.isActive(player)) {
            SuitAutopilot.cancel(player, state);
        }

        if (state.flightEnabled()) {
            if (!player.onGround() && state.autoLanding()) {
                state.beginLandingAssist(80);
            } else {
                state.setFlightEnabled(false);
            }

            status(player, state.landingAssistActive() ? "Controlled landing engaged" : "Flight offline");
        } else if (state.reactorLoad() >= 95.0F) {
            status(player, "Flight unavailable • reactor load critical");
        } else {
            state.endLandingAssist();
            state.setFlightEnabled(true);
            status(player, state.flightMode().displayName() + " flight online");
        }
    }

    private static void setFlightMode(ServerPlayer player, SuitState state, FlightMode mode) {
        if (SuitAutopilot.isActive(player)) {
            SuitAutopilot.cancel(player, state);
        }

        state.setFlightMode(mode);
        if (!state.flightEnabled()) {
            state.setFlightEnabled(true);
        }

        status(player, mode.displayName() + " flight engaged");
    }

    private static void repulsorLeap(ServerPlayer player, SuitState state) {
        if (!player.onGround()) {
            status(player, "Repulsor leap requires ground contact");
        } else {
            Vec3 horizontal = player.getLookAngle().multiply(1.0, 0.0, 1.0);
            if (horizontal.lengthSqr() > 0.001) {
                horizontal = horizontal.normalize();
            }

            player.setDeltaMovement(horizontal.scale(0.65).add(0.0, 0.92, 0.0));
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
            state.addReactorLoad(12.0F);
        }
    }

    private static void airDash(ServerPlayer player, SuitState state) {
        if (!state.flightEnabled()) {
            status(player, "Air dash requires active flight");
        } else {
            player.setDeltaMovement(player.getLookAngle().normalize().scale(1.1));
            player.hurtMarked = true;
            state.addReactorLoad(15.0F);
        }
    }

    private static void toggleHelmetVision(ServerPlayer player, SuitState state) {
        if (!state.helmetClosed()) {
            status(player, "Close the helmet before enabling vision systems");
        } else {
            state.setHelmetVision(!state.helmetVision());
            if (!state.helmetVision()) {
                state.setZoomEnabled(false);
                state.clearLock();
                SuitTargeting.sendSnapshot(player, state);
            }

            statusToggle(player, "Helmet vision", state.helmetVision());
        }
    }

    private static void toggleNightVision(ServerPlayer player, SuitState state) {
        if (!state.helmetClosed()) {
            status(player, "Close the helmet before enabling night vision");
        } else {
            state.toggleNightVision();
            if (state.nightVision()) {
                tickNightVision(player, state, true);
            } else {
                removeSuitNightVision(player, state);
            }

            statusToggle(player, "Night vision", state.nightVision());
        }
    }

    private static void tickNightVision(ServerPlayer player, SuitState state, boolean hasChestplate) {
        boolean available = hasChestplate && IronManSuitAccess.hasHelmet(player) && state.helmetClosed();
        if (state.nightVision() && available) {
            MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
            if (state.nightVisionEffectOwned()) {
                if (current == null) {
                    state.setNightVisionEffectOwned(false);
                } else {
                    if (!isSuitNightVision(current)) {
                        state.setNightVisionEffectOwned(false);
                        return;
                    }

                    if (current.getDuration() <= 240) {
                        applySuitNightVision(player, state);
                    }
                }
            }

            if (!state.nightVisionEffectOwned() && player.getEffect(MobEffects.NIGHT_VISION) == null) {
                applySuitNightVision(player, state);
            }
        } else {
            if (state.nightVision()) {
                state.setNightVision(false);
            }

            removeSuitNightVision(player, state);
        }
    }

    private static void applySuitNightVision(ServerPlayer player, SuitState state) {
        MobEffectInstance effect = new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, false);
        boolean applied = player.addEffect(effect);
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        state.setNightVisionEffectOwned(applied && isSuitNightVision(current));
    }

    private static void removeSuitNightVision(ServerPlayer player, SuitState state) {
        if (state.nightVisionEffectOwned()) {
            MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
            if (isSuitNightVision(current)) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }

            state.setNightVisionEffectOwned(false);
        }
    }

    private static boolean isSuitNightVision(MobEffectInstance effect) {
        return effect != null
            && effect.getDuration() >= 0
            && effect.getDuration() <= 320
            && effect.getAmplifier() == 0
            && effect.isAmbient()
            && !effect.isVisible()
            && !effect.showIcon();
    }

    private static void toggleZoom(ServerPlayer player, SuitState state) {
        if (!state.helmetClosed()) {
            status(player, "Close the helmet before using optical zoom");
        } else {
            state.setHelmetVision(true);
            state.setZoomEnabled(!state.zoomEnabled());
            status(player, state.zoomEnabled() ? "Optical zoom • " + (1 << state.zoomStep()) + "×" : "Optical zoom off");
        }
    }

    private static void extinguishTarget(ServerPlayer player, SuitState state) {
        LivingEntity target = SuitTargeting.bestCandidate(player, state, true);
        if (target != null && !(player.distanceToSqr(target) > 256.0)) {
            target.extinguishFire();
            state.addReactorLoad(4.0F);
            status(player, "Extinguished " + target.getName().getString());
        } else {
            status(player, "No valid rescue target in range");
        }
    }

    private static void toggleBeacon(ServerPlayer player, SuitState state) {
        if (state.beaconActive()) {
            state.clearBeacon();
            status(player, "Navigation beacon cleared");
        } else {
            HitResult result = player.pick(128.0, 1.0F, false);
            if (!isBeaconSurfaceHit(result)) {
                status(player, "No surface found for navigation beacon");
            } else {
                BlockHitResult blockHit = (BlockHitResult)result;
                BlockPos pos = resolveBeaconFeet(player, blockHit);
                if (pos == null) {
                    status(player, "No safe landing position found near that surface");
                } else {
                    state.setBeacon(player.level().dimension(), pos.getX(), pos.getY(), pos.getZ());
                    status(player, "Navigation beacon set • " + pos.toShortString());
                }
            }
        }
    }

    static boolean isBeaconSurfaceHit(HitResult result) {
        return result instanceof BlockHitResult blockHit && blockHit.getType() == Type.BLOCK;
    }

    private static BlockPos resolveBeaconFeet(ServerPlayer player, BlockHitResult hit) {
        BlockPos origin = hit.getBlockPos().relative(hit.getDirection());
        int[] verticalOffsets = new int[]{0, 1, 2, 3, 4, -1, -2, -3};

        for (int radius = 0; radius <= 2; radius++) {
            for (int verticalOffset : verticalOffsets) {
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (Math.abs(x) + Math.abs(z) == radius) {
                            BlockPos candidate = origin.offset(x, verticalOffset, z);
                            if (SuitAutopilot.isSafeLandingPosition(player.serverLevel(), candidate)) {
                                return candidate.immutable();
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    private static void tickFlight(ServerPlayer player, SuitState state) {
        ensureNoGravity(player, state);
        if (state.reactorLoad() >= 100.0F && state.flightMode() != FlightMode.PRECISION) {
            state.setFlightMode(FlightMode.PRECISION);
            status(player, "Reactor load critical • precision flight enforced");
        }

        boolean boost = state.boostInput() && state.flightMode() == FlightMode.CRUISE && state.reactorLoad() < 90.0F && IronManSuitAccess.hasLeggings(player);
        Vec3 velocity = FlightPhysics.nextVelocity(
            player.getDeltaMovement(),
            player.getYRot(),
            player.getXRot(),
            state.flightMode(),
            state.speedStep(),
            state.forwardInput(),
            state.strafeInput(),
            state.verticalInput(),
            boost,
            state.autoHover(),
            state.rescueHover(),
            state.reactorLoad()
        );
        if (player.horizontalCollision) {
            velocity = new Vec3(0.0, velocity.y, 0.0);
            state.addReactorLoad(2.0F);
        }

        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (boost) {
            state.addReactorLoad(0.9F);
        }
    }

    private static void tickLandingAssist(ServerPlayer player, SuitState state) {
        if (player.onGround()) {
            state.endLandingAssist();
            restoreGravity(player, state);
        } else {
            ensureNoGravity(player, state);
            Vec3 current = player.getDeltaMovement();
            player.setDeltaMovement(current.x * 0.82, Math.max(current.y * 0.65, -0.18), current.z * 0.82);
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
            state.tickEmergencyDescent();
            if (state.emergencyDescentTicks() <= 0 && !state.autoLanding()) {
                state.endLandingAssist();
                restoreGravity(player, state);
            }
        }
    }

    private static void tickGroundSystems(ServerPlayer player, SuitState state) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean assist = state.sprintAssist() && IronManSuitAccess.meets(player, 13);
        if (speed != null) {
            if (assist && !speed.hasModifier(SPRINT_ASSIST_ID)) {
                speed.addOrUpdateTransientModifier(SPRINT_ASSIST_MODIFIER);
            } else if (!assist && speed.hasModifier(SPRINT_ASSIST_ID)) {
                speed.removeModifier(SPRINT_ASSIST_ID);
            }
        }

        if (!state.flightEnabled() && state.braceMode() && IronManSuitAccess.meets(player, 13)) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x * 0.45, velocity.y, velocity.z * 0.45);
        }

        if (state.waterPropulsion() && IronManSuitAccess.meets(player, 15) && player.isInWater() && !state.flightEnabled()) {
            Vec3 desired = player.getLookAngle().normalize().scale(0.42);
            player.setDeltaMovement(player.getDeltaMovement().lerp(desired, 0.2));
            player.hurtMarked = true;
        }
    }

    private static void removeSprintAssist(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.hasModifier(SPRINT_ASSIST_ID)) {
            speed.removeModifier(SPRINT_ASSIST_ID);
        }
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

    private static String diagnostics(ServerPlayer player, SuitState state) {
        return "Suit "
            + Integer.bitCount(IronManSuitAccess.equippedMask(player))
            + "/4 • Reactor "
            + Math.round(state.reactorLoad())
            + "% • "
            + state.flightMode().displayName()
            + " • "
            + FlightPhysics.speedPercent(state.speedStep())
            + "% speed";
    }

    private static String missingEquipment(ServerPlayer player, int mask) {
        StringBuilder missing = new StringBuilder();
        appendMissing(missing, (mask & 1) != 0 && !IronManSuitAccess.hasChestplate(player), "chestplate");
        appendMissing(missing, (mask & 2) != 0 && !IronManSuitAccess.hasHelmet(player), "helmet");
        appendMissing(missing, (mask & 4) != 0 && !IronManSuitAccess.hasLeggings(player), "leggings");
        appendMissing(missing, (mask & 8) != 0 && !IronManSuitAccess.hasBoots(player), "boots");
        return missing.isEmpty() ? "suit hardware" : missing.toString();
    }

    private static void appendMissing(StringBuilder builder, boolean missing, String name) {
        if (missing) {
            if (!builder.isEmpty()) {
                builder.append(", ");
            }

            builder.append(name);
        }
    }

    public static void status(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.AQUA), true);
    }

    private static void statusToggle(ServerPlayer player, String label, boolean enabled) {
        status(player, label + (enabled ? " online" : " offline"));
    }

    public static void sync(ServerPlayer player, SuitState state, boolean force) {
        if (!force && !state.dirty()) {
            boolean frequent = state.flightEnabled()
                || state.landingAssistActive()
                || state.autopilotActive()
                || state.nightVision()
                || state.lockCandidateId() >= 0
                || state.helmetVision()
                || state.anyWeaponHeld()
                || state.anyBeamActive()
                || state.weaponCooldownTicks() > 0;
            if (player.tickCount % (frequent ? 2 : 10) != 0) {
                return;
            }
        }

        if (state.dirty()) {
            SuitStateManager.save(player, state);
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, SuitStatePayload.from(player, state));
        state.clearDirty();
    }

    public static void syncTo(ServerPlayer wearer, ServerPlayer receiver) {
        PacketDistributor.sendToPlayer(receiver, SuitStatePayload.from(wearer, SuitStateManager.get(wearer)));
    }

    public static void shutdown(ServerPlayer player, SuitState state) {
        SuitAutopilot.forget(player, state);
        state.setFlightEnabled(false);
        state.endLandingAssist();
        restoreGravity(player, state);
        removeSprintAssist(player);
        state.setNightVision(false);
        removeSuitNightVision(player, state);
        state.clearLock();
    }
}
