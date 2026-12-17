package net.efkrdnz.minefinityironman.jarvis.navigation;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public final class JarvisPlayerMemory {
    public static final String DATA_KEY = "MinefinityIronManJarvisMemory";
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_PLACES = 128;
    public static final int MAX_PLACE_NAME_CODE_POINTS = 48;
    private static final int MAX_AUTOMATIC_SEQUENCE = 1000000;
    private static final String VERSION_TAG = "Version";
    private static final String HOME_TAG = "Home";
    private static final String PLACES_TAG = "Places";
    private static final String NEXT_AUTOMATIC_TAG = "NextAutomaticPlace";
    private static final String EXTENSIONS_TAG = "Extensions";
    private static final String KEY_TAG = "Key";
    private static final String NAME_TAG = "Name";
    private static final String DIMENSION_TAG = "Dimension";
    private static final String X_TAG = "X";
    private static final String Y_TAG = "Y";
    private static final String Z_TAG = "Z";

    private JarvisPlayerMemory() {
    }

    public static Optional<JarvisPlayerMemory.HomeLocation> getHome(Player player) {
        return read(player).flatMap(JarvisPlayerMemory.MemoryBook::home);
    }

    public static boolean hasUnsupportedFormat(Player player) {
        Objects.requireNonNull(player, "player");
        CompoundTag persistentData = player.getPersistentData();
        return persistentData.contains("MinefinityIronManJarvisMemory", 10) && futureVersion(persistentData.getCompound("MinefinityIronManJarvisMemory"));
    }

    public static List<JarvisPlayerMemory.SavedPlace> listPlaces(Player player) {
        return read(player).map(JarvisPlayerMemory.MemoryBook::places).orElseGet(List::of);
    }

    public static Optional<JarvisPlayerMemory.SavedPlace> getPlace(Player player, String requestedName) {
        String key;
        try {
            key = canonicalKey(normalizePlaceName(requestedName));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }

        return read(player).flatMap(book -> book.places().stream().filter(place -> place.key().equals(key)).findFirst());
    }

    public static JarvisPlayerMemory.HomeSaveResult saveHome(Player player, ResourceLocation dimension, BlockPos position) {
        Objects.requireNonNull(player, "player");
        return saveHome(player.getPersistentData(), dimension, position);
    }

    static JarvisPlayerMemory.HomeSaveResult saveHome(CompoundTag persistentData, ResourceLocation dimension, BlockPos position) {
        JarvisPlayerMemory.HomeLocation home = new JarvisPlayerMemory.HomeLocation(dimension, position);
        JarvisPlayerMemory.MutableMemory memory = mutable(persistentData);
        if (!memory.supported()) {
            return new JarvisPlayerMemory.HomeSaveResult(JarvisPlayerMemory.HomeSaveStatus.UNSUPPORTED_FORMAT, home);
        }

        JarvisPlayerMemory.HomeSaveStatus status = memory.book()
            .home()
            .map(existing -> existing.equals(home) ? JarvisPlayerMemory.HomeSaveStatus.UNCHANGED : JarvisPlayerMemory.HomeSaveStatus.UPDATED)
            .orElse(JarvisPlayerMemory.HomeSaveStatus.CREATED);
        write(persistentData, memory.book().withHome(Optional.of(home)));
        return new JarvisPlayerMemory.HomeSaveResult(status, home);
    }

    public static JarvisPlayerMemory.PlaceSaveResult savePlace(Player player, String requestedName, ResourceLocation dimension, BlockPos position) {
        Objects.requireNonNull(player, "player");
        return savePlace(player.getPersistentData(), requestedName, dimension, position);
    }

    static JarvisPlayerMemory.PlaceSaveResult savePlace(CompoundTag persistentData, String requestedName, ResourceLocation dimension, BlockPos position) {
        String displayName = normalizePlaceName(requestedName);
        JarvisPlayerMemory.StoredLocation location = new JarvisPlayerMemory.StoredLocation(dimension, position);
        JarvisPlayerMemory.MutableMemory memory = mutable(persistentData);
        if (!memory.supported()) {
            return JarvisPlayerMemory.PlaceSaveResult.unsupported(displayName, location);
        }

        String key = canonicalKey(displayName);
        List<JarvisPlayerMemory.SavedPlace> places = new ArrayList<>(memory.book().places());

        for (int index = 0; index < places.size(); index++) {
            JarvisPlayerMemory.SavedPlace existing = places.get(index);
            if (existing.key().equals(key)) {
                JarvisPlayerMemory.SavedPlace updated = new JarvisPlayerMemory.SavedPlace(existing.key(), existing.name(), location);
                JarvisPlayerMemory.PlaceSaveStatus status = existing.location().equals(location)
                    ? JarvisPlayerMemory.PlaceSaveStatus.UNCHANGED
                    : JarvisPlayerMemory.PlaceSaveStatus.UPDATED;
                places.set(index, updated);
                write(persistentData, memory.book().withPlaces(places));
                return new JarvisPlayerMemory.PlaceSaveResult(status, updated.name(), updated.location());
            }
        }

        if (places.size() >= 128) {
            return JarvisPlayerMemory.PlaceSaveResult.capacity(displayName, location);
        }

        JarvisPlayerMemory.SavedPlace created = new JarvisPlayerMemory.SavedPlace(key, displayName, location);
        places.add(created);
        write(persistentData, memory.book().withPlaces(places));
        return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.CREATED, created.name(), created.location());
    }

    public static JarvisPlayerMemory.PlaceSaveResult saveAutomaticPlace(Player player, ResourceLocation dimension, BlockPos position) {
        Objects.requireNonNull(player, "player");
        return saveAutomaticPlace(player.getPersistentData(), dimension, position);
    }

    static JarvisPlayerMemory.PlaceSaveResult saveAutomaticPlace(CompoundTag persistentData, ResourceLocation dimension, BlockPos position) {
        JarvisPlayerMemory.StoredLocation location = new JarvisPlayerMemory.StoredLocation(dimension, position);
        JarvisPlayerMemory.MutableMemory memory = mutable(persistentData);
        if (!memory.supported()) {
            return JarvisPlayerMemory.PlaceSaveResult.unsupported("Location", location);
        }

        if (memory.book().home().map(home -> home.location().equals(location)).orElse(false)) {
            return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.ALREADY_SAVED, "Home Base", location);
        }

        for (JarvisPlayerMemory.SavedPlace place : memory.book().places()) {
            if (place.location().equals(location)) {
                return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.ALREADY_SAVED, place.name(), place.location());
            }
        }

        if (memory.book().places().size() >= 128) {
            return JarvisPlayerMemory.PlaceSaveResult.capacity("Location", location);
        }

        int sequence = Math.max(1, memory.book().nextAutomaticPlace());
        Map<String, JarvisPlayerMemory.SavedPlace> byKey = placesByKey(memory.book().places());

        String displayName;
        String key;
        do {
            displayName = "Location " + sequence;
            key = canonicalKey(displayName);
            if (++sequence > 1000000) {
                sequence = 1;
            }
        } while (byKey.containsKey(key) && sequence != memory.book().nextAutomaticPlace());

        if (byKey.containsKey(key)) {
            return JarvisPlayerMemory.PlaceSaveResult.capacity("Location", location);
        }

        JarvisPlayerMemory.SavedPlace created = new JarvisPlayerMemory.SavedPlace(key, displayName, location);
        List<JarvisPlayerMemory.SavedPlace> places = new ArrayList<>(memory.book().places());
        places.add(created);
        write(persistentData, new JarvisPlayerMemory.MemoryBook(memory.book().home(), places, sequence, memory.book().extensions()));
        return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.CREATED, created.name(), created.location());
    }

    public static JarvisPlayerMemory.ForgetPlaceStatus forgetPlace(Player player, String requestedName) {
        Objects.requireNonNull(player, "player");
        return forgetPlace(player.getPersistentData(), requestedName);
    }

    static JarvisPlayerMemory.ForgetPlaceStatus forgetPlace(CompoundTag persistentData, String requestedName) {
        String key;
        try {
            key = canonicalKey(normalizePlaceName(requestedName));
        } catch (IllegalArgumentException exception) {
            return JarvisPlayerMemory.ForgetPlaceStatus.NOT_FOUND;
        }

        JarvisPlayerMemory.MutableMemory memory = mutable(persistentData);
        if (!memory.supported()) {
            return JarvisPlayerMemory.ForgetPlaceStatus.UNSUPPORTED_FORMAT;
        }

        List<JarvisPlayerMemory.SavedPlace> places = new ArrayList<>(memory.book().places());
        boolean removed = places.removeIf(place -> place.key().equals(key));
        if (!removed) {
            return JarvisPlayerMemory.ForgetPlaceStatus.NOT_FOUND;
        }

        write(persistentData, memory.book().withPlaces(places));
        return JarvisPlayerMemory.ForgetPlaceStatus.REMOVED;
    }

    public static void clearHome(Player player) {
        Objects.requireNonNull(player, "player");
        CompoundTag persistentData = player.getPersistentData();
        JarvisPlayerMemory.MutableMemory memory = mutable(persistentData);
        if (memory.supported() && !memory.book().home().isEmpty()) {
            write(persistentData, memory.book().withHome(Optional.empty()));
        }
    }

    public static void copy(Player original, Player replacement) {
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(replacement, "replacement");
        copyPersistentData(original.getPersistentData(), replacement.getPersistentData());
    }

    public static String normalizePlaceName(String value) {
        String normalized = Normalizer.normalize(Objects.requireNonNull(value, "placeName"), Form.NFKC)
            .replaceAll("[\\p{Cntrl}]", "")
            .replaceAll("\\s+", " ")
            .trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Place name cannot be blank");
        } else if (normalized.codePointCount(0, normalized.length()) > 48) {
            throw new IllegalArgumentException("Place name exceeds 48 characters");
        } else if (isReservedHomeName(normalized)) {
            throw new IllegalArgumentException("Home Base uses the dedicated Home memory");
        } else {
            return normalized;
        }
    }

    public static boolean isReservedHomeName(String value) {
        if (value == null) {
            return false;
        }

        String compact = Normalizer.normalize(value, Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
        return compact.equals("home") || compact.equals("homebase");
    }

    static CompoundTag encode(JarvisPlayerMemory.HomeLocation home) {
        return encodeBook(new JarvisPlayerMemory.MemoryBook(Optional.of(home), List.of(), 1, new CompoundTag()));
    }

    static Optional<JarvisPlayerMemory.HomeLocation> decodeHome(CompoundTag tag) {
        return decodeBook(tag).flatMap(JarvisPlayerMemory.MemoryBook::home);
    }

    static Optional<JarvisPlayerMemory.MemoryBook> decodeBook(CompoundTag tag) {
        if (tag != null && tag.contains("Version", 3)) {
            int version = tag.getInt("Version");
            if (version != 1) {
                return Optional.empty();
            }

            Optional<JarvisPlayerMemory.HomeLocation> home = tag.contains("Home", 10) ? decodeHomeLocation(tag.getCompound("Home")) : Optional.empty();
            LinkedHashMap<String, JarvisPlayerMemory.SavedPlace> places = new LinkedHashMap<>();
            if (tag.contains("Places", 9)) {
                ListTag list = tag.getList("Places", 10);

                for (int index = 0; index < list.size() && places.size() < 128; index++) {
                    decodePlace(list.getCompound(index)).ifPresent(place -> places.putIfAbsent(place.key(), place));
                }
            }

            int next = tag.contains("NextAutomaticPlace", 3) ? Math.clamp(tag.getInt("NextAutomaticPlace"), 1, 1000000) : 1;
            CompoundTag extensions = tag.contains("Extensions", 10) ? tag.getCompound("Extensions").copy() : new CompoundTag();
            preserveUnknownRootSections(tag, extensions);
            return Optional.of(new JarvisPlayerMemory.MemoryBook(home, List.copyOf(places.values()), next, extensions));
        } else {
            return Optional.empty();
        }
    }

    static void copyPersistentData(CompoundTag originalData, CompoundTag replacementData) {
        replacementData.remove("MinefinityIronManJarvisMemory");
        if (originalData.contains("MinefinityIronManJarvisMemory", 10)) {
            CompoundTag original = originalData.getCompound("MinefinityIronManJarvisMemory");
            if (futureVersion(original)) {
                replacementData.put("MinefinityIronManJarvisMemory", original.copy());
            } else {
                decodeBook(original).ifPresent(book -> replacementData.put("MinefinityIronManJarvisMemory", encodeBook(book)));
            }
        }
    }

    private static Optional<JarvisPlayerMemory.MemoryBook> read(Player player) {
        Objects.requireNonNull(player, "player");
        CompoundTag persistentData = player.getPersistentData();
        if (!persistentData.contains("MinefinityIronManJarvisMemory", 10)) {
            return Optional.of(JarvisPlayerMemory.MemoryBook.empty());
        }

        CompoundTag encoded = persistentData.getCompound("MinefinityIronManJarvisMemory");
        return decodeBook(encoded);
    }

    private static JarvisPlayerMemory.MutableMemory mutable(CompoundTag persistentData) {
        Objects.requireNonNull(persistentData, "persistentData");
        if (!persistentData.contains("MinefinityIronManJarvisMemory", 10)) {
            return new JarvisPlayerMemory.MutableMemory(true, JarvisPlayerMemory.MemoryBook.empty());
        }

        CompoundTag encoded = persistentData.getCompound("MinefinityIronManJarvisMemory");
        return futureVersion(encoded)
            ? new JarvisPlayerMemory.MutableMemory(false, JarvisPlayerMemory.MemoryBook.empty())
            : new JarvisPlayerMemory.MutableMemory(true, decodeBook(encoded).orElseGet(JarvisPlayerMemory.MemoryBook::empty));
    }

    private static void write(CompoundTag persistentData, JarvisPlayerMemory.MemoryBook book) {
        persistentData.put("MinefinityIronManJarvisMemory", encodeBook(book));
    }

    static CompoundTag encodeBook(JarvisPlayerMemory.MemoryBook book) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", 1);
        book.home().ifPresent(home -> tag.put("Home", encodeLocation(home.location())));
        ListTag places = new ListTag();

        for (JarvisPlayerMemory.SavedPlace place : book.places()) {
            places.add(encodePlace(place));
        }

        tag.put("Places", places);
        tag.putInt("NextAutomaticPlace", Math.clamp(book.nextAutomaticPlace(), 1, 1000000));
        tag.put("Extensions", book.extensions().copy());
        return tag;
    }

    private static CompoundTag encodePlace(JarvisPlayerMemory.SavedPlace place) {
        CompoundTag tag = encodeLocation(place.location());
        tag.putString("Key", place.key());
        tag.putString("Name", place.name());
        return tag;
    }

    private static CompoundTag encodeLocation(JarvisPlayerMemory.StoredLocation location) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Dimension", location.dimension().toString());
        tag.putInt("X", location.position().getX());
        tag.putInt("Y", location.position().getY());
        tag.putInt("Z", location.position().getZ());
        return tag;
    }

    private static Optional<JarvisPlayerMemory.HomeLocation> decodeHomeLocation(CompoundTag tag) {
        return decodeLocation(tag).map(location -> new JarvisPlayerMemory.HomeLocation(location.dimension(), location.position()));
    }

    private static Optional<JarvisPlayerMemory.SavedPlace> decodePlace(CompoundTag tag) {
        if (!tag.contains("Name", 8)) {
            return Optional.empty();
        }

        String name;
        try {
            name = normalizePlaceName(tag.getString("Name"));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }

        String key = canonicalKey(name);
        return tag.contains("Key", 8) && !canonicalKey(tag.getString("Key")).equals(key)
            ? Optional.empty()
            : decodeLocation(tag).map(location -> new JarvisPlayerMemory.SavedPlace(key, name, location));
    }

    private static Optional<JarvisPlayerMemory.StoredLocation> decodeLocation(CompoundTag tag) {
        if (tag.contains("Dimension", 8) && tag.contains("X", 3) && tag.contains("Y", 3) && tag.contains("Z", 3)) {
            ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
            BlockPos position = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
            return dimension != null && JarvisHomeMemory.isValidPosition(position)
                ? Optional.of(new JarvisPlayerMemory.StoredLocation(dimension, position))
                : Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    private static void preserveUnknownRootSections(CompoundTag encoded, CompoundTag extensions) {
        for (String key : encoded.getAllKeys()) {
            if (!key.equals("Version") && !key.equals("Home") && !key.equals("Places") && !key.equals("NextAutomaticPlace") && !key.equals("Extensions")) {
                Tag value = encoded.get(key);
                if (value != null) {
                    extensions.put(key, value.copy());
                }
            }
        }
    }

    private static Map<String, JarvisPlayerMemory.SavedPlace> placesByKey(List<JarvisPlayerMemory.SavedPlace> places) {
        LinkedHashMap<String, JarvisPlayerMemory.SavedPlace> result = new LinkedHashMap<>();

        for (JarvisPlayerMemory.SavedPlace place : places) {
            result.putIfAbsent(place.key(), place);
        }

        return result;
    }

    private static String canonicalKey(String name) {
        return Normalizer.normalize(name, Form.NFKC).toLowerCase(Locale.ROOT);
    }

    private static boolean futureVersion(CompoundTag tag) {
        return tag.contains("Version", 3) && tag.getInt("Version") > 1;
    }

    public enum ForgetPlaceStatus {
        REMOVED,
        NOT_FOUND,
        UNSUPPORTED_FORMAT;
    }

    public record HomeLocation(JarvisPlayerMemory.StoredLocation location) {
        public HomeLocation {
            location = Objects.requireNonNull(location, "location");
        }

        public HomeLocation(ResourceLocation dimension, BlockPos position) {
            this(new JarvisPlayerMemory.StoredLocation(dimension, position));
        }

        public ResourceLocation dimension() {
            return this.location.dimension();
        }

        public BlockPos position() {
            return this.location.position();
        }
    }

    public record HomeSaveResult(JarvisPlayerMemory.HomeSaveStatus status, JarvisPlayerMemory.HomeLocation home) {
        public HomeSaveResult {
            status = Objects.requireNonNull(status, "status");
            home = Objects.requireNonNull(home, "home");
        }
    }

    public enum HomeSaveStatus {
        CREATED,
        UPDATED,
        UNCHANGED,
        UNSUPPORTED_FORMAT;
    }

    record MemoryBook(
        Optional<JarvisPlayerMemory.HomeLocation> home, List<JarvisPlayerMemory.SavedPlace> places, int nextAutomaticPlace, CompoundTag extensions
    ) {
        MemoryBook {
            home = Objects.requireNonNull(home, "home");
            places = List.copyOf(Objects.requireNonNull(places, "places"));
            extensions = Objects.requireNonNull(extensions, "extensions").copy();
        }

        private static JarvisPlayerMemory.MemoryBook empty() {
            return new JarvisPlayerMemory.MemoryBook(Optional.empty(), List.of(), 1, new CompoundTag());
        }

        private JarvisPlayerMemory.MemoryBook withHome(Optional<JarvisPlayerMemory.HomeLocation> replacement) {
            return new JarvisPlayerMemory.MemoryBook(replacement, this.places, this.nextAutomaticPlace, this.extensions);
        }

        private JarvisPlayerMemory.MemoryBook withPlaces(List<JarvisPlayerMemory.SavedPlace> replacement) {
            return new JarvisPlayerMemory.MemoryBook(this.home, replacement, this.nextAutomaticPlace, this.extensions);
        }
    }

    private record MutableMemory(boolean supported, JarvisPlayerMemory.MemoryBook book) {
    }

    public record PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus status, String name, JarvisPlayerMemory.StoredLocation location) {
        public PlaceSaveResult {
            status = Objects.requireNonNull(status, "status");
            name = Objects.requireNonNull(name, "name");
            location = Objects.requireNonNull(location, "location");
        }

        private static JarvisPlayerMemory.PlaceSaveResult capacity(String name, JarvisPlayerMemory.StoredLocation location) {
            return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.CAPACITY_REACHED, name, location);
        }

        private static JarvisPlayerMemory.PlaceSaveResult unsupported(String name, JarvisPlayerMemory.StoredLocation location) {
            return new JarvisPlayerMemory.PlaceSaveResult(JarvisPlayerMemory.PlaceSaveStatus.UNSUPPORTED_FORMAT, name, location);
        }
    }

    public enum PlaceSaveStatus {
        CREATED,
        UPDATED,
        UNCHANGED,
        ALREADY_SAVED,
        CAPACITY_REACHED,
        UNSUPPORTED_FORMAT;
    }

    public record SavedPlace(String key, String name, JarvisPlayerMemory.StoredLocation location) {
        public SavedPlace {
            key = Objects.requireNonNull(key, "key");
            name = JarvisPlayerMemory.normalizePlaceName(name);
            location = Objects.requireNonNull(location, "location");
            if (!key.equals(JarvisPlayerMemory.canonicalKey(name))) {
                throw new IllegalArgumentException("Saved-place key does not match its name");
            }
        }

        public ResourceLocation dimension() {
            return this.location.dimension();
        }

        public BlockPos position() {
            return this.location.position();
        }
    }

    public record StoredLocation(ResourceLocation dimension, BlockPos position) {
        public StoredLocation {
            dimension = Objects.requireNonNull(dimension, "dimension");
            position = Objects.requireNonNull(position, "position").immutable();
            if (!JarvisHomeMemory.isValidPosition(position)) {
                throw new IllegalArgumentException("Position is outside Minecraft coordinate bounds: " + position);
            }
        }
    }
}
