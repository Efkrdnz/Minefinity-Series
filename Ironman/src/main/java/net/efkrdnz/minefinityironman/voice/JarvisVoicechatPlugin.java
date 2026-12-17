package net.efkrdnz.minefinityironman.voice;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.ClientStaticAudioChannel;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientVoicechatInitializationEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.minecraft.server.level.ServerPlayer;

@ForgeVoicechatPlugin
public final class JarvisVoicechatPlugin implements VoicechatPlugin {
    static final String VOLUME_CATEGORY = "ironman_jarvis";
    private static final AtomicBoolean VOLUME_REGISTERED = new AtomicBoolean();
    private static final ConcurrentHashMap<UUID, AudioPlayer> ACTIVE_SERVER_PLAYERS = new ConcurrentHashMap<>();
    private static volatile VoicechatClientApi clientApi;
    private static volatile VoicechatServerApi serverApi;

    @Override
    public String getPluginId() {
        return "minefinity_ironman";
    }

    @Override
    public void initialize(VoicechatApi api) {
        if (api instanceof VoicechatServerApi voicechatServerApi) {
            serverApi = voicechatServerApi;
            MinefinityIronmanMod.LOGGER.info("Initialized JARVIS server audio through Simple Voice Chat");
        }
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientVoicechatInitializationEvent.class, this::onClientInitialization);
        registration.registerEvent(ClientSoundEvent.class, this::onClientSound);
    }

    private void onClientInitialization(ClientVoicechatInitializationEvent event) {
        configureClientApi(event.getVoicechat());
    }

    private void onClientSound(ClientSoundEvent event) {
        configureClientApi(event.getVoicechat());
        if (JarvisMicrophoneCapture.isArmed()) {
            event.cancel();
            JarvisMicrophoneCapture.accept(event.getRawAudio());
        }
    }

    private static void configureClientApi(VoicechatClientApi voicechatClientApi) {
        if (voicechatClientApi != null) {
            clientApi = voicechatClientApi;
            if (!VOLUME_REGISTERED.get()) {
                synchronized (VOLUME_REGISTERED) {
                    if (!VOLUME_REGISTERED.get()) {
                        voicechatClientApi.registerClientVolumeCategory(
                            voicechatClientApi.volumeCategoryBuilder()
                                .setId("ironman_jarvis")
                                .setName("Minefinity JARVIS")
                                .setDescription("Private suit-assistant voice responses")
                                .build()
                        );
                        VOLUME_REGISTERED.set(true);
                        MinefinityIronmanMod.LOGGER.info("Initialized JARVIS client audio through Simple Voice Chat");
                    }
                }
            }
        }
    }

    public static boolean playPrivate(short[] pcmAudio) {
        VoicechatClientApi api = clientApi;
        if (api != null && pcmAudio != null && pcmAudio.length != 0) {
            ClientStaticAudioChannel channel = api.createStaticAudioChannel(UUID.randomUUID());
            if (channel == null) {
                return false;
            }

            channel.setCategory("ironman_jarvis");
            channel.play(pcmAudio);
            return true;
        } else {
            return false;
        }
    }

    public static boolean playPrivate(ServerPlayer player, short[] pcmAudio) {
        VoicechatServerApi api = serverApi;
        if (api != null && player != null && pcmAudio != null && pcmAudio.length != 0) {
            UUID playerId = player.getUUID();
            VoicechatConnection connection = api.getConnectionOf(playerId);
            if (connection != null && connection.isInstalled() && connection.isConnected() && !connection.isDisabled()) {
                OpusEncoder encoder = null;

                try {
                    StaticAudioChannel channel = api.createStaticAudioChannel(UUID.randomUUID());
                    if (channel == null) {
                        return false;
                    }

                    channel.setBypassGroupIsolation(true);
                    channel.addTarget(connection);
                    channel.setCategory("ironman_jarvis");
                    encoder = api.createEncoder();
                    AudioPlayer audioPlayer = api.createAudioPlayer(channel, encoder, pcmAudio);
                    if (audioPlayer == null) {
                        encoder.close();
                        return false;
                    }

                    encoder = null;
                    AudioPlayer previous = ACTIVE_SERVER_PLAYERS.put(playerId, audioPlayer);
                    if (previous != null && previous.isPlaying()) {
                        previous.stopPlaying();
                    }

                    audioPlayer.setOnStopped(() -> ACTIVE_SERVER_PLAYERS.remove(playerId, audioPlayer));
                    audioPlayer.startPlaying();
                    return true;
                } catch (RuntimeException exception) {
                    if (encoder != null && !encoder.isClosed()) {
                        encoder.close();
                    }

                    MinefinityIronmanMod.LOGGER.warn("Failed to start private JARVIS voice stream for player {}", playerId, exception);
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static void stopPrivate(UUID playerId) {
        AudioPlayer audioPlayer = ACTIVE_SERVER_PLAYERS.remove(playerId);
        if (audioPlayer != null && audioPlayer.isPlaying()) {
            audioPlayer.stopPlaying();
        }
    }
}
