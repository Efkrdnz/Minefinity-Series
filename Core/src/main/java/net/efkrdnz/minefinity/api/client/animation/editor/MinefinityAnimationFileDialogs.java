package net.efkrdnz.minefinity.api.client.animation.editor;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

@Internal
public final class MinefinityAnimationFileDialogs {
    private MinefinityAnimationFileDialogs() {
    }

    public static Optional<Path> chooseImport(Component title, Path initialDirectory) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.json")).flip();
            String selected = TinyFileDialogs.tinyfd_openFileDialog(
                title.getString(), initialDirectory.toAbsolutePath().normalize().toString(), filters, "Minefinity animation JSON", false
            );
            return selected == null ? Optional.empty() : Optional.of(Path.of(selected).toAbsolutePath().normalize());
        }
    }

    public static Optional<Path> chooseExport(Component title, Path suggestedFile) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.json")).flip();
            String selected = TinyFileDialogs.tinyfd_saveFileDialog(
                title.getString(), suggestedFile.toAbsolutePath().normalize().toString(), filters, "Minefinity animation JSON"
            );
            if (selected == null) {
                return Optional.empty();
            }

            Path path = Path.of(selected).toAbsolutePath().normalize();
            if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")) {
                path = path.resolveSibling(path.getFileName() + ".json");
            }

            return Optional.of(path);
        }
    }

    public static boolean confirmReplace(Component title, Component message) {
        return TinyFileDialogs.tinyfd_messageBox(title.getString(), message.getString(), "yesno", "warning", false);
    }
}
