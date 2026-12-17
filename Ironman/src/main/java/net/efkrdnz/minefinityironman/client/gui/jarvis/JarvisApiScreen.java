package net.efkrdnz.minefinityironman.client.gui.jarvis;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiBinding;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiEndpoints;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiException;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProvider;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProviders;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiRole;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiUsage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisChatMessage;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSpeechCache;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisSynthesizedAudio;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisVoiceCatalog;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisKeyStore;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisRoleSetting;
import net.efkrdnz.minefinityironman.jarvis.config.JarvisSettings;
import net.efkrdnz.minefinityironman.voice.JarvisVoiceEffect;
import net.efkrdnz.minefinityironman.voice.JarvisVoicechatPlugin;
import net.efkrdnz.minefinityironman.voice.JarvisWavCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class JarvisApiScreen extends Screen {
    private static final int MAX_PANEL_WIDTH = 420;
    private static final int MAX_PANEL_HEIGHT = 286;
    private static final int CYAN = -11147265;
    private static final int GOLD = -19635;
    private static final int GREEN = -9444454;
    private static final int RED = -39312;
    private static final int MUTED = -7563094;
    private static final ExecutorService PROBE = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Minefinity-JARVIS-Probe");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<JarvisAiRole, JarvisRoleSetting> working = new EnumMap<>(JarvisAiRole.class);
    private final Map<String, String> keyEdits = new HashMap<>();
    private final Map<JarvisAiRole, List<String>> fetchedModels = new EnumMap<>(JarvisAiRole.class);
    private final Map<JarvisAiRole, String> status = new EnumMap<>(JarvisAiRole.class);
    private final Map<JarvisAiRole, Boolean> statusOk = new EnumMap<>(JarvisAiRole.class);
    private final Screen parent;
    private JarvisAiRole activeRole = JarvisAiRole.SPEECH_TO_TEXT;
    private EditBox modelField;
    private EditBox keyField;
    private EditBox baseUrlField;
    private EditBox voiceField;
    private EditBox styleField;
    private boolean keyFieldDirty;
    private boolean voiceEnabled;
    private boolean probing;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int providerRowY;
    private int modelRowY;
    private int baseUrlRowY;
    private int voiceRowY;
    private int styleRowY;
    private int keyRowY;
    private int keyActionsRowY;
    private int fallbackRowY;

    public JarvisApiScreen(Screen parent) {
        super(Component.literal("JARVIS AI Providers"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (this.working.isEmpty()) {
            for (JarvisAiRole role : JarvisAiRole.values()) {
                this.working.put(role, JarvisSettings.role(role));
            }

            this.voiceEnabled = JarvisSettings.voiceEnabled();
        }

        this.panelWidth = Math.min(420, this.width - 20);
        int wanted = this.activeRole == JarvisAiRole.TEXT_TO_SPEECH ? 346 : 286;
        this.panelHeight = Math.min(wanted, this.height - 16);
        this.left = (this.width - this.panelWidth) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        int inner = this.left + 10;
        int innerWidth = this.panelWidth - 20;
        this.buildTabs(inner, innerWidth);
        this.buildRoleControls(inner, innerWidth);
        this.buildFooter(inner, innerWidth);
    }

    private void buildTabs(int inner, int innerWidth) {
        int gap = 4;
        int tabWidth = (innerWidth - gap * 2) / 3;
        int y = this.top + 26;
        JarvisAiRole[] roles = JarvisAiRole.values();

        for (int index = 0; index < roles.length; index++) {
            JarvisAiRole role = roles[index];
            String label = role == this.activeRole ? "▸ " + role.displayName().toUpperCase(Locale.ROOT) : role.displayName().toUpperCase(Locale.ROOT);
            Button tab = Button.builder(Component.literal(label), button -> this.selectRole(role))
                .bounds(inner + (tabWidth + gap) * index, y, tabWidth, 18)
                .build();
            tab.active = role != this.activeRole;
            this.addRenderableWidget(tab);
        }
    }

    private void buildRoleControls(int inner, int innerWidth) {
        JarvisRoleSetting setting = this.working.get(this.activeRole);
        JarvisAiProvider provider = setting.provider().orElse(null);
        int y = this.top + 62;
        this.providerRowY = y;
        this.addRenderableWidget(
            Button.builder(Component.literal(provider == null ? "Select a provider" : provider.displayName()), button -> this.cycleProvider(hasShiftDown()))
                .bounds(inner + 58, y, innerWidth - 58, 18)
                .build()
        );
        y += 34;
        this.modelRowY = y;
        int cycleWidth = 20;
        int refreshWidth = 20;
        this.modelField = new EditBox(this.font, inner + 58, y, innerWidth - 58 - cycleWidth - refreshWidth - 8, 18, Component.literal("Model"));
        this.modelField.setMaxLength(120);
        this.modelField.setValue(setting.model());
        this.modelField.setResponder(value -> this.mutate(current -> current.withModel(value)));
        this.addRenderableWidget(this.modelField);
        this.addRenderableWidget(
            Button.builder(Component.literal("▸"), button -> this.cycleModel())
                .bounds(inner + innerWidth - cycleWidth - refreshWidth - 4, y, cycleWidth, 18)
                .tooltip(Tooltip.create(Component.literal("Cycle known models for this provider")))
                .build()
        );
        Button refresh = Button.builder(Component.literal("⟳"), button -> this.fetchModels())
            .bounds(inner + innerWidth - refreshWidth, y, refreshWidth, 18)
            .tooltip(Tooltip.create(Component.literal("Fetch the model list from the provider")))
            .build();
        refresh.active = provider != null && !this.probing;
        this.addRenderableWidget(refresh);
        y += 22;
        this.voiceRowY = -1;
        this.styleRowY = -1;
        if (this.activeRole == JarvisAiRole.TEXT_TO_SPEECH && provider != null) {
            this.voiceRowY = y;
            this.voiceField = new EditBox(this.font, inner + 58, y, innerWidth - 58 - cycleWidth - 4, 18, Component.literal("Voice"));
            this.voiceField.setMaxLength(60);
            this.voiceField.setValue(setting.voice().isEmpty() ? JarvisVoiceCatalog.firstVoice(provider.id(), setting.model()) : setting.voice());
            this.voiceField.setResponder(value -> this.mutate(current -> current.withVoice(value)));
            this.addRenderableWidget(this.voiceField);
            this.addRenderableWidget(
                Button.builder(Component.literal("▸"), button -> this.cycleVoice())
                    .bounds(inner + innerWidth - cycleWidth, y, cycleWidth, 18)
                    .tooltip(Tooltip.create(Component.literal("Cycle this provider's voices. Starred ones suit a calm assistant.")))
                    .build()
            );
            y += 22;
            this.styleRowY = y;
            this.styleField = new EditBox(this.font, inner + 58, y, innerWidth - 58, 18, Component.literal("Voice style"));
            this.styleField.setMaxLength(300);
            this.styleField.setValue(setting.voiceStyle());
            this.styleField.setResponder(value -> this.mutate(current -> current.withVoiceStyle(value)));
            this.styleField.setEditable(JarvisVoiceCatalog.supportsStyle(provider.id(), setting.model()));
            this.addRenderableWidget(this.styleField);
            this.addRenderableWidget(
                Button.builder(
                        Component.literal("Reset"),
                        button -> {
                            this.mutate(
                                current -> current.withVoiceStyle(
                                    "Speak as a composed British butler: refined RP accent, calm and unhurried, understated and precise, with dry warmth and no theatrics."
                                )
                            );
                            this.rebuild();
                        }
                    )
                    .bounds(inner + innerWidth - 40, y + 20, 40, 14)
                    .tooltip(Tooltip.create(Component.literal("Restore the default butler direction")))
                    .build()
            );
            y += 38;
        } else {
            this.voiceField = null;
            this.styleField = null;
        }

        this.baseUrlRowY = -1;
        if (provider != null && provider.editableBaseUrl()) {
            this.baseUrlRowY = y;
            this.baseUrlField = new EditBox(this.font, inner + 58, y, innerWidth - 58, 18, Component.literal("Base URL"));
            this.baseUrlField.setMaxLength(200);
            this.baseUrlField.setValue(setting.baseUrl().isEmpty() ? provider.defaultBaseUrl() : setting.baseUrl());
            this.baseUrlField.setResponder(value -> this.mutate(current -> current.withBaseUrl(value)));
            this.addRenderableWidget(this.baseUrlField);
            y += 22;
        } else {
            this.baseUrlField = null;
        }

        boolean needsKey = provider != null && provider.requiresKey();
        this.keyRowY = y;
        this.keyField = new EditBox(this.font, inner + 58, y, innerWidth - 58, 18, Component.literal("API key"));
        this.keyField.setMaxLength(300);
        this.keyField.setValue(needsKey ? JarvisKeyStore.masked(provider) : "");
        this.keyField.setEditable(needsKey);
        this.keyFieldDirty = false;
        this.keyField.setResponder(value -> this.keyFieldDirty = true);
        this.addRenderableWidget(this.keyField);
        y += 24;
        this.keyActionsRowY = y;
        int actionWidth = 92;
        if (provider != null && provider.hasKeyUrl()) {
            this.addRenderableWidget(
                Button.builder(Component.literal("Get API key"), button -> this.openKeyPage(provider)).bounds(inner + 58, y, actionWidth, 18).build()
            );
        }

        Button test = Button.builder(Component.literal(this.probing ? "Testing..." : "Test"), button -> this.runTest())
            .bounds(inner + 58 + actionWidth + 4, y, 62, 18)
            .build();
        test.active = provider != null && !this.probing;
        this.addRenderableWidget(test);
        y += 40;
        this.fallbackRowY = y;
        JarvisAiProvider fallback = setting.fallbackProvider().orElse(null);
        this.addRenderableWidget(
            Button.builder(Component.literal(fallback == null ? "None" : fallback.displayName()), button -> this.cycleFallback(hasShiftDown()))
                .bounds(inner + 58, y, innerWidth - 58, 18)
                .tooltip(Tooltip.create(Component.literal("Used automatically when the primary provider reports a rate limit")))
                .build()
        );
    }

    private void buildFooter(int inner, int innerWidth) {
        int y = this.top + this.panelHeight - 24;
        this.addRenderableWidget(Button.builder(Component.literal(this.voiceEnabled ? "Voice: ON" : "Voice: OFF (text only)"), button -> {
            this.voiceEnabled = !this.voiceEnabled;
            this.rebuild();
        }).bounds(inner, y, 132, 18).tooltip(Tooltip.create(Component.literal("With voice off JARVIS still replies in chat and suit orders still run"))).build());
        this.addRenderableWidget(Button.builder(Component.literal("SAVE"), button -> this.saveAndClose()).bounds(inner + innerWidth - 130, y, 62, 18).build());
        this.addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> this.onClose()).bounds(inner + innerWidth - 64, y, 64, 18).build());
    }

    private void selectRole(JarvisAiRole role) {
        this.commitKeyField();
        this.activeRole = role;
        this.rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        this.init();
    }

    private void mutate(UnaryOperator<JarvisRoleSetting> operator) {
        this.working.put(this.activeRole, operator.apply(this.working.get(this.activeRole)));
    }

    private void cycleProvider(boolean backwards) {
        this.commitKeyField();
        List<JarvisAiProvider> options = JarvisAiProviders.forRole(this.activeRole);
        if (!options.isEmpty()) {
            String currentId = this.working.get(this.activeRole).providerId();
            int index = 0;

            for (int candidate = 0; candidate < options.size(); candidate++) {
                if (options.get(candidate).id().equals(currentId)) {
                    index = candidate;
                    break;
                }
            }

            int next = Math.floorMod(index + (backwards ? -1 : 1), options.size());
            JarvisAiRole role = this.activeRole;
            this.mutate(setting -> setting.withProvider(options.get(next).id(), role));
            this.fetchedModels.remove(role);
            this.status.remove(role);
            this.rebuild();
        }
    }

    private void cycleFallback(boolean backwards) {
        List<JarvisAiProvider> options = JarvisAiProviders.forRole(this.activeRole);
        List<String> ids = new ArrayList<>();
        ids.add("");

        for (JarvisAiProvider provider : options) {
            if (!provider.id().equals(this.working.get(this.activeRole).providerId())) {
                ids.add(provider.id());
            }
        }

        String current = this.working.get(this.activeRole).fallbackProviderId();
        int index = Math.max(0, ids.indexOf(current));
        int next = Math.floorMod(index + (backwards ? -1 : 1), ids.size());
        JarvisAiRole role = this.activeRole;
        this.mutate(setting -> setting.withFallback(ids.get(next), role));
        this.rebuild();
    }

    private void cycleVoice() {
        JarvisRoleSetting setting = this.working.get(this.activeRole);
        JarvisAiProvider provider = setting.provider().orElse(null);
        if (provider != null && this.voiceField != null) {
            List<JarvisVoiceCatalog.Voice> voices = JarvisVoiceCatalog.voices(provider.id(), setting.model());
            if (!voices.isEmpty()) {
                String current = this.voiceField.getValue().trim();
                int index = -1;

                for (int candidate = 0; candidate < voices.size(); candidate++) {
                    if (voices.get(candidate).id().equalsIgnoreCase(current)) {
                        index = candidate;
                        break;
                    }
                }

                JarvisVoiceCatalog.Voice next = voices.get(Math.floorMod(index + 1, voices.size()));
                this.mutate(existing -> existing.withVoice(next.id()));
                this.voiceField.setValue(next.id());
                this.setStatus(this.activeRole, next.label() + "  -  press Test to hear it", true);
            }
        }
    }

    private void cycleModel() {
        List<String> models = this.availableModels();
        if (!models.isEmpty()) {
            String current = this.working.get(this.activeRole).model();
            int index = models.indexOf(current);
            String next = models.get(Math.floorMod(index + 1, models.size()));
            this.mutate(setting -> setting.withModel(next));
            this.modelField.setValue(next);
        }
    }

    private List<String> availableModels() {
        List<String> fetched = this.fetchedModels.get(this.activeRole);
        return fetched != null && !fetched.isEmpty()
            ? fetched
            : this.working.get(this.activeRole).provider().map(provider -> provider.defaultModels(this.activeRole)).orElse(List.of());
    }

    private void openKeyPage(JarvisAiProvider provider) {
        ConfirmLinkScreen.confirmLinkNow(this, provider.keyUrl());
    }

    private void commitKeyField() {
        if (this.keyFieldDirty && this.keyField != null) {
            this.working.get(this.activeRole).provider().ifPresent(provider -> {
                String typed = this.keyField.getValue().trim();
                if (!typed.equals(JarvisKeyStore.masked(provider))) {
                    this.keyEdits.put(provider.id(), typed);
                }
            });
            this.keyFieldDirty = false;
        }
    }

    private JarvisAiBinding currentBinding() {
        JarvisRoleSetting setting = this.working.get(this.activeRole);
        JarvisAiProvider provider = setting.provider().orElse(null);
        if (provider == null) {
            return null;
        }

        String key = this.keyEdits.containsKey(provider.id()) ? this.keyEdits.get(provider.id()) : JarvisKeyStore.get(provider);
        return new JarvisAiBinding(provider, this.activeRole, setting.model(), key, provider.editableBaseUrl() ? setting.baseUrl() : provider.defaultBaseUrl());
    }

    private void fetchModels() {
        this.commitKeyField();
        JarvisAiBinding binding = this.currentBinding();
        if (binding != null) {
            JarvisAiRole role = this.activeRole;
            this.setStatus(role, "Fetching models...", true);
            this.probing = true;
            this.rebuild();
            PROBE.execute(() -> {
                try {
                    List<String> models = JarvisAiEndpoints.create(binding).listModels();
                    this.onScreen(() -> {
                        this.probing = false;
                        if (models.isEmpty()) {
                            this.setStatus(role, "Provider does not list models; type one manually", false);
                        } else {
                            this.fetchedModels.put(role, models);
                            this.setStatus(role, models.size() + " models available", true);
                        }

                        this.rebuild();
                    });
                } catch (JarvisAiException exception) {
                    this.onScreen(() -> {
                        this.probing = false;
                        this.setStatus(role, exception.getMessage(), false);
                        this.rebuild();
                    });
                }
            });
        }
    }

    private void runTest() {
        this.commitKeyField();
        JarvisAiBinding binding = this.currentBinding();
        if (binding != null) {
            if (!binding.usable()) {
                this.setStatus(this.activeRole, binding.unusableReason(), false);
                this.rebuild();
            } else {
                JarvisAiRole role = this.activeRole;
                this.setStatus(role, "Testing...", true);
                this.probing = true;
                this.rebuild();
                PROBE.execute(
                    () -> {
                        long started = System.nanoTime();

                        try {
                            String result = switch (role) {
                                case SPEECH_TO_TEXT -> {
                                    int count = JarvisAiEndpoints.create(binding).listModels().size();
                                    yield count > 0 ? "Key accepted, " + count + " models reachable" : "Key accepted";
                                }
                                case CHAT -> {
                                    String reply = JarvisAiEndpoints.create(binding)
                                        .chat(List.of(JarvisChatMessage.system("Reply with exactly: online"), JarvisChatMessage.user("status check")));
                                    yield "Replied: " + reply.strip();
                                }
                                case TEXT_TO_SPEECH -> {
                                    JarvisSynthesizedAudio audio = JarvisAiEndpoints.create(binding).synthesize("JARVIS online. All systems nominal.");
                                    this.playSample(audio);
                                    yield String.format(Locale.ROOT, "Spoke %.1fs of audio", audio.durationSeconds());
                                }
                            };
                            long millis = (System.nanoTime() - started) / 1000000L;
                            this.onScreen(() -> {
                                this.probing = false;
                                this.setStatus(role, result + " · " + millis + " ms", true);
                                this.rebuild();
                            });
                        } catch (JarvisAiException exception) {
                            this.onScreen(() -> {
                                this.probing = false;
                                this.setStatus(role, exception.getMessage(), false);
                                this.rebuild();
                            });
                        } catch (RuntimeException exception) {
                            MinefinityIronmanMod.LOGGER.error("JARVIS provider test failed", exception);
                            this.onScreen(() -> {
                                this.probing = false;
                                this.setStatus(role, "Test failed unexpectedly; see latest.log", false);
                                this.rebuild();
                            });
                        }
                    }
                );
            }
        }
    }

    private void playSample(JarvisSynthesizedAudio audio) {
        short[] playback = JarvisWavCodec.resample(audio.pcm(), audio.sampleRate(), 48000);
        short[] processed = JarvisVoiceEffect.apply(playback, 48000);
        this.onScreen(() -> JarvisVoicechatPlugin.playPrivate(processed));
    }

    private void setStatus(JarvisAiRole role, String message, boolean ok) {
        this.status.put(role, message == null ? "" : message);
        this.statusOk.put(role, ok);
    }

    private void onScreen(Runnable action) {
        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().screen == this) {
                action.run();
            }
        });
    }

    private void saveAndClose() {
        this.commitKeyField();

        for (Entry<JarvisAiRole, JarvisRoleSetting> entry : this.working.entrySet()) {
            JarvisSettings.setRole(entry.getKey(), entry.getValue());
        }

        for (Entry<String, String> entry : this.keyEdits.entrySet()) {
            JarvisKeyStore.set(entry.getKey(), entry.getValue());
        }

        JarvisSettings.setVoiceEnabled(this.voiceEnabled);
        this.keyEdits.clear();
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int right = this.left + this.panelWidth;
        int bottom = this.top + this.panelHeight;
        graphics.fill(this.left, this.top, right, bottom, -234156008);
        graphics.fillGradient(this.left + 1, this.top + 1, right - 1, this.top + 22, -530770146, -802483944);
        drawBorder(graphics, this.left, this.top, right, bottom, -4702649);
        graphics.fill(this.left + 1, this.top + 22, right - 1, this.top + 23, -19635);
        graphics.drawString(this.font, "JARVIS // AI PROVIDERS", this.left + 10, this.top + 7, -5694, false);
        String scope = "KEYS STAY ON THIS PC";
        graphics.drawString(this.font, scope, right - 10 - this.font.width(scope), this.top + 7, -7563094, false);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderLabels(graphics);
    }

    private void renderLabels(GuiGraphics graphics) {
        JarvisRoleSetting setting = this.working.get(this.activeRole);
        JarvisAiProvider provider = setting.provider().orElse(null);
        int inner = this.left + 10;
        int innerWidth = this.panelWidth - 20;
        int fieldLeft = inner + 58;
        int fieldWidth = innerWidth - 58;
        graphics.drawString(this.font, "Provider", inner, this.providerRowY + 5, -7563094, false);
        if (provider != null) {
            int usage = JarvisAiUsage.calls(this.activeRole);
            String tier = provider.tier().label() + (usage == 0 ? "" : "  ·  " + usage + " calls this session");
            graphics.drawString(this.font, tier, fieldLeft, this.providerRowY + 21, provider.tier().color(), false);
        }

        graphics.drawString(this.font, "Model", inner, this.modelRowY + 5, -7563094, false);
        if (this.voiceRowY >= 0) {
            graphics.drawString(this.font, "Voice", inner, this.voiceRowY + 5, -7563094, false);
        }

        if (this.styleRowY >= 0) {
            int cached = JarvisSpeechCache.entryCount();
            int served = JarvisSpeechCache.hits();
            if (cached > 0 || served > 0) {
                String line = cached + " lines cached  ·  " + served + " spoken without a call";
                graphics.drawString(this.font, line, this.left + this.panelWidth - 10 - this.font.width(line), this.providerRowY + 21, -9444454, false);
            }

            graphics.drawString(this.font, "Style", inner, this.styleRowY + 5, -7563094, false);
            boolean styled = provider != null && JarvisVoiceCatalog.supportsStyle(provider.id(), setting.model());
            graphics.drawString(
                this.font,
                styled ? "Accent and delivery come from here, not from the voice name" : "This model ignores style direction; the voice sets the read",
                fieldLeft,
                this.styleRowY + 21,
                styled ? -7563094 : -19635,
                false
            );
        }

        if (this.baseUrlRowY >= 0) {
            graphics.drawString(this.font, "Endpoint", inner, this.baseUrlRowY + 5, -7563094, false);
        }

        graphics.drawString(this.font, "API key", inner, this.keyRowY + 5, -7563094, false);
        int hintY = this.keyActionsRowY + 22;
        if (provider != null && !provider.requiresKey()) {
            graphics.drawString(this.font, "Not required for a local endpoint", fieldLeft, hintY, -7563094, false);
        } else if (provider != null && !provider.keyHint().isBlank()) {
            graphics.drawString(this.font, this.font.plainSubstrByWidth(provider.keyHint(), fieldWidth), fieldLeft, hintY, -7563094, false);
        }

        if (provider != null && JarvisKeyStore.fromEnvironment(provider)) {
            graphics.drawString(
                this.font, "Using " + provider.id().toUpperCase(Locale.ROOT) + "_API_KEY from the environment", fieldLeft, hintY + 10, -11147265, false
            );
        }

        graphics.drawString(this.font, "Fallback", inner, this.fallbackRowY + 5, -7563094, false);
        String message = this.status.get(this.activeRole);
        int statusY = this.top + this.panelHeight - 42;
        if (message != null && !message.isBlank()) {
            boolean ok = Boolean.TRUE.equals(this.statusOk.get(this.activeRole));
            graphics.drawString(this.font, this.font.plainSubstrByWidth("● " + message, innerWidth), inner, statusY, ok ? -9444454 : -39312, false);
        } else {
            graphics.drawString(this.font, "Configure each role separately to spread free quota.", inner, statusY, -7563094, false);
        }
    }

    private static void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top, left + 1, bottom, color);
        graphics.fill(right - 1, top, right, bottom, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    public static void open(Screen parent) {
        Minecraft.getInstance().setScreen(new JarvisApiScreen(parent));
    }
}
