package net.efkrdnz.minefinityspiderman.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.network.OpenWebShooterScreenPayload;
import net.efkrdnz.minefinityspiderman.network.WebLoadoutEquipPayload;
import net.efkrdnz.minefinityspiderman.network.WebLoadoutSyncPayload;
import net.efkrdnz.minefinityspiderman.network.WebShooterFireEffectPayload;
import net.efkrdnz.minefinityspiderman.network.WebShooterFirePayload;
import net.efkrdnz.minefinityspiderman.network.WebShooterStatePayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.efkrdnz.minefinityspiderman.webshooter.WebTypeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebShooterHandler {
    private static final Map<UUID, WebShooterHandler.ShooterState> STATES = new HashMap<>();

    private WebShooterHandler() {
    }

    public static void handleFire(WebShooterFirePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handlePhase(player, payload.arm(), payload.phase());
            }
        });
    }

    public static void handleEquip(WebLoadoutEquipPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                equip(player, payload.arm(), payload.typeId());
            }
        });
    }

    public static void setMode(ServerPlayer player, boolean active) {
        if (active && !SpidermanSuitAccess.canUseWebShooters(player)) {
            clearMode(player);
        } else {
            WebShooterHandler.ShooterState state = active
                ? STATES.computeIfAbsent(player.getUUID(), ignored -> new WebShooterHandler.ShooterState())
                : STATES.get(player.getUUID());
            if (state != null && state.active != active) {
                state.active = active;
                player.displayClientMessage(
                    Component.translatable(active ? "message.minefinity_spiderman.web_shooter.armed" : "message.minefinity_spiderman.web_shooter.stowed"), true
                );
                syncMode(player, active);
            }
        }
    }

    public static boolean isModeActive(Player player) {
        if (!(player instanceof ServerPlayer)) {
            return false;
        }

        WebShooterHandler.ShooterState state = STATES.get(player.getUUID());
        return state != null && state.active;
    }

    private static void clearMode(ServerPlayer player) {
        WebShooterHandler.ShooterState state = STATES.get(player.getUUID());
        if (state != null && state.active) {
            state.active = false;
            syncMode(player, false);
        }
    }

    public static WebLoadout loadout(Player player) {
        return player == null ? WebLoadout.EMPTY : player.getData(SpidermanAttachments.WEB_LOADOUT.get());
    }

    public static void openSelector(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OpenWebShooterScreenPayload(loadout(player)));
    }

    public static void equip(ServerPlayer player, WebShooterArm arm, Optional<ResourceLocation> typeId) {
        if (!SpidermanSuitAccess.canUseWebShooters(player)) {
            syncLoadout(player);
        } else {
            Optional<ResourceLocation> accepted = typeId.filter(WebTypeRegistry::contains);
            WebLoadout updated = loadout(player).with(arm, accepted);
            player.setData(SpidermanAttachments.WEB_LOADOUT.get(), updated);
            syncLoadout(player);
            Component armName = Component.translatable(arm.translationKey());
            player.displayClientMessage(
                accepted.flatMap(WebTypeRegistry::get)
                    .map(type -> Component.translatable("message.minefinity_spiderman.web_shooter.loaded", armName, type.displayName()))
                    .orElseGet(() -> Component.translatable("message.minefinity_spiderman.web_shooter.unloaded", armName)),
                true
            );
        }
    }

    public static void syncLoadout(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new WebLoadoutSyncPayload(loadout(player)));
    }

    private static void handlePhase(ServerPlayer player, WebShooterArm arm, WebShooterFirePayload.Phase phase) {
        if (!SpidermanSuitAccess.canUseWebShooters(player)) {
            clearMode(player);
        } else {
            WebShooterHandler.ShooterState state = STATES.get(player.getUUID());
            if (state != null && state.active) {
                Optional<WebType> loaded = WebShooterAccess.loaded(player, loadout(player), arm);
                if (loaded.isEmpty()) {
                    if (phase == WebShooterFirePayload.Phase.PRESS) {
                        player.displayClientMessage(
                            Component.translatable("message.minefinity_spiderman.web_shooter.empty", Component.translatable(arm.translationKey())), true
                        );
                        state.setCooldown(arm, 6);
                    }
                } else {
                    if (phase == WebShooterFirePayload.Phase.PRESS) {
                        press(player, arm, loaded.get(), state);
                    } else {
                        release(player, arm, loaded.get(), state);
                    }
                }
            }
        }
    }

    private static void press(ServerPlayer player, WebShooterArm arm, WebType type, WebShooterHandler.ShooterState state) {
        if (state.cooldown(arm) <= 0) {
            if (type.isHoldType()) {
                if (type.behavior().fire(player, arm, type)) {
                    state.beginHold(arm, player.tickCount);
                }
            } else if (type.behavior().fire(player, arm, type)) {
                state.setCooldown(arm, type.cooldownTicks());
                broadcastFire(player, arm);
            }
        }
    }

    private static void release(ServerPlayer player, WebShooterArm arm, WebType type, WebShooterHandler.ShooterState state) {
        if (type.isHoldType()) {
            int startedAt = state.endHold(arm);
            if (startedAt >= 0) {
                int heldTicks = Math.max(0, player.tickCount - startedAt);
                if (type.releaseBehavior().release(player, arm, type, heldTicks)) {
                    state.setCooldown(arm, type.cooldownTicks());
                    broadcastFire(player, arm);
                }
            }
        }
    }

    private static void broadcastFire(ServerPlayer player, WebShooterArm arm) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WebShooterFireEffectPayload(player.getId(), arm));
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID var4 = player.getUUID();
            WebShooterHandler.ShooterState state = STATES.get(var4);
            if (state != null) {
                state.tickCooldowns();
                if (state.active && !SpidermanSuitAccess.canUseWebShooters(player)) {
                    clearMode(player);
                }

                if (!state.active && state.isIdle()) {
                    STATES.remove(var4, state);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncLoadout(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            STATES.remove(player.getUUID());
            syncLoadout(player);
            syncMode(player, false);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearMode(player);
            syncLoadout(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WebShooterHandler.ShooterState state = STATES.remove(player.getUUID());
            if (state != null && state.active) {
                syncMode(player, false);
            }
        }
    }

    @SubscribeEvent
    public static void onStartTracking(StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer && isModeActive(target)) {
            PacketDistributor.sendToPlayer(viewer, new WebShooterStatePayload(target.getId(), true));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }

    private static void syncMode(ServerPlayer player, boolean active) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WebShooterStatePayload(player.getId(), active));
    }

    private static final class ShooterState {
        private boolean active;
        private int leftCooldown;
        private int rightCooldown;
        private int leftHoldStart = -1;
        private int rightHoldStart = -1;

        private void beginHold(WebShooterArm arm, int tick) {
            if (arm == WebShooterArm.RIGHT) {
                this.rightHoldStart = tick;
            } else {
                this.leftHoldStart = tick;
            }
        }

        private int endHold(WebShooterArm arm) {
            if (arm == WebShooterArm.RIGHT) {
                int started = this.rightHoldStart;
                this.rightHoldStart = -1;
                return started;
            } else {
                int started = this.leftHoldStart;
                this.leftHoldStart = -1;
                return started;
            }
        }

        private int cooldown(WebShooterArm arm) {
            return arm == WebShooterArm.RIGHT ? this.rightCooldown : this.leftCooldown;
        }

        private void setCooldown(WebShooterArm arm, int ticks) {
            if (arm == WebShooterArm.RIGHT) {
                this.rightCooldown = Math.max(this.rightCooldown, ticks);
            } else {
                this.leftCooldown = Math.max(this.leftCooldown, ticks);
            }
        }

        private void tickCooldowns() {
            if (this.leftCooldown > 0) {
                this.leftCooldown--;
            }

            if (this.rightCooldown > 0) {
                this.rightCooldown--;
            }
        }

        private boolean isIdle() {
            return this.leftCooldown <= 0 && this.rightCooldown <= 0 && this.leftHoldStart < 0 && this.rightHoldStart < 0;
        }
    }
}
