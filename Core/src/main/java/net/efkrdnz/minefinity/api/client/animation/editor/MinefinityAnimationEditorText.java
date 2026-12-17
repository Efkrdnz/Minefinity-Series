package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.Objects;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationEditorText {
    private MinefinityAnimationEditorText() {
    }

    public static Component translatable(String translationKey, Object... arguments) {
        Objects.requireNonNull(translationKey, "translationKey");
        Objects.requireNonNull(arguments, "arguments");
        Object[] safeArguments = new Object[arguments.length];

        for (int index = 0; index < arguments.length; index++) {
            safeArguments[index] = safeArgument(arguments[index]);
        }

        return Component.translatable(translationKey, safeArguments);
    }

    private static Object safeArgument(Object argument) {
        return !(argument instanceof Component) && !(argument instanceof Number) && !(argument instanceof Boolean) && !(argument instanceof String)
            ? String.valueOf(argument)
            : argument;
    }
}
