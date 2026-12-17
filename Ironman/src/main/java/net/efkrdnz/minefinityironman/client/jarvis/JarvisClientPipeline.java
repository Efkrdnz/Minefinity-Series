package net.efkrdnz.minefinityironman.client.jarvis;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.jarvis.JarvisConversationMemory;
import net.efkrdnz.minefinityironman.jarvis.JarvisResponsePolicy;
import net.efkrdnz.minefinityironman.jarvis.JarvisText;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiBinding;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiEndpoint;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiEndpoints;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiException;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiRole;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiUsage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisChatMessage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSpeechCache;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSynthesizedAudio;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisSettings;
import net.efkrdnz.minefinityironman.network.jarvis.JarvisDirectivePayload;
import net.efkrdnz.minefinityironman.network.jarvis.JarvisTranscriptPayload;
import net.efkrdnz.minefinityironman.voice.JarvisMicrophoneCapture;
import net.efkrdnz.minefinityironman.voice.JarvisVoiceEffect;
import net.efkrdnz.minefinityironman.voice.JarvisVoicechatPlugin;
import net.efkrdnz.minefinityironman.voice.JarvisWavCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class JarvisClientPipeline {
    private static final int TRANSCRIPTION_SAMPLE_RATE = 16000;
    private static final int MIN_TRANSCRIPTION_SAMPLES = 5333;
    private static final int MAX_TTS_SECONDS = 30;
    private static final String SYSTEM_PROMPT = "You are JARVIS, the private technical assistant in an Iron Man suit. Be calm, precise,\ncompetent, subtly witty, and concise. Address the wearer as sir only occasionally. Reply in\nplain spoken English with no markdown and no more than 175 characters. Suit telemetry is\nsilent background context. Never mention, summarize, or list it unless the wearer's current\nrequest explicitly asks for the relevant status, location, or measurement. Explicit allow-listed\nsuit commands are executed by a separate deterministic controller before a reply is generated.\nNever invent or claim an action unless a confirmed controller result is provided to you. In\nparticular, never claim navigation, saved memory, or autopilot started from conversation alone.\n";
    private static final long STUCK_REQUEST_TIMEOUT_MILLIS = 120000L;
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, new JarvisClientPipeline.PipelineThreadFactory());
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static volatile String pendingTranscript = "";
    private static volatile boolean pendingTelemetryRequested;
    private static volatile long busySince;

    private JarvisClientPipeline() {
    }

    public static boolean busy() {
        return BUSY.get();
    }

    public static void reset() {
        BUSY.set(false);
        busySince = 0L;
        pendingTranscript = "";
        pendingTelemetryRequested = false;
    }

    public static void tick() {
        if (BUSY.get()) {
            long started = busySince;
            if (started != 0L && System.currentTimeMillis() - started > 120000L) {
                chat("JARVIS request timed out; please try again.", ChatFormatting.RED);
                reset();
            }
        }
    }

    public static void submit(JarvisMicrophoneCapture.CapturedAudio audio) {
        if (!BUSY.compareAndSet(false, true)) {
            chat("JARVIS is still working on the previous request.", ChatFormatting.YELLOW);
        } else {
            busySince = System.currentTimeMillis();
            JarvisAiBinding binding = JarvisSettings.binding(JarvisAiRole.SPEECH_TO_TEXT).orElse(null);
            if (binding != null && binding.usable()) {
                short[] pcm = JarvisWavCodec.resample(audio.samples(), audio.sampleRate(), 16000);
                if (pcm.length < 5333) {
                    fail("That clip was too short to transcribe.");
                } else {
                    EXECUTOR.execute(
                        () -> {
                            try {
                                String transcript = JarvisText.normalize(
                                    call(JarvisAiRole.SPEECH_TO_TEXT, binding, endpoint -> endpoint.transcribe(pcm, 16000)), 700
                                );
                                if (transcript.isBlank()) {
                                    fail("No speech was recognized in that clip.");
                                    return;
                                }

                                pendingTranscript = transcript;
                                pendingTelemetryRequested = JarvisResponsePolicy.requestsTelemetry(transcript);
                                onClientThread(() -> {
                                    chat("You -> JARVIS: " + transcript, ChatFormatting.GRAY);
                                    PacketDistributor.sendToServer(new JarvisTranscriptPayload(transcript));
                                });
                            } catch (JarvisAiException exception) {
                                fail(exception.getMessage());
                            } catch (RuntimeException exception) {
                                JarvisAiUsage.recordFailure(JarvisAiRole.SPEECH_TO_TEXT);
                                MinefinityIronmanMod.LOGGER.error("JARVIS speech recognition failed", exception);
                                fail("JARVIS speech recognition failed unexpectedly.");
                            }
                        }
                    );
                }
            } else {
                fail(
                    binding == null
                        ? "No speech provider configured. Run /minefinity ironman jarvis api"
                        : binding.unusableReason() + ". Run /minefinity ironman jarvis api"
                );
            }
        }
    }

    public static void acceptDirective(JarvisDirectivePayload directive) {
        switch (directive.kind()) {
            case SPEAK:
                chat("JARVIS: " + directive.spoken(), ChatFormatting.AQUA);
                speak(directive.spoken(), true);
                break;
            case CHAT:
                runChat(directive.telemetry());
                break;
            case DENIED:
                fail(directive.warning());
        }
    }

    private static void runChat(String telemetry) {
        JarvisAiBinding binding = JarvisSettings.binding(JarvisAiRole.CHAT).orElse(null);
        if (binding != null && binding.usable()) {
            String transcript = pendingTranscript;
            boolean telemetryRequested = pendingTelemetryRequested;
            UUID playerId = localPlayerId();
            if (!transcript.isBlank() && playerId != null) {
                EXECUTOR.execute(
                    () -> {
                        try {
                            List<JarvisChatMessage> messages = JarvisConversationMemory.messages(
                                playerId,
                                "You are JARVIS, the private technical assistant in an Iron Man suit. Be calm, precise,\ncompetent, subtly witty, and concise. Address the wearer as sir only occasionally. Reply in\nplain spoken English with no markdown and no more than 175 characters. Suit telemetry is\nsilent background context. Never mention, summarize, or list it unless the wearer's current\nrequest explicitly asks for the relevant status, location, or measurement. Explicit allow-listed\nsuit commands are executed by a separate deterministic controller before a reply is generated.\nNever invent or claim an action unless a confirmed controller result is provided to you. In\nparticular, never claim navigation, saved memory, or autopilot started from conversation alone.\n",
                                telemetry,
                                transcript
                            );
                            String raw = call(JarvisAiRole.CHAT, binding, endpoint -> endpoint.chat(messages));
                            String response = JarvisText.spoken(JarvisResponsePolicy.guardUnconfirmedNavigationResponse(raw), telemetryRequested);
                            if (response.isBlank()) {
                                fail("JARVIS returned an empty response.");
                                return;
                            }

                            JarvisConversationMemory.remember(playerId, transcript, response);
                            onClientThread(() -> chat("JARVIS: " + response, ChatFormatting.AQUA));
                            speak(response, false);
                        } catch (JarvisAiException exception) {
                            fail(exception.getMessage());
                        } catch (RuntimeException exception) {
                            JarvisAiUsage.recordFailure(JarvisAiRole.CHAT);
                            MinefinityIronmanMod.LOGGER.error("JARVIS conversation failed", exception);
                            fail("JARVIS conversation failed unexpectedly.");
                        }
                    }
                );
            } else {
                reset();
            }
        } else {
            fail(
                binding == null
                    ? "No conversation provider configured. Run /minefinity ironman jarvis api"
                    : binding.unusableReason() + ". Run /minefinity ironman jarvis api"
            );
        }
    }

    private static void speak(String text, boolean cacheable) {
        if (!JarvisSettings.voiceEnabled()) {
            reset();
        } else {
            JarvisAiBinding binding = JarvisSettings.binding(JarvisAiRole.TEXT_TO_SPEECH).orElse(null);
            if (binding != null && binding.usable()) {
                EXECUTOR.execute(() -> {
                    try {
                        JarvisSynthesizedAudio audio = synthesize(text, binding, cacheable);
                        if (audio.durationSeconds() > 30.0) {
                            warn("JARVIS voice response was too long to play.");
                            return;
                        }

                        short[] playback = JarvisWavCodec.resample(audio.pcm(), audio.sampleRate(), 48000);
                        short[] processed = JarvisVoiceEffect.apply(playback, 48000);
                        onClientThread(() -> {
                            if (!JarvisVoicechatPlugin.playPrivate(processed)) {
                                chat("JARVIS voice playback requires an active Simple Voice Chat connection.", ChatFormatting.YELLOW);
                            }

                            reset();
                        });
                    } catch (JarvisAiException exception) {
                        warn(exception.getMessage());
                    } catch (RuntimeException exception) {
                        JarvisAiUsage.recordFailure(JarvisAiRole.TEXT_TO_SPEECH);
                        MinefinityIronmanMod.LOGGER.error("JARVIS voice synthesis failed", exception);
                        warn("JARVIS voice synthesis failed unexpectedly.");
                    }
                });
            } else {
                reset();
            }
        }
    }

    private static JarvisSynthesizedAudio synthesize(String text, JarvisAiBinding binding, boolean cacheable) throws JarvisAiException {
        if (!cacheable) {
            return call(JarvisAiRole.TEXT_TO_SPEECH, binding, endpoint -> endpoint.synthesize(text));
        }

        String cacheKey = JarvisSpeechCache.key(text, binding);
        Optional<JarvisSynthesizedAudio> cached = JarvisSpeechCache.get(cacheKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        JarvisSynthesizedAudio audio = call(JarvisAiRole.TEXT_TO_SPEECH, binding, endpoint -> endpoint.synthesize(text));
        JarvisSpeechCache.put(cacheKey, audio);
        return audio;
    }

    private static void fail(String message) {
        onClientThread(() -> {
            if (message != null && !message.isBlank()) {
                chat(message, ChatFormatting.RED);
            }

            reset();
        });
    }

    private static void warn(String message) {
        onClientThread(() -> {
            if (message != null && !message.isBlank()) {
                chat(message, ChatFormatting.YELLOW);
            }

            reset();
        });
    }

    private static <T> T call(JarvisAiRole role, JarvisAiBinding primary, JarvisClientPipeline.ProviderCall<T> action) throws JarvisAiException {
        try {
            T result = action.run(JarvisAiEndpoints.create(primary));
            JarvisAiUsage.recordSuccess(role);
            return result;
        } catch (JarvisAiException exception) {
            JarvisAiUsage.recordFailure(role);
            JarvisAiBinding fallback = JarvisSettings.fallbackBinding(role).filter(JarvisAiBinding::usable).orElse(null);
            if (exception.quotaExhausted() && fallback != null) {
                MinefinityIronmanMod.LOGGER.info("JARVIS {} fell back to {} after a quota limit", role.configKey(), fallback.provider().id());
                T result = action.run(JarvisAiEndpoints.create(fallback));
                JarvisAiUsage.recordSuccess(role);
                return result;
            } else {
                throw exception;
            }
        }
    }

    private static void chat(String message, ChatFormatting color) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal(message).withStyle(color), false);
        }
    }

    private static UUID localPlayerId() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? null : minecraft.player.getUUID();
    }

    private static void onClientThread(Runnable action) {
        Minecraft.getInstance().execute(action);
    }

    private static final class PipelineThreadFactory implements ThreadFactory {
        private int nextId;

        @Override
        public synchronized Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "Minefinity-JARVIS-Client-" + ++this.nextId);
            thread.setDaemon(true);
            return thread;
        }
    }

    @FunctionalInterface
    private interface ProviderCall<T> {
        T run(JarvisAiEndpoint var1) throws JarvisAiException;
    }
}
