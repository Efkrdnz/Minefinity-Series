package net.efkrdnz.minefinity.api.client.animation;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.efkrdnz.minefinity.api.client.animation.editor.MinefinityThirdPersonAnimationEditorScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent.Action;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
public final class MinefinityClientAnimationCommands {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final SimpleCommandExceptionType NOT_CONNECTED = new SimpleCommandExceptionType(
        Component.translatable("commands.minefinity_core.animation.not_connected")
    );
    private static final SimpleCommandExceptionType LIBRARY_RELOAD_FAILED = new SimpleCommandExceptionType(
        Component.translatable("commands.minefinity_core.animation.library_reload_failed")
    );
    private static final DynamicCommandExceptionType UNKNOWN_ANIMATION = new DynamicCommandExceptionType(
        id -> Component.translatable("commands.minefinity_core.animation.unknown", id)
    );
    private static final DynamicCommandExceptionType OPERATION_FAILED = new DynamicCommandExceptionType(
        reason -> Component.translatable("commands.minefinity_core.animation.operation_failed", reason)
    );
    private static final MinefinityClientAnimationCommands.CommandRuntime CLIENT_RUNTIME = new MinefinityClientAnimationCommands.CommandRuntime() {
        @Override
        public void openEditor(MinefinityAnimationLibrary.Snapshot snapshot) {
            MinefinityThirdPersonAnimationEditorScreen.open(snapshot);
        }

        @Override
        public void openEditor(MinefinityAnimationLibrary.Snapshot snapshot, ResourceLocation animationId) {
            MinefinityThirdPersonAnimationEditorScreen.open(snapshot, animationId);
        }

        @Override
        public boolean requestPlay(MinefinityAnimationClip clip, double speed) {
            return MinefinityClientAnimationNetwork.requestPlay(clip, speed);
        }

        @Override
        public boolean requestStop() {
            return MinefinityClientAnimationNetwork.requestStop();
        }

        @Override
        public boolean requestPause() {
            return MinefinityClientAnimationNetwork.requestPause();
        }

        @Override
        public boolean requestResume() {
            return MinefinityClientAnimationNetwork.requestResume();
        }

        @Override
        public boolean requestSpeed(double speed) {
            return MinefinityClientAnimationNetwork.requestSpeed(speed);
        }
    };

