package net.efkrdnz.minefinity.api.client.animation.editor;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationLoadOperations {
    public static final String LOCAL_NAMESPACE = "minefinity_user";
    private final MinefinityAnimationLibrary library;

    public MinefinityAnimationLoadOperations(MinefinityAnimationLibrary library) {
        this.library = Objects.requireNonNull(library, "library");
    }

    public MinefinityAnimationLibrary.Snapshot reload() throws IOException {
        return this.library.reload();
    }

    public MinefinityAnimationLoadOperations.ChangeResult importFile(Path source, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        MinefinityAnimationLibrary.Entry entry = this.library
            .importFile(Objects.requireNonNull(source, "source"), Objects.requireNonNull(conflictPolicy, "conflictPolicy"));
        return new MinefinityAnimationLoadOperations.ChangeResult(entry, this.library.snapshot());
    }

    public MinefinityAnimationLoadOperations.ChangeResult rename(
        ResourceLocation currentId, ResourceLocation newId, String displayName, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy
    ) throws IOException {
        this.library.reload();
        MinefinityAnimationLibrary.Entry entry = this.library.rename(currentId, newId, displayName, Objects.requireNonNull(conflictPolicy, "conflictPolicy"));
        return new MinefinityAnimationLoadOperations.ChangeResult(entry, this.library.snapshot());
    }

    public MinefinityAnimationLoadOperations.DeleteResult delete(ResourceLocation id) throws IOException {
        this.library.reload();
        boolean deleted = this.library.delete(Objects.requireNonNull(id, "id"));
        return new MinefinityAnimationLoadOperations.DeleteResult(deleted, this.library.snapshot());
    }

    public Path exportFile(ResourceLocation id, Path destination, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        this.library.reload();
        return this.library.exportFile(id, destination, Objects.requireNonNull(conflictPolicy, "conflictPolicy"));
    }

    public static ResourceLocation parseAnimationId(String value) {
        String trimmed = Objects.requireNonNull(value, "value").trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Animation ID cannot be blank");
        }

        if (!trimmed.startsWith(":") && !trimmed.endsWith(":")) {
            String qualified = trimmed.indexOf(58) < 0 ? "minefinity_user:" + trimmed : trimmed;
            ResourceLocation id = ResourceLocation.tryParse(qualified);
            if (id == null) {
                throw new IllegalArgumentException("Invalid animation ID: " + value);
            }

            for (String segment : id.getPath().split("/", -1)) {
                if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                    throw new IllegalArgumentException("Animation ID contains an unsafe path: " + value);
                }
            }

            return id;
        } else {
            throw new IllegalArgumentException("Animation ID must include a non-empty namespace and path");
        }
    }

    public record ChangeResult(MinefinityAnimationLibrary.Entry entry, MinefinityAnimationLibrary.Snapshot snapshot) {
        public ChangeResult {
            Objects.requireNonNull(entry, "entry");
            Objects.requireNonNull(snapshot, "snapshot");
        }
    }

    public record DeleteResult(boolean deleted, MinefinityAnimationLibrary.Snapshot snapshot) {
        public DeleteResult {
            Objects.requireNonNull(snapshot, "snapshot");
        }
    }
}
