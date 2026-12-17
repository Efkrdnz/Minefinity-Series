package net.efkrdnz.minefinityironman.client.command;

import net.efkrdnz.minefinityironman.client.gui.jarvis.JarvisApiScreen;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiRole;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiUsage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSpeechCache;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisRoleSetting;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class JarvisClientCommands {
    private JarvisClientCommands() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher()
            .register(
                Commands.literal("minefinity")
                    .then(
                        Commands.literal("ironman")
                            .then(
                                Commands.literal("jarvis")
                                    .then(Commands.literal("api").executes(context -> openScreen(context.getSource())))
                                    .then(Commands.literal("status").executes(context -> printStatus(context.getSource())))
                                    .then(Commands.literal("clearvoicecache").executes(context -> clearVoiceCache(context.getSource())))
                            )
                    )
            );
    }

    private static int openScreen(CommandSourceStack source) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> JarvisApiScreen.open(null));
        return 1;
    }

    private static int clearVoiceCache(CommandSourceStack source) {
        int removed = JarvisSpeechCache.entryCount();
        JarvisSpeechCache.clear();
        source.sendSuccess(() -> Component.literal("Cleared " + Math.max(removed, 0) + " cached JARVIS voice lines.").withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int printStatus(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("JARVIS provider status").withStyle(ChatFormatting.GOLD), false);

        for (JarvisAiRole role : JarvisAiRole.values()) {
            JarvisRoleSetting setting = JarvisSettings.role(role);
            String provider = setting.provider().map(candidate -> candidate.displayName()).orElse("not set");
            boolean usable = JarvisSettings.binding(role).filter(binding -> binding.usable()).isPresent();
            String detail = provider + " · " + (setting.model().isEmpty() ? "no model" : setting.model()) + " · " + JarvisAiUsage.calls(role) + " calls";
            source.sendSuccess(
                () -> Component.literal("  " + (usable ? "● " : "○ "))
                    .withStyle(usable ? ChatFormatting.GREEN : ChatFormatting.RED)
                    .append(Component.literal(role.displayName() + "  ").withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(detail).withStyle(ChatFormatting.GRAY)),
                false
            );
        }

        if (!JarvisSettings.voiceEnabled()) {
            source.sendSuccess(() -> Component.literal("  Voice replies are off; JARVIS answers in chat only.").withStyle(ChatFormatting.YELLOW), false);
        }

        int hits = JarvisSpeechCache.hits();
        int misses = JarvisSpeechCache.misses();
        int entries = JarvisSpeechCache.entryCount();
        source.sendSuccess(
            () -> Component.literal("  Voice cache  ")
                .withStyle(ChatFormatting.AQUA)
                .append(
                    Component.literal(
                            entries
                                + " lines stored · "
                                + hits
                                + " playbacks served without a call"
                                + (hits + misses == 0 ? "" : " · " + Math.round(100.0 * hits / (hits + misses)) + "% hit rate")
                        )
                        .withStyle(ChatFormatting.GRAY)
                ),
            false
        );
        return 1;
    }
}
