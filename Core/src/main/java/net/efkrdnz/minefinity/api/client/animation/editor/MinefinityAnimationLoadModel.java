package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import net.efkrdnz.minefinity.api.animation.library.MinefinityAnimationLibrary;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationLoadModel {
    private final int pageSize;
    private MinefinityAnimationLibrary.Snapshot snapshot;
    private String query = "";
    private ResourceLocation selectedId;
    private int pageIndex;

    public MinefinityAnimationLoadModel(MinefinityAnimationLibrary.Snapshot snapshot, int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("Animation load page size must be positive");
        }

        this.pageSize = pageSize;
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        this.selectFirstAvailable();
    }

    public MinefinityAnimationLibrary.Snapshot snapshot() {
        return this.snapshot;
    }

    public String query() {
        return this.query;
    }

    public int pageIndex() {
        return this.pageIndex;
    }

    public int pageCount() {
        return Math.max(1, (this.matchingEntries().size() + this.pageSize - 1) / this.pageSize);
    }

    public boolean hasPreviousPage() {
        return this.pageIndex > 0;
    }

    public boolean hasNextPage() {
        return this.pageIndex + 1 < this.pageCount();
    }

    public List<MinefinityAnimationLibrary.Entry> matchingEntries() {
        if (this.query.isEmpty()) {
            return this.snapshot.entries();
        }

        String normalizedQuery = this.query.toLowerCase(Locale.ROOT);
        return this.snapshot
            .entries()
            .stream()
            .filter(
                entry -> entry.id().toString().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    || entry.clip().displayName().toLowerCase(Locale.ROOT).contains(normalizedQuery)
            )
            .toList();
    }

    public List<MinefinityAnimationLibrary.Entry> visibleEntries() {
        List<MinefinityAnimationLibrary.Entry> matching = this.matchingEntries();
        int first = Math.min(this.pageIndex * this.pageSize, matching.size());
        int end = Math.min(first + this.pageSize, matching.size());
        return List.copyOf(matching.subList(first, end));
    }

    public Optional<MinefinityAnimationLibrary.Entry> selectedEntry() {
        return this.selectedId == null ? Optional.empty() : this.snapshot.find(this.selectedId);
    }

    public void setQuery(String query) {
        this.query = Objects.requireNonNull(query, "query").trim();
        List<MinefinityAnimationLibrary.Entry> matching = this.matchingEntries();
        if (this.selectedId == null || matching.stream().noneMatch(entry -> entry.id().equals(this.selectedId))) {
            this.selectedId = matching.isEmpty() ? null : matching.getFirst().id();
        }

        this.pageIndex = this.pageContainingSelection(matching);
    }

    public void select(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        List<MinefinityAnimationLibrary.Entry> matching = this.matchingEntries();
        int index = indexOf(matching, id);
        if (index < 0) {
            throw new IllegalArgumentException("Animation is not visible in the load model: " + id);
        }

        this.selectedId = id;
        this.pageIndex = index / this.pageSize;
    }

    public boolean changePage(int delta) {
        int nextPage = Math.max(0, Math.min(this.pageIndex + delta, this.pageCount() - 1));
        if (nextPage == this.pageIndex) {
            return false;
        }

        this.pageIndex = nextPage;
        List<MinefinityAnimationLibrary.Entry> visible = this.visibleEntries();
        this.selectedId = visible.isEmpty() ? null : visible.getFirst().id();
        return true;
    }

    public void replaceSnapshot(MinefinityAnimationLibrary.Snapshot snapshot, ResourceLocation preferredId) {
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        ResourceLocation candidate = preferredId != null ? preferredId : this.selectedId;
        List<MinefinityAnimationLibrary.Entry> matching = this.matchingEntries();
        if (candidate != null && indexOf(matching, candidate) >= 0) {
            this.selectedId = candidate;
        } else {
            this.selectedId = matching.isEmpty() ? null : matching.getFirst().id();
        }

        this.pageIndex = this.pageContainingSelection(matching);
    }

    private void selectFirstAvailable() {
        this.selectedId = this.snapshot.entries().isEmpty() ? null : this.snapshot.entries().getFirst().id();
        this.pageIndex = 0;
    }

    private int pageContainingSelection(List<MinefinityAnimationLibrary.Entry> entries) {
        int index = this.selectedId == null ? -1 : indexOf(entries, this.selectedId);
        return index < 0 ? 0 : index / this.pageSize;
    }

    private static int indexOf(List<MinefinityAnimationLibrary.Entry> entries, ResourceLocation id) {
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index).id().equals(id)) {
                return index;
            }
        }

        return -1;
    }
}
