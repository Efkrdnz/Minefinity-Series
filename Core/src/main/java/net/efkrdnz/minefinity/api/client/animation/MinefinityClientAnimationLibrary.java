package net.efkrdnz.minefinity.api.client.animation;

import java.nio.file.Path;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.neoforged.fml.loading.FMLPaths;

public final class MinefinityClientAnimationLibrary {
    private static MinefinityAnimationLibrary library;

    private MinefinityClientAnimationLibrary() {
    }

    public static Path defaultRoot() {
        return FMLPaths.GAMEDIR.get().resolve("minefinity").resolve("animations").resolve("thirdperson").toAbsolutePath().normalize();
    }

    public static synchronized MinefinityAnimationLibrary library() {
        if (library == null) {
            library = new MinefinityAnimationLibrary(defaultRoot());
        }

        return library;
    }
}