    private MinefinityClientAnimationCommands() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        register(event.getDispatcher(), MinefinityClientAnimationLibrary.library(), CLIENT_RUNTIME);
    }

    @Internal
    public static void register(
        CommandDispatcher<CommandSourceStack> dispatcher, MinefinityAnimationLibrary library, MinefinityClientAnimationCommands.CommandRuntime runtime
    ) {
        Objects.requireNonNull(dispatcher, "dispatcher");
        Objects.requireNonNull(library, "library");
        Objects.requireNonNull(runtime, "runtime");
        RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> animationArgument = Commands.argument("animation", ResourceLocationArgument.id())
            .suggests((context, builder) -> suggestAnimations(library, builder))
            .executes(context -> play(context, library, runtime, 1.0))
            .then(
                Commands.argument("speed", DoubleArgumentType.doubleArg(0.05, 8.0))
                    .executes(context -> play(context, library, runtime, DoubleArgumentType.getDouble(context, "speed")))
            );
        LiteralArgumentBuilder<CommandSourceStack> editor = Commands.literal("editor")
            .executes(context -> openEditor(context, library, runtime, null))
            .then(
                Commands.argument("animation", ResourceLocationArgument.id())
                    .suggests((context, builder) -> suggestAnimations(library, builder))
                    .executes(context -> openEditor(context, library, runtime, ResourceLocationArgument.getId(context, "animation")))
            );
        LiteralArgumentBuilder<CommandSourceStack> thirdPerson = Commands.literal("thirdperson")
            .then(editor)
            .then(Commands.literal("play").then(animationArgument))
            .then(Commands.literal("pause").executes(context -> control(context, runtime, MinefinityClientAnimationCommands.ControlCommand.PAUSE, 1.0)))
            .then(Commands.literal("resume").executes(context -> control(context, runtime, MinefinityClientAnimationCommands.ControlCommand.RESUME, 1.0)))
            .then(
                Commands.literal("speed")
                    .then(
                        Commands.argument("speed", DoubleArgumentType.doubleArg(0.05, 8.0))
                            .executes(
                                context -> control(
                                    context, runtime, MinefinityClientAnimationCommands.ControlCommand.SPEED, DoubleArgumentType.getDouble(context, "speed")
                                )
                            )
                    )
            )
            .then(Commands.literal("stop").executes(context -> stop(context, runtime)))
            .then(Commands.literal("list").executes(context -> list(context, library)))
            .then(Commands.literal("reload").executes(context -> reload(context, library)));
        dispatcher.register(Commands.literal("minefinity").then(Commands.literal("core").then(Commands.literal("anim").then(thirdPerson))));
    }

    private static int openEditor(
        CommandContext<CommandSourceStack> context,
        MinefinityAnimationLibrary library,
        MinefinityClientAnimationCommands.CommandRuntime runtime,
        ResourceLocation animationId
    ) throws CommandSyntaxException {
        MinefinityAnimationLibrary.Snapshot snapshot = reloadLibrary(library);
        if (animationId != null && snapshot.find(animationId).isEmpty()) {
            throw UNKNOWN_ANIMATION.create(animationId.toString());
        }

        try {
            if (animationId == null) {
                runtime.openEditor(snapshot);
            } else {
                runtime.openEditor(snapshot, animationId);
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Could not open the Minefinity third-person animation editor", exception);
            throw OPERATION_FAILED.create(usefulMessage(exception));
        }

        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.minefinity_core.animation.editor_opened", snapshot.entries().size(), snapshot.problems().size()), false
            );
        return 1;
    }

    private static int control(
        CommandContext<CommandSourceStack> context,
        MinefinityClientAnimationCommands.CommandRuntime runtime,
        MinefinityClientAnimationCommands.ControlCommand control,
        double speed
    ) throws CommandSyntaxException {
        try {
            boolean sent = switch (control) {
                case PAUSE -> runtime.requestPause();
                case RESUME -> runtime.requestResume();
                case SPEED -> runtime.requestSpeed(speed);
            };
            if (!sent) {
                throw NOT_CONNECTED.create();
            }
        } catch (CommandSyntaxException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw OPERATION_FAILED.create(usefulMessage(exception));
        }

        context.getSource()
            .sendSuccess(
                () -> control == MinefinityClientAnimationCommands.ControlCommand.SPEED
                    ? Component.translatable(control.translationKey, speed)
                    : Component.translatable(control.translationKey),
                false
            );
        return 1;
    }

    private static int play(
        CommandContext<CommandSourceStack> context, MinefinityAnimationLibrary library, MinefinityClientAnimationCommands.CommandRuntime runtime, double speed
    ) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "animation");
        MinefinityAnimationLibrary.Snapshot snapshot = reloadLibrary(library);
        MinefinityAnimationClip clip = snapshot.find(id).map(MinefinityAnimationLibrary.Entry::clip).orElseThrow(() -> UNKNOWN_ANIMATION.create(id.toString()));

        try {
            if (!runtime.requestPlay(clip, speed)) {
                throw NOT_CONNECTED.create();
            }
        } catch (CommandSyntaxException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw OPERATION_FAILED.create(usefulMessage(exception));
        }

        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.minefinity_core.animation.play_requested", clip.displayName(), clip.id().toString(), speed), false
            );
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> context, MinefinityClientAnimationCommands.CommandRuntime runtime) throws CommandSyntaxException {
        try {
            if (!runtime.requestStop()) {
                throw NOT_CONNECTED.create();
            }
        } catch (CommandSyntaxException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw OPERATION_FAILED.create(usefulMessage(exception));
        }

        context.getSource().sendSuccess(() -> Component.translatable("commands.minefinity_core.animation.stop_requested"), false);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context, MinefinityAnimationLibrary library) throws CommandSyntaxException {
        MinefinityAnimationLibrary.Snapshot snapshot = reloadLibrary(library);
        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.minefinity_core.animation.library_reloaded", snapshot.entries().size(), snapshot.problems().size()),
                false
            );
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context, MinefinityAnimationLibrary library) throws CommandSyntaxException {
        MinefinityAnimationLibrary.Snapshot snapshot = reloadLibrary(library);
        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.minefinity_core.animation.list_header", snapshot.entries().size(), snapshot.problems().size()), false
            );

        for (MinefinityAnimationLibrary.Entry entry : snapshot.entries()) {
            String playCommand = "/minefinity core anim thirdperson play " + entry.id();
            Component line = Component.literal(entry.id().toString())
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(Action.RUN_COMMAND, playCommand)));
            context.getSource().sendSuccess(() -> line, false);
        }

        return 1;
    }

    private static CompletableFuture<Suggestions> suggestAnimations(MinefinityAnimationLibrary library, SuggestionsBuilder builder) {
        try {
            MinefinityAnimationLibrary.Snapshot snapshot = library.reload();
            return SharedSuggestionProvider.suggestResource(snapshot.entries().stream().map(MinefinityAnimationLibrary.Entry::id).toList(), builder);
        } catch (IOException exception) {
            LOGGER.warn("Could not refresh Minefinity animation command suggestions", exception);
            return builder.buildFuture();
        }
    }

    private static MinefinityAnimationLibrary.Snapshot reloadLibrary(MinefinityAnimationLibrary library) throws CommandSyntaxException {
        try {
            return library.reload();
        } catch (IOException exception) {
            LOGGER.error("Could not reload the Minefinity third-person animation library", exception);
            throw LIBRARY_RELOAD_FAILED.create();
        }
    }

    private static String usefulMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message != null && !message.isBlank() ? message : exception.getClass().getSimpleName();
    }

    @Internal
    public interface CommandRuntime {
        void openEditor(MinefinityAnimationLibrary.Snapshot var1);

        default void openEditor(MinefinityAnimationLibrary.Snapshot snapshot, ResourceLocation animationId) {
            this.openEditor(snapshot);
        }

        boolean requestPlay(MinefinityAnimationClip var1, double var2);

        boolean requestStop();

        default boolean requestPause() {
            return false;
        }

        default boolean requestResume() {
            return false;
        }

        default boolean requestSpeed(double speed) {
            return false;
        }
    }

    private enum ControlCommand {
        PAUSE("commands.minefinity_core.animation.pause_requested"),
        RESUME("commands.minefinity_core.animation.resume_requested"),
        SPEED("commands.minefinity_core.animation.speed_requested");

        private final String translationKey;

        ControlCommand(String translationKey) {
            this.translationKey = translationKey;
        }
    }
}
