package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public record JarvisAiProvider(
    String id,
    String displayName,
    JarvisAiDialect dialect,
    String defaultBaseUrl,
    Set<JarvisAiRole> roles,
    boolean requiresKey,
    boolean editableBaseUrl,
    String keyUrl,
    String keyHint,
    JarvisAiProvider.Tier tier
) {
    public JarvisAiProvider {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(dialect, "dialect");
        Objects.requireNonNull(defaultBaseUrl, "defaultBaseUrl");
        roles = Set.copyOf(Objects.requireNonNull(roles, "roles"));
        if (roles.isEmpty()) {
            throw new IllegalArgumentException("Provider " + id + " must support at least one role");
        }

        keyUrl = keyUrl == null ? "" : keyUrl;
        keyHint = keyHint == null ? "" : keyHint;
        Objects.requireNonNull(tier, "tier");
    }

    public boolean supports(JarvisAiRole role) {
        return this.roles.contains(role);
    }

    public boolean hasKeyUrl() {
        return this.requiresKey && !this.keyUrl.isBlank();
    }

    public List<String> defaultModels(JarvisAiRole role) {
        return JarvisModelCatalog.defaults(this.id, role);
    }

    public enum Tier {
        FREE("Free tier", -9444454),
        FREE_LIMITED("Free, small quota", -19635),
        LOCAL("Local, no key or quota", -11147265),
        PAID("Paid", -29574);

        private final String label;
        private final int color;

        Tier(String label, int color) {
            this.label = label;
            this.color = color;
        }

        public String label() {
            return this.label;
        }

        public int color() {
            return this.color;
        }
    }
}
