package net.efkrdnz.minefinity.api.animation.library;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationCodec;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationLibrary {
    public static final long MAX_FILE_BYTES = 33554432L;
    public static final int MAX_LIBRARY_FILES = 10000;
    private static final LinkOption[] NO_FOLLOW_LINKS = new LinkOption[]{LinkOption.NOFOLLOW_LINKS};
    private final Path root;
    private Map<ResourceLocation, MinefinityAnimationLibrary.Entry> entriesById = Map.of();
    private MinefinityAnimationLibrary.Snapshot snapshot = new MinefinityAnimationLibrary.Snapshot(0L, 0L, List.of(), List.of());

    public MinefinityAnimationLibrary(Path root) {
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
    }

    public Path root() {
        return this.root;
    }

    public synchronized MinefinityAnimationLibrary.Snapshot snapshot() {
        return this.snapshot;
    }

    public synchronized Optional<MinefinityAnimationLibrary.Entry> find(ResourceLocation id) {
        return Optional.ofNullable(this.entriesById.get(Objects.requireNonNull(id, "id")));
    }

    public synchronized Optional<MinefinityAnimationClip> load(ResourceLocation id) {
        return this.find(id).map(MinefinityAnimationLibrary.Entry::clip);
    }

    public synchronized MinefinityAnimationLibrary.Snapshot reload() throws IOException {
        Files.createDirectories(this.root);

        List<Path> files;
        try (Stream<Path> paths = Files.walk(this.root)) {
            files = paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                .filter(MinefinityAnimationLibrary::isJsonFile)
                .limit(10001L)
                .toList();
        }

        files = new ArrayList<>(files);
        files.sort(Comparator.comparing(path -> this.root.relativize(path).toString()));
        List<MinefinityAnimationLibrary.Problem> problems = new ArrayList<>();
        if (files.size() > 10000) {
            files.remove(files.size() - 1);
            problems.add(
                new MinefinityAnimationLibrary.Problem(this.root, "Animation library contains more than 10000 JSON files; excess files were not loaded")
            );
        }

        Map<ResourceLocation, MinefinityAnimationLibrary.Entry> loaded = new HashMap<>();

        for (Path file : files) {
            Path normalizedFile = file.toAbsolutePath().normalize();

            try {
                ResourceLocation expectedId = this.idForCanonicalPath(normalizedFile);
                BasicFileAttributes attributes = checkedAttributes(normalizedFile);
                MinefinityAnimationClip clip = readClip(normalizedFile, attributes.size());
                requireSupportedRig(clip);
                if (!expectedId.equals(clip.id())) {
                    throw new IllegalArgumentException("File path represents " + expectedId + " but JSON declares " + clip.id());
                }

                MinefinityAnimationLibrary.Entry previous = loaded.putIfAbsent(
                    clip.id(), new MinefinityAnimationLibrary.Entry(clip, normalizedFile, attributes.size(), attributes.lastModifiedTime().toMillis())
                );
                if (previous != null) {
                    throw new IllegalArgumentException("Duplicate animation ID " + clip.id());
                }
            } catch (IOException | IllegalArgumentException exception) {
                problems.add(new MinefinityAnimationLibrary.Problem(normalizedFile, usefulMessage(exception)));
            }
        }

        List<MinefinityAnimationLibrary.Entry> entries = new ArrayList<>(loaded.values());
        entries.sort(Comparator.comparing(entry -> entry.id().toString()));
        long nextRevision = this.snapshot.revision() == Long.MAX_VALUE ? Long.MAX_VALUE : this.snapshot.revision() + 1L;
        this.entriesById = Map.copyOf(loaded);
        this.snapshot = new MinefinityAnimationLibrary.Snapshot(nextRevision, System.currentTimeMillis(), entries, problems);
        return this.snapshot;
    }

    public MinefinityAnimationLibrary.Entry save(MinefinityAnimationClip clip) throws IOException {
        return this.save(clip, MinefinityAnimationLibrary.ConflictPolicy.FAIL);
    }

    public synchronized MinefinityAnimationLibrary.Entry save(MinefinityAnimationClip clip, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        Objects.requireNonNull(clip, "clip");
        Objects.requireNonNull(conflictPolicy, "conflictPolicy");
        requireSupportedRig(clip);
        this.writeLibraryClip(clip, conflictPolicy);
        this.reload();
        return this.requireEntry(clip.id());
    }

    public MinefinityAnimationLibrary.Entry importFile(Path source) throws IOException {
        return this.importFile(source, MinefinityAnimationLibrary.ConflictPolicy.FAIL);
    }

    public synchronized MinefinityAnimationLibrary.Entry importFile(Path source, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(conflictPolicy, "conflictPolicy");
        Path normalizedSource = source.toAbsolutePath().normalize();
        BasicFileAttributes attributes = checkedAttributes(normalizedSource);
        MinefinityAnimationClip clip = readClip(normalizedSource, attributes.size());
        return this.save(clip, conflictPolicy);
    }

    public Path exportFile(ResourceLocation id, Path destination) throws IOException {
        return this.exportFile(id, destination, MinefinityAnimationLibrary.ConflictPolicy.FAIL);
    }

    public synchronized Path exportFile(ResourceLocation id, Path destination, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        MinefinityAnimationLibrary.Entry entry = this.requireEntry(Objects.requireNonNull(id, "id"));
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(conflictPolicy, "conflictPolicy");
        Path normalizedDestination = destination.toAbsolutePath().normalize();
        Path parent = normalizedDestination.getParent();
        if (parent == null) {
            throw new IOException("Export destination must have a parent directory");
        }

        Files.createDirectories(parent);
        writeAtomically(normalizedDestination, MinefinityAnimationCodec.encode(entry.clip()) + "\n", conflictPolicy);
        return normalizedDestination;
    }

    public MinefinityAnimationLibrary.Entry rename(ResourceLocation currentId, ResourceLocation newId, String newDisplayName) throws IOException {
        return this.rename(currentId, newId, newDisplayName, MinefinityAnimationLibrary.ConflictPolicy.FAIL);
    }

    public synchronized MinefinityAnimationLibrary.Entry rename(
        ResourceLocation currentId, ResourceLocation newId, String newDisplayName, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy
    ) throws IOException {
        MinefinityAnimationLibrary.Entry current = this.requireEntry(Objects.requireNonNull(currentId, "currentId"));
        Objects.requireNonNull(newId, "newId");
        Objects.requireNonNull(conflictPolicy, "conflictPolicy");
        MinefinityAnimationClip renamed = new MinefinityAnimationClip(
            newId,
            current.clip().rigId(),
            newDisplayName,
            current.clip().durationMicros(),
            current.clip().framesPerSecond(),
            current.clip().loopMode(),
            current.clip().tracks()
        );
        requireSupportedRig(renamed);
        Path oldPath = current.file();
        Path newPath = this.pathFor(newId);
        if (oldPath.equals(newPath)) {
            this.writeLibraryClip(renamed, MinefinityAnimationLibrary.ConflictPolicy.REPLACE);
        } else {
            this.writeLibraryClip(renamed, conflictPolicy);

            try {
                if (Files.isSymbolicLink(oldPath)) {
                    throw new IOException("Refusing to delete a symbolic-link animation file: " + oldPath);
                }

                Files.delete(oldPath);
            } catch (IOException exception) {
                try {
                    this.reload();
                } catch (IOException reloadException) {
                    exception.addSuppressed(reloadException);
                }

                throw exception;
            }
        }

        this.reload();
        return this.requireEntry(newId);
    }

    public synchronized boolean delete(ResourceLocation id) throws IOException {
        MinefinityAnimationLibrary.Entry entry = this.entriesById.get(Objects.requireNonNull(id, "id"));
        if (entry == null) {
            return false;
        }

        if (Files.isSymbolicLink(entry.file())) {
            throw new IOException("Refusing to delete a symbolic-link animation file: " + entry.file());
        }

        boolean deleted = Files.deleteIfExists(entry.file());
        this.reload();
        return deleted;
    }

    public Path pathFor(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        String[] segments = checkedPathSegments(id);
        Path namespaceRoot = this.root.resolve(id.getNamespace()).normalize();
        Path result = namespaceRoot;

        for (int index = 0; index < segments.length; index++) {
            String name = index == segments.length - 1 ? segments[index] + ".json" : segments[index];
            result = result.resolve(name);
        }

        result = result.toAbsolutePath().normalize();
        if (result.startsWith(namespaceRoot) && result.startsWith(this.root)) {
            return result;
        } else {
            throw new IllegalArgumentException("Animation ID escapes the library root: " + id);
        }
    }

    private void writeLibraryClip(MinefinityAnimationClip clip, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        Path target = this.pathFor(clip.id());
        this.ensureSafeLibraryParent(target.getParent());
        if (Files.isSymbolicLink(target)) {
            throw new IOException("Refusing to replace a symbolic-link animation file: " + target);
        }

        writeAtomically(target, MinefinityAnimationCodec.encode(clip) + "\n", conflictPolicy);
    }

    private void ensureSafeLibraryParent(Path parent) throws IOException {
        if (parent != null && parent.startsWith(this.root)) {
            Files.createDirectories(this.root);
            Path current = this.root;

            for (Path segment : this.root.relativize(parent)) {
                current = current.resolve(segment);
                if (Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
                    if (Files.isSymbolicLink(current)) {
                        throw new IOException("Animation library path contains a symbolic link: " + current);
                    }

                    if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                        throw new IOException("Animation library path is not a directory: " + current);
                    }
                } else {
                    Files.createDirectory(current);
                }
            }
        } else {
            throw new IOException("Animation destination is outside the library root: " + parent);
        }
    }

    private static void writeAtomically(Path target, String content, MinefinityAnimationLibrary.ConflictPolicy conflictPolicy) throws IOException {
        if (conflictPolicy == MinefinityAnimationLibrary.ConflictPolicy.FAIL && Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(target.toString());
        }

        Path parent = target.getParent();
        if (parent == null) {
            throw new IOException("Animation destination must have a parent directory");
        }

        Path temporary = Files.createTempFile(parent, ".minefinity-animation-", ".tmp");

        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
            if (conflictPolicy == MinefinityAnimationLibrary.ConflictPolicy.FAIL) {
                Files.move(temporary, target);
            } else {
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private ResourceLocation idForCanonicalPath(Path file) {
        if (!file.startsWith(this.root)) {
            throw new IllegalArgumentException("Animation file is outside the library root");
        }

        Path relative = this.root.relativize(file);
        if (relative.getNameCount() < 2) {
            throw new IllegalArgumentException("Animation file must be inside a namespace directory");
        }

        String namespace = relative.getName(0).toString();
        String filename = relative.getFileName().toString();
        if (filename.endsWith(".json") && filename.length() != ".json".length()) {
            StringBuilder path = new StringBuilder();

            for (int index = 1; index < relative.getNameCount(); index++) {
                if (path.length() > 0) {
                    path.append('/');
                }

                String segment = relative.getName(index).toString();
                if (index == relative.getNameCount() - 1) {
                    segment = segment.substring(0, segment.length() - ".json".length());
                }

                path.append(segment);
            }

            ResourceLocation id = ResourceLocation.tryParse(namespace + ":" + path);
            if (id == null) {
                throw new IllegalArgumentException("Animation file path is not a valid namespaced ID");
            } else {
                checkedPathSegments(id);
                if (!this.pathFor(id).equals(file)) {
                    throw new IllegalArgumentException("Animation file does not use its canonical path");
                } else {
                    return id;
                }
            }
        } else {
            throw new IllegalArgumentException("Animation file must end with a non-empty .json name");
        }
    }

    private static String[] checkedPathSegments(ResourceLocation id) {
        String[] segments = id.getPath().split("/", -1);

        for (String segment : segments) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("Animation ID contains an unsafe path segment: " + id);
            }
        }

        return segments;
    }

    private static BasicFileAttributes checkedAttributes(Path source) throws IOException {
        if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new NoSuchFileException(source.toString());
        } else if (Files.isSymbolicLink(source)) {
            throw new IOException("Symbolic-link animation files are not supported: " + source);
        } else {
            BasicFileAttributes attributes = Files.readAttributes(source, BasicFileAttributes.class, NO_FOLLOW_LINKS);
            if (!attributes.isRegularFile()) {
                throw new IOException("Animation source is not a regular file: " + source);
            } else if (attributes.size() > 33554432L) {
                throw new IOException("Animation file exceeds the 33554432 byte limit: " + source);
            } else {
                return attributes;
            }
        }
    }

    private static MinefinityAnimationClip readClip(Path source, long expectedSize) throws IOException {
        if (expectedSize > 33554432L) {
            throw new IOException("Animation file exceeds the 33554432 byte limit: " + source);
        } else {
            String json = Files.readString(source, StandardCharsets.UTF_8);
            if (json.getBytes(StandardCharsets.UTF_8).length > 33554432L) {
                throw new IOException("Animation file grew beyond the 33554432 byte limit: " + source);
            } else {
                return MinefinityAnimationCodec.decode(json);
            }
        }
    }

    private static void requireSupportedRig(MinefinityAnimationClip clip) {
        if (!MinefinityAnimationBones.PLAYER_BIPED_RIG.equals(clip.rigId())) {
            throw new IllegalArgumentException("Unsupported third-person animation rig: " + clip.rigId());
        }
    }

    private MinefinityAnimationLibrary.Entry requireEntry(ResourceLocation id) {
        MinefinityAnimationLibrary.Entry entry = this.entriesById.get(id);
        if (entry == null) {
            throw new NoSuchElementException("Animation is not loaded: " + id);
        } else {
            return entry;
        }
    }

    private static boolean isJsonFile(Path path) {
        return path.getFileName().toString().endsWith(".json");
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        return message != null && !message.isBlank() ? message : exception.getClass().getSimpleName();
    }

    public enum ConflictPolicy {
        FAIL,
        REPLACE;
    }

    public record Entry(MinefinityAnimationClip clip, Path file, long sizeBytes, long lastModifiedMillis) {
        public Entry(MinefinityAnimationClip clip, Path file, long sizeBytes, long lastModifiedMillis) {
            Objects.requireNonNull(clip, "clip");
            file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
            if (sizeBytes >= 0L && lastModifiedMillis >= 0L) {
                this.clip = clip;
                this.file = file;
                this.sizeBytes = sizeBytes;
                this.lastModifiedMillis = lastModifiedMillis;
            } else {
                throw new IllegalArgumentException("Animation file metadata cannot be negative");
            }
        }

        public ResourceLocation id() {
            return this.clip.id();
        }
    }

    public record Problem(Path file, String message) {
        public Problem {
            file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
            message = Objects.requireNonNull(message, "message");
        }
    }

    public record Snapshot(
        long revision, long loadedAtMillis, List<MinefinityAnimationLibrary.Entry> entries, List<MinefinityAnimationLibrary.Problem> problems
    ) {
        public Snapshot(long revision, long loadedAtMillis, List<MinefinityAnimationLibrary.Entry> entries, List<MinefinityAnimationLibrary.Problem> problems) {
            if (revision >= 0L && loadedAtMillis >= 0L) {
                entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
                problems = List.copyOf(Objects.requireNonNull(problems, "problems"));
                this.revision = revision;
                this.loadedAtMillis = loadedAtMillis;
                this.entries = entries;
                this.problems = problems;
            } else {
                throw new IllegalArgumentException("Animation library snapshot metadata cannot be negative");
            }
        }

        public Optional<MinefinityAnimationLibrary.Entry> find(ResourceLocation id) {
            Objects.requireNonNull(id, "id");
            return this.entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
        }

        public Set<ResourceLocation> ids() {
            return this.entries.stream().map(MinefinityAnimationLibrary.Entry::id).collect(Collectors.toUnmodifiableSet());
        }
    }
}
