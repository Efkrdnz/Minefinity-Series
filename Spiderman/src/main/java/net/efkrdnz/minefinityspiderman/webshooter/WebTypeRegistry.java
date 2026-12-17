package net.efkrdnz.minefinityspiderman.webshooter;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

public final class WebTypeRegistry {
    private static final Map<ResourceLocation, WebType> TYPES = new ConcurrentHashMap<>();

    private WebTypeRegistry() {
    }

    public static WebType register(WebType type) {
        Objects.requireNonNull(type, "type");
        if (TYPES.putIfAbsent(type.id(), type) != null) {
            throw new IllegalStateException("Web type is already registered: " + type.id());
        } else {
            return type;
        }
    }

    public static Optional<WebType> get(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(TYPES.get(id));
    }

    public static boolean contains(ResourceLocation id) {
        return id != null && TYPES.containsKey(id);
    }

    public static List<WebType> all() {
        return TYPES.values().stream().sorted(Comparator.comparing(type -> type.id().toString())).toList();
    }

    public static List<WebType> selectable() {
        return all().stream().filter(WebType::isSelectable).toList();
    }

    public static boolean isEmpty() {
        return TYPES.isEmpty();
    }
}
