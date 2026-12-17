package net.efkrdnz.minefinityironman.client;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.client.jarvis.JarvisClientPipeline;
import net.efkrdnz.minefinityironman.jarvis.JarvisSuitAccess;
import net.efkrdnz.minefinityironman.voice.JarvisMicrophoneCapture;
import net.efkrdnz.minefinityironman.voice.JarvisWavWriter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class JarvisClientEvents {
    private static final DateTimeFormatter RECORDING_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final boolean SAVE_TEST_RECORDINGS = Boolean.getBoolean("minefinity.jarvis.saveRecordings");
    private static boolean modifierDown;
    private static boolean captureArmed;
    private static int hudRefreshTicks;

    private JarvisClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        JarvisClientPipeline.tick();
        if (minecraft.player == null) {
            JarvisClientPipeline.reset();
        }

        boolean canCapture = minecraft.player != null && minecraft.screen == null;
        boolean keyDown = canCapture && JarvisKeyMappings.JARVIS_MODIFIER.isDown();
        boolean hasSuitAccess = minecraft.player != null && JarvisSuitAccess.isAuthorized(minecraft.player);
        boolean isDown = keyDown && hasSuitAccess;
        if (keyDown && !modifierDown && !hasSuitAccess) {
            displayActionBar(minecraft, "message.minefinity_ironman.jarvis.chestplate_required", ChatFormatting.RED);
        }

        if (isDown && !captureArmed) {
            JarvisMicrophoneCapture.arm();
            displayActionBar(minecraft, "message.minefinity_ironman.jarvis.armed");
            captureArmed = true;
        } else if (!isDown && captureArmed) {
            boolean receivedAudio = JarvisMicrophoneCapture.isReceiving();
            JarvisMicrophoneCapture.disarm();
            captureArmed = false;
            if (!receivedAudio) {
                displayActionBar(minecraft, "message.minefinity_ironman.jarvis.empty");
            }
        }

        modifierDown = keyDown;
        if (isDown && ++hudRefreshTicks >= 10) {
            hudRefreshTicks = 0;
            displayActionBar(
                minecraft, JarvisMicrophoneCapture.isReceiving() ? "message.minefinity_ironman.jarvis.listening" : "message.minefinity_ironman.jarvis.armed"
            );
        } else if (!isDown) {
            hudRefreshTicks = 0;
        }

        JarvisMicrophoneCapture.CapturedAudio audio = JarvisMicrophoneCapture.pollCompleted();
        if (audio != null) {
            handleCompletedCapture(minecraft, audio);
        }
    }

    private static void handleCompletedCapture(Minecraft minecraft, JarvisMicrophoneCapture.CapturedAudio audio) {
        if (minecraft.player != null) {
            if (!JarvisSuitAccess.isAuthorized(minecraft.player)) {
                displayActionBar(minecraft, "message.minefinity_ironman.jarvis.chestplate_required", ChatFormatting.RED);
            } else {
                minecraft.player
                    .displayClientMessage(
                        Component.translatable("message.minefinity_ironman.jarvis.captured", audio.durationSeconds()).withStyle(ChatFormatting.AQUA), false
                    );
                if (SAVE_TEST_RECORDINGS) {
                    saveTestRecording(minecraft, audio);
                }

                displayActionBar(minecraft, "message.minefinity_ironman.jarvis.processing");
                JarvisClientPipeline.submit(audio);
            }
        }
    }

    private static void saveTestRecording(Minecraft minecraft, JarvisMicrophoneCapture.CapturedAudio audio) {
        Path path = minecraft.gameDirectory.toPath().resolve("jarvis-recordings").resolve("jarvis-" + RECORDING_TIME.format(LocalDateTime.now()) + ".wav");

        try {
            JarvisWavWriter.write(path, audio);
            minecraft.player
                .displayClientMessage(
                    Component.translatable("message.minefinity_ironman.jarvis.saved", path.getFileName().toString()).withStyle(ChatFormatting.GREEN), false
                );
            MinefinityIronmanMod.LOGGER.info("Saved private JARVIS test recording to {}", path.toAbsolutePath());
        } catch (IOException exception) {
            minecraft.player.displayClientMessage(Component.translatable("message.minefinity_ironman.jarvis.save_failed").withStyle(ChatFormatting.RED), false);
            MinefinityIronmanMod.LOGGER.error("Failed to save private JARVIS test recording", exception);
        }
    }

    private static void displayActionBar(Minecraft minecraft, String translationKey) {
        displayActionBar(minecraft, translationKey, ChatFormatting.AQUA);
    }

    private static void displayActionBar(Minecraft minecraft, String translationKey, ChatFormatting color) {
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable(translationKey).withStyle(color), true);
        }
    }
}
