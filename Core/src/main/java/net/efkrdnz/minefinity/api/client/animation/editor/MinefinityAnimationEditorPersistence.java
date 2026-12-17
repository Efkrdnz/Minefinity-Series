package net.efkrdnz.minefinity.api.client.animation.editor;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationEditorPersistence {
    private MinefinityAnimationEditorPersistence() {
    }

    public static MinefinityAnimationEditorPersistence.SaveResult save(MinefinityAnimationLibrary library, MinefinityAnimationEditorDocument document) throws IOException {
        Objects.requireNonNull(library, "library");
        Objects.requireNonNull(document, "document");
        if (!document.isDirty()) {
            return new MinefinityAnimationEditorPersistence.SaveResult(
                MinefinityAnimationEditorPersistence.SaveOutcome.UNCHANGED, library.snapshot(), Optional.empty()
            );
        }

        MinefinityAnimationClip candidate = document.clip();
        MinefinityAnimationLibrary.Snapshot diskSnapshot = library.reload();
        Optional<MinefinityAnimationClip> baseline = document.savedBaseline();
        MinefinityAnimationLibrary.ConflictPolicy policy;
        if (baseline.isEmpty()) {
            if (diskSnapshot.find(candidate.id()).isPresent()) {
                return new MinefinityAnimationEditorPersistence.SaveResult(
                    MinefinityAnimationEditorPersistence.SaveOutcome.CONFLICT, diskSnapshot, Optional.empty()
                );
            }

            policy = MinefinityAnimationLibrary.ConflictPolicy.FAIL;
        } else {
            Optional<MinefinityAnimationLibrary.Entry> diskEntry = diskSnapshot.find(candidate.id());
            if (diskEntry.isEmpty() || !diskEntry.get().clip().equals(baseline.get())) {
                return new MinefinityAnimationEditorPersistence.SaveResult(
                    MinefinityAnimationEditorPersistence.SaveOutcome.CONFLICT, diskSnapshot, Optional.empty()
                );
            }

            policy = MinefinityAnimationLibrary.ConflictPolicy.REPLACE;
        }

        MinefinityAnimationLibrary.Entry saved = library.save(candidate, policy);
        document.markSaved();
        return new MinefinityAnimationEditorPersistence.SaveResult(
            MinefinityAnimationEditorPersistence.SaveOutcome.SAVED, library.snapshot(), Optional.of(saved)
        );
    }

    public enum SaveOutcome {
        SAVED,
        UNCHANGED,
        CONFLICT;
    }

    public record SaveResult(
        MinefinityAnimationEditorPersistence.SaveOutcome outcome,
        MinefinityAnimationLibrary.Snapshot snapshot,
        Optional<MinefinityAnimationLibrary.Entry> entry
    ) {
        public SaveResult {
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(snapshot, "snapshot");
            entry = Objects.requireNonNull(entry, "entry");
            if (outcome == MinefinityAnimationEditorPersistence.SaveOutcome.SAVED != entry.isPresent()) {
                throw new IllegalArgumentException("Only a successful editor save has an entry");
            }
        }
    }
}
