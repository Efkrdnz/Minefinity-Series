package net.efkrdnz.minefinityironman.client.gui.jarvis;

import net.efkrdnz.minefinityironman.network.jarvis.AutopilotDestinationResultPayload;
import net.efkrdnz.minefinityironman.network.jarvis.OpenAutopilotScreenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class JarvisAutopilotScreenClient {
    private JarvisAutopilotScreenClient() {
    }

    public static void open(OpenAutopilotScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
            && minecraft.level != null
            && minecraft.level.dimension().location().equals(payload.dimension())
            && (minecraft.screen == null || minecraft.screen instanceof JarvisAutopilotScreen)) {
            minecraft.setScreen(new JarvisAutopilotScreen(payload));
        }
    }

    public static void acceptResult(AutopilotDestinationResultPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof JarvisAutopilotScreen screen) {
            screen.acceptResult(payload);
        } else {
            if (minecraft.player != null && !payload.message().isBlank()) {
                minecraft.player
                    .displayClientMessage(Component.literal(payload.message()).withStyle(payload.started() ? ChatFormatting.AQUA : ChatFormatting.RED), false);
            }
        }
    }
}
