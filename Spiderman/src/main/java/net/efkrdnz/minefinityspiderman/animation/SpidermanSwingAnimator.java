package net.efkrdnz.minefinityspiderman.animation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationNetwork;
import net.efkrdnz.minefinityspiderman.network.WebSpinPayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class SpidermanSwingAnimator {
    private static final int FLIP_TAIL_TICKS = 2;
    private static final Map<UUID, SpidermanSwingAnimator.Playback> ACTIVE = new HashMap<>();

    private SpidermanSwingAnimator() {
    }

    public static void playSwing(ServerPlayer player, WebShooterArm arm, boolean inverted) {
        MinefinityAnimationClip clip = SpidermanAnimations.swing(arm, inverted);
        if (clip != null) {
            MinefinityAnimationNetwork.play(player, clip);
            ACTIVE.put(player.getUUID(), new SpidermanSwingAnimator.Playback(-1, 0, null));
        }
    }

    public static boolean isInverted(ServerPlayer player) {
        SpidermanSwingAnimator.Playback playback = ACTIVE.get(player.getUUID());
        if (playback != null && playback.flip != null && playback.totalTicks > 0) {
            double progress = 1.0 - (double)playback.remainingTicks / playback.totalTicks;
            return playback.flip.isInvertedAt(progress);
        } else {
            return false;
        }
    }

    public static void playFlip(ServerPlayer player, WebShooterArm arm, SwingFlip flip) {
        if (ACTIVE.containsKey(player.getUUID())) {
            if (!playOneShot(player, arm, flip)) {
                stop(player);
            }
        }
    }

    public static void playLaunchSpin(ServerPlayer player, WebShooterArm arm, SwingFlip flip) {
        playOneShot(player, arm, flip);
    }

    private static boolean playOneShot(ServerPlayer player, WebShooterArm arm, SwingFlip flip) {
        MinefinityAnimationClip clip = SpidermanAnimations.flip(flip, arm);
        if (clip == null) {
            return false;
        }

        MinefinityAnimationNetwork.play(player, clip);
        int ticks = Math.max(1, (int)Math.ceil(clip.durationSeconds() * 20.0) + 2);
        ACTIVE.put(player.getUUID(), new SpidermanSwingAnimator.Playback(ticks, ticks, flip));
        if (flip == SwingFlip.BULLET) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WebSpinPayload(player.getId(), ticks));
        }

        return true;
    }

    public static void stop(ServerPlayer player) {
        if (ACTIVE.remove(player.getUUID()) != null) {
            MinefinityAnimationNetwork.stop(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(Post event) {
        if (!ACTIVE.isEmpty()) {
            Iterator<Entry<UUID, SpidermanSwingAnimator.Playback>> iterator = ACTIVE.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry<UUID, SpidermanSwingAnimator.Playback> entry = iterator.next();
                SpidermanSwingAnimator.Playback playback = entry.getValue();
                if (playback.remainingTicks >= 0 && --playback.remainingTicks <= 0) {
                    iterator.remove();
                    ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
                    if (player != null) {
                        MinefinityAnimationNetwork.stop(player);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stop(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stop(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        ACTIVE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private static final class Playback {
        private int remainingTicks;
        private final int totalTicks;
        private final SwingFlip flip;

        private Playback(int remainingTicks, int totalTicks, SwingFlip flip) {
            this.remainingTicks = remainingTicks;
            this.totalTicks = totalTicks;
            this.flip = flip;
        }
    }
}
