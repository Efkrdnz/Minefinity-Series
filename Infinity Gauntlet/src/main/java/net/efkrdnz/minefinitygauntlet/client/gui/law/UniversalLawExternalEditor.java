package net.efkrdnz.minefinitygauntlet.client.gui.law;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.law.model.LawNodeDescriptor;
import net.efkrdnz.minefinitygauntlet.law.model.LawNodeRole;
import net.efkrdnz.minefinitygauntlet.law.model.LawParameterSpec;
import net.efkrdnz.minefinitygauntlet.law.model.LawParameterType;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawNodeCatalog;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

public final class UniversalLawExternalEditor {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final String RESOURCE_ROOT = "/assets/minefinity_gauntlet/external_law_editor/";
    private static final int MAX_HTTP_BODY = 1048576;
    private static final int MAX_NETWORK_DRAFT = 245760;
    private static final int MAX_JSON_DEPTH = 64;
    private static final long LOCAL_SESSION_NANOS = 1800000000000L;
    private static final Object LOCK = new Object();
    private static HttpServer server;
    private static ExecutorService executor;
    private static int port;
    private static UniversalLawExternalEditor.ExternalSession activeSession;
    private static Boolean externalMode;

    private UniversalLawExternalEditor() {
    }

    public static boolean isExternalMode() {
        synchronized (LOCK) {
            if (externalMode == null) {
                externalMode = readPreference();
            }

            return externalMode;
        }
    }

    public static boolean toggleMode() {
        synchronized (LOCK) {
            externalMode = !isExternalMode();
            writePreference(externalMode);
            return externalMode;
        }
    }

    public static boolean open(CompoundTag envelope) {
        if (envelope != null && envelope.contains("Law", 10)) {
            try {
                ensureServer();
                String token = UUID.randomUUID() + "-" + UUID.randomUUID();
                UniversalLawExternalEditor.ExternalSession session = new UniversalLawExternalEditor.ExternalSession(token, envelope.copy());
                synchronized (LOCK) {
                    activeSession = session;
                }

                URI uri = URI.create("http://127.0.0.1:" + port + "/#" + token);
                Util.getPlatform().openUri(uri);
                MinefinityGauntletMod.LOGGER.info("Opened Universal Law external editor on loopback port {}", port);
                return true;
            } catch (Exception exception) {
                MinefinityGauntletMod.LOGGER.warn("Could not launch Universal Law external editor: {}", safeMessage(exception));
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean handleServerResponse(int operation, CompoundTag data) {
        synchronized (LOCK) {
            UniversalLawExternalEditor.ExternalSession session = currentSession();
            if (session != null && session.pending != UniversalLawExternalEditor.Pending.NONE) {
                if (data.contains("ClientRequestId", 99) && data.getLong("ClientRequestId") != session.pendingRequestId) {
                    return false;
                }

                if (operation == 0 && session.pending == UniversalLawExternalEditor.Pending.SAVE && data.contains("ClientRequestId", 99)) {
                    ListTag laws = data.getList("Laws", 10);

                    for (int index = 0; index < laws.size(); index++) {
                        CompoundTag summary = laws.getCompound(index);
                        if (summary.getInt("Slot") == session.slot && summary.getBoolean("Occupied")) {
                            session.expectedRevision = summary.getInt("Revision");
                            break;
                        }
                    }

                    session.finish("Saved as authoritative revision " + session.expectedRevision + ".", "success", data);
                    return false;
                } else if (operation == 2) {
                    boolean valid = data.getBoolean("Valid");
                    String fallback = valid ? "Server validation passed." : "Server validation failed.";
                    session.finish(messageFrom(data, fallback), valid ? "success" : "error", data);
                    return true;
                } else if (operation == 3) {
                    boolean execute = data.getBoolean("WouldExecute");
                    session.finish(messageFrom(data, execute ? "Dry run would execute." : "Dry run would not execute."), execute ? "success" : "warning", data);
                    return true;
                } else if (operation == 4) {
                    session.finish(messageFrom(data, "The server rejected the external editor request."), "error", data);
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            activeSession = null;
            if (server != null) {
                server.stop(0);
            }

            server = null;
            port = 0;
            if (executor != null) {
                executor.shutdownNow();
            }

            executor = null;
        }
    }

    private static void ensureServer() throws IOException {
        synchronized (LOCK) {
            if (server == null) {
                server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
                server.createContext("/api/state", UniversalLawExternalEditor::handleState);
                server.createContext("/api/action", UniversalLawExternalEditor::handleAction);
                server.createContext("/", UniversalLawExternalEditor::handleStatic);
                executor = Executors.newFixedThreadPool(2, runnable -> {
                    Thread thread = new Thread(runnable, "Minefinity-Law-Editor");
                    thread.setDaemon(true);
                    return thread;
                });
                server.setExecutor(executor);
                server.start();
                port = server.getAddress().getPort();
            }
        }
    }

    private static void handleState(HttpExchange exchange) throws IOException {
        if (preflight(exchange, "GET")) {
            UniversalLawExternalEditor.ExternalSession session = authenticate(exchange);
            if (session != null) {
                JsonObject response;
                synchronized (LOCK) {
                    response = sessionState(session);
                }

                sendJson(exchange, 200, response);
            }
        }
    }

    private static void handleAction(HttpExchange exchange) throws IOException {
        if (preflight(exchange, "POST")) {
            UniversalLawExternalEditor.ExternalSession session = authenticate(exchange);
            if (session != null) {
                byte[] bytes = readBounded(exchange.getRequestBody(), 1048576);
                if (bytes == null) {
                    sendError(exchange, 413, "Draft exceeds the local editor size limit.");
                } else {
                    JsonObject request;
                    try {
                        JsonElement parsed = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
                        if (!parsed.isJsonObject()) {
                            throw new IllegalArgumentException("Request must be a JSON object");
                        }

                        request = parsed.getAsJsonObject();
                    } catch (RuntimeException exception) {
                        sendError(exchange, 400, "Invalid editor JSON: " + safeMessage(exception));
                        return;
                    }

                    String action = request.has("action") ? request.get("action").getAsString() : "";
                    if (action.equals("close")) {
                        synchronized (LOCK) {
                            if (activeSession == session) {
                                activeSession = null;
                            }
                        }

                        sendJson(exchange, 200, messageJson("External editor session closed."));
                    } else {
                        UniversalLawExternalEditor.Pending operation = switch (action) {
                            case "validate" -> UniversalLawExternalEditor.Pending.VALIDATE;
                            case "dry_run" -> UniversalLawExternalEditor.Pending.DRY_RUN;
                            case "save" -> UniversalLawExternalEditor.Pending.SAVE;
                            default -> UniversalLawExternalEditor.Pending.NONE;
                        };
                        if (operation != UniversalLawExternalEditor.Pending.NONE && request.has("law") && request.get("law").isJsonObject()) {
                            CompoundTag law;
                            try {
                                if (!(jsonToTag(request.get("law"), 0) instanceof CompoundTag compound)) {
                                    throw new IllegalArgumentException("Law must decode to a compound");
                                }

                                law = compound;
                                normalizeLaw(law, session.slot);
                                if (law.toString().getBytes(StandardCharsets.UTF_8).length > 245760) {
                                    throw new IllegalArgumentException("Law exceeds the safe Minecraft payload size");
                                }
                            } catch (RuntimeException exception) {
                                sendError(exchange, 400, "Could not decode law: " + safeMessage(exception));
                                return;
                            }

                            CompoundTag envelope;
                            synchronized (LOCK) {
                                if (currentSession() != session) {
                                    sendError(exchange, 401, "This browser session is no longer active.");
                                    return;
                                }

                                if (session.pending != UniversalLawExternalEditor.Pending.NONE) {
                                    sendError(exchange, 409, "Wait for the current server request to finish.");
                                    return;
                                }

                                session.law = law.copy();
                                session.pending = operation;
                                session.pendingRequestId++;

                                session.status = switch (operation) {
                                    case VALIDATE -> "Validating through Minecraft...";
                                    case DRY_RUN -> "Running authoritative dry run...";
                                    case SAVE -> "Saving through Minecraft...";
                                    default -> "Working...";
                                };
                                session.statusKind = "working";
                                session.response = new CompoundTag();
                                session.version++;
                                envelope = new CompoundTag();
                                envelope.putInt("Slot", session.slot);
                                envelope.putInt("ExpectedRevision", session.expectedRevision);
                                envelope.put("Law", law.copy());
                                envelope.putLong("ClientRequestId", session.pendingRequestId);
                                envelope.putInt("DraftFingerprint", law.toString().hashCode());
                            }

                            Minecraft.getInstance().execute(() -> {
                                switch (operation) {
                                    case VALIDATE:
                                        UniversalLawNetwork.requestValidate(envelope);
                                        break;
                                    case DRY_RUN:
                                        UniversalLawNetwork.requestDryRun(envelope);
                                        break;
                                    case SAVE:
                                        UniversalLawNetwork.requestSave(envelope);
                                }
                            });
                            JsonObject accepted = messageJson("Request forwarded through Minecraft.");
                            accepted.addProperty("requestId", session.pendingRequestId);
                            sendJson(exchange, 202, accepted);
                        } else {
                            sendError(exchange, 400, "Expected validate, dry_run, or save with a law object.");
                        }
                    }
                }
            }
        }
    }

    private static void handleStatic(HttpExchange exchange) throws IOException {
        if (preflight(exchange, "GET")) {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/")) {
                path = "/index.html";
            }

            if (!path.equals("/index.html") && !path.equals("/app.js") && !path.equals("/style.css")) {
                sendText(exchange, 404, "Not found", "text/plain; charset=utf-8");
            } else {
                byte[] content;
                try (InputStream stream = UniversalLawExternalEditor.class
                        .getResourceAsStream("/assets/minefinity_gauntlet/external_law_editor/" + path.substring(1))) {
                    if (stream == null) {
                        sendText(exchange, 404, "Editor resource missing", "text/plain; charset=utf-8");
                        return;
                    }

                    content = stream.readAllBytes();
                }

                String contentType = path.endsWith(".js")
                    ? "text/javascript; charset=utf-8"
                    : (path.endsWith(".css") ? "text/css; charset=utf-8" : "text/html; charset=utf-8");
                sendBytes(exchange, 200, content, contentType);
            }
        }
    }

    private static boolean preflight(HttpExchange exchange, String method) throws IOException {
        if (exchange.getRemoteAddress() != null
            && exchange.getRemoteAddress().getAddress() != null
            && exchange.getRemoteAddress().getAddress().isLoopbackAddress()) {
            if (!exchange.getRequestMethod().equals(method)) {
                exchange.getResponseHeaders().set("Allow", method);
                sendText(exchange, 405, "Method not allowed", "text/plain; charset=utf-8");
                return false;
            } else {
                return true;
            }
        } else {
            sendText(exchange, 403, "Loopback requests only", "text/plain; charset=utf-8");
            return false;
        }
    }

    private static UniversalLawExternalEditor.ExternalSession authenticate(HttpExchange exchange) throws IOException {
        String supplied = exchange.getRequestHeaders().getFirst("X-Law-Editor-Token");
        UniversalLawExternalEditor.ExternalSession session;
        synchronized (LOCK) {
            session = currentSession();
        }

        if (session != null && supplied != null && constantTimeEquals(session.token, supplied)) {
            return session;
        }

        sendError(exchange, 401, "External editor session expired. Reopen the slot from Minecraft.");
        return null;
    }

    private static UniversalLawExternalEditor.ExternalSession currentSession() {
        if (activeSession != null && System.nanoTime() > activeSession.expiresAtNanos) {
            activeSession = null;
        }

        return activeSession;
    }

    private static JsonObject sessionState(UniversalLawExternalEditor.ExternalSession session) {
        JsonObject state = new JsonObject();
        state.addProperty("slot", session.slot);
        state.addProperty("exists", session.exists);
        state.addProperty("expectedRevision", session.expectedRevision);
        state.addProperty("pending", session.pending.serialized);
        state.addProperty("status", session.status);
        state.addProperty("statusKind", session.statusKind);
        state.addProperty("version", session.version);
        state.add("law", tagToJson(session.law));
        state.add("response", tagToJson(session.response));
        state.add("catalog", catalogJson());
        return state;
    }

    private static JsonArray catalogJson() {
        JsonArray catalog = new JsonArray();
        UniversalLawNodeCatalog.all()
            .values()
            .stream()
            .sorted(Comparator.comparing(value -> value.id().toString()))
            .forEach(descriptor -> catalog.add(descriptorJson(descriptor)));
        return catalog;
    }

    private static JsonObject descriptorJson(LawNodeDescriptor descriptor) {
        String id = descriptor.id().toString();
        String path = descriptor.id().getPath();
        JsonObject result = new JsonObject();
        result.addProperty("id", id);
        result.addProperty("label", humanize(path));
        result.addProperty("role", descriptor.role().name().toLowerCase(Locale.ROOT));
        result.addProperty("branchPolicy", descriptor.branchPolicy().name().toLowerCase(Locale.ROOT));
        result.addProperty("theme", theme(path, descriptor.role()));
        result.addProperty(
            "danger", path.contains("explosion") || path.contains("destroy") || path.contains("erase") || descriptor.role() == LawNodeRole.WORLD_RULE
        );
        result.addProperty("description", description(path, descriptor.role()));
        JsonArray parameters = webParameters(descriptor);
        result.add("parameters", parameters);
        return result;
    }

    private static JsonArray webParameters(LawNodeDescriptor descriptor) {
        List<UniversalLawExternalEditor.WebParameter> parameters = new ArrayList<>();

        for (LawParameterSpec spec : descriptor.parameters()) {
            parameters.add(UniversalLawExternalEditor.WebParameter.from(spec, defaultValue(descriptor.id(), spec)));
        }

        if (parameters.isEmpty()) {
            parameters.addAll(supplementalParameters(descriptor.id().getPath()));
        }

        JsonArray output = new JsonArray();

        for (UniversalLawExternalEditor.WebParameter parameter : parameters) {
            output.add(parameter.toJson());
        }

        return output;
    }

    private static List<UniversalLawExternalEditor.WebParameter> supplementalParameters(String path) {
        return switch (path) {
            case "interval" -> List.of(UniversalLawExternalEditor.WebParameter.integer("interval_ticks", "Interval ticks", 20, 72000, 200));
            case "entity_spawn", "entity_death" -> List.of(UniversalLawExternalEditor.WebParameter.decimal("radius", "Radius", 1.0, 32.0, 16.0));
            case "target_nearest_hostile" -> List.of(UniversalLawExternalEditor.WebParameter.decimal("radius", "Radius", 1.0, 32.0, 16.0));
            case "target_all_hostiles" -> List.of(
                UniversalLawExternalEditor.WebParameter.decimal("radius", "Radius", 1.0, 32.0, 16.0),
                UniversalLawExternalEditor.WebParameter.integer("limit", "Target limit", 1, 64, 16)
            );
            case "condition_health_below" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "owner", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.decimal("health", "Health", 0.5, 2048.0, 8.0)
            );
            case "condition_target_hostile" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker")
            );
            case "condition_chance" -> List.of(UniversalLawExternalEditor.WebParameter.decimal("chance", "Chance", 0.0, 1.0, 0.5));
            case "flow_wait", "time_delay" -> List.of(UniversalLawExternalEditor.WebParameter.integer("ticks", "Ticks", 1, 1200, 20));
            case "space_teleport_owner" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("destination", "Destination", "anchor", "spawn", "world_spawn", "event_position"),
                UniversalLawExternalEditor.WebParameter.bool("safe", "Safe destination", true)
            );
            case "space_pull" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.decimal("radius", "Radius", 1.0, 32.0, 12.0),
                UniversalLawExternalEditor.WebParameter.decimal("strength", "Strength", 0.1, 3.0, 1.0)
            );
            case "power_damage" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.decimal("amount", "Damage", 0.5, 40.0, 4.0)
            );
            case "power_knockback" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.decimal("strength", "Strength", 0.1, 4.0, 1.5)
            );
            case "reality_heal" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "owner", "actor", "subject"),
                UniversalLawExternalEditor.WebParameter.decimal("amount", "Healing", 0.5, 40.0, 4.0)
            );
            case "reality_effect" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "owner", "actor", "subject"),
                UniversalLawExternalEditor.WebParameter.choice("effect", "Effect", "regeneration", "resistance", "speed", "absorption"),
                UniversalLawExternalEditor.WebParameter.integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                UniversalLawExternalEditor.WebParameter.integer("amplifier", "Amplifier", 0, 4, 0)
            );
            case "time_slow" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                UniversalLawExternalEditor.WebParameter.integer("amplifier", "Amplifier", 0, 4, 1)
            );
            case "soul_barrier" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "owner", "actor", "subject"),
                UniversalLawExternalEditor.WebParameter.integer("duration_ticks", "Duration ticks", 20, 1200, 100),
                UniversalLawExternalEditor.WebParameter.decimal("strength", "Strength", 1.0, 20.0, 4.0)
            );
            case "soul_life_transfer" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.decimal("amount", "Amount", 0.5, 20.0, 2.0)
            );
            case "mind_message" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "owner", "selection", "actor", "subject"),
                UniversalLawExternalEditor.WebParameter.choice("display", "Display", "actionbar", "chat", "title"),
                UniversalLawExternalEditor.WebParameter.text("message", "Message", 96, "Reality has changed.")
            );
            case "mind_glow" -> List.of(
                UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"),
                UniversalLawExternalEditor.WebParameter.integer("duration_ticks", "Duration ticks", 20, 1200, 100)
            );
            case "mind_clear_aggro" -> List.of(UniversalLawExternalEditor.WebParameter.choice("target", "Target", "selection", "actor", "subject", "attacker"));
            default -> List.of();
        };
    }

    private static JsonElement defaultValue(ResourceLocation id, LawParameterSpec spec) {
        String key = spec.key();
        String path = id.getPath();
        if (key.equals("target")) {
            return new JsonPrimitive("selection");
        } else if (key.equals("coordinate_mode")) {
            return new JsonPrimitive("relative");
        } else if (key.equals("safe") || key.equals("extinguish")) {
            return new JsonPrimitive(true);
        } else if (key.equals("duration_ticks")) {
            return new JsonPrimitive(path.equals("mind_scramble") ? 160 : 200);
        } else if (key.equals("enabled")) {
            return new JsonPrimitive(true);
        } else if (key.equals("multiplier")) {
            return new JsonPrimitive(1.0);
        } else if (key.equals("strength")) {
            return new JsonPrimitive(path.equals("power_explosion") ? 8.0 : 1.0);
        } else if (key.equals("radius")) {
            return new JsonPrimitive(16.0);
        } else if (key.equals("max_blocks")) {
            return new JsonPrimitive(65536);
        } else if (key.equals("size_x") || key.equals("size_y") || key.equals("size_z")) {
            return new JsonPrimitive(16);
        } else if (key.equals("entity_damage_scale") || key.equals("knockback_scale")) {
            return new JsonPrimitive(1.0);
        } else if (key.equals("block_mode")) {
            return new JsonPrimitive("destroy");
        } else if (key.equals("shape")) {
            return new JsonPrimitive("sphere");
        } else if (key.equals("center")) {
            return new JsonPrimitive("event");
        } else if (key.equals("mode")) {
            return new JsonPrimitive("timeline");
        } else if (key.equals("replacement")) {
            return new JsonPrimitive("minecraft:air");
        } else if (spec.type() == LawParameterType.BOOLEAN) {
            return new JsonPrimitive(false);
        } else if (spec.type() == LawParameterType.INTEGER) {
            return new JsonPrimitive((int)Math.max(0.0, spec.minimum()));
        } else if (spec.type() == LawParameterType.DECIMAL) {
            return new JsonPrimitive(Math.max(0.0, spec.minimum()));
        } else {
            return spec.type() == LawParameterType.CHOICE && !spec.choices().isEmpty() ? new JsonPrimitive(spec.choices().get(0)) : new JsonPrimitive("");
        }
    }

    private static String description(String path, LawNodeRole role) {
        return switch (path) {
            case "space_teleport_coordinates" -> "Teleport selected living targets to absolute XYZ coordinates, or add XYZ offsets to each target's current position.";
            case "power_empower" -> "Grant bounded Strength and Resistance to the owner or allied targets.";
            case "power_explosion" -> "Create a configurable explosion with independent block, fire, entity-damage, and knockback behavior.";
            case "reality_erase_entity" -> "Apply the direct red Reality dissolve and erase selected entities without spawning a projectile.";
            case "reality_destroy_blocks" -> "Destroy matching blocks across sphere, box, cylinder, line, or connected shapes using staged loaded-chunk work.";
            case "reality_replace_blocks" -> "Rewrite matching terrain into a chosen block across a configurable shape.";
            case "time_accelerate" -> "Grant bounded Speed and Haste to the owner or allied targets.";
            case "time_erase_entity" -> "Apply the direct green Time dissolve, then remove selected entities through discard, kill, or timeline semantics without a projectile.";
            case "time_erase_timeline" -> "Apply the direct green Time dissolve and erase targets from the active timeline, optionally persisting non-player tombstones.";
            case "soul_cleanse" -> "Remove harmful effects and optionally extinguish the owner or allied targets.";
            case "mind_scramble" -> "Break ordinary mobs' aggression and apply bounded Confusion and Weakness.";
            case "target_matcher" -> "Select exact players, UUIDs, entity types, scoreboard tags, names, teams, or owners.";
            case "target_except" -> "Subtract every entity matching an exact matcher from the current target set.";
            case "filter_matcher" -> "Keep only current targets matching an exact entity or player rule.";
            case "while_enabled" -> "Continuously declares reversible dimension or world physics rules while this law is enabled.";
            default -> {
                switch (role) {
                    case TRIGGER:
                        yield "Starts the law when " + humanize(path).toLowerCase(Locale.ROOT) + " occurs.";
                    case TARGET_SELECTOR:
                        yield "Replaces the active target set using " + humanize(path).toLowerCase(Locale.ROOT) + ".";
                    case TARGET_MODIFIER:
                        yield "Composes with the active target set without losing the surrounding procedure.";
                    case CONDITION:
                        yield "Routes execution through Then, Else If, or Else according to this predicate.";
                    case FLOW:
                        yield "Controls when the nested continuation executes.";
                    case ACTION:
                        yield "Executes the " + humanize(path).toLowerCase(Locale.ROOT) + " result on the chosen targets or world position.";
                    case WORLD_RULE:
                        yield "Overrides this physics or simulation rule while the law remains enabled.";
                    default:
                        throw new MatchException(null, null);
                }
            }
        };
    }

    private static String theme(String path, LawNodeRole role) {
        if (path.startsWith("space_")) {
            return "space";
        }

        if (path.startsWith("power_")) {
            return "power";
        }

        if (path.startsWith("reality_")) {
            return "reality";
        }

        if (path.startsWith("time_")) {
            return "time";
        }

        if (path.startsWith("soul_")) {
            return "soul";
        }

        if (path.startsWith("mind_")) {
            return "mind";
        }

        if (role == LawNodeRole.WORLD_RULE) {
            return "infinity";
        }

        return switch (role) {
            case TRIGGER -> "infinity";
            case TARGET_SELECTOR, TARGET_MODIFIER -> "space";
            case CONDITION -> "reality";
            case FLOW -> "time";
            default -> "infinity";
        };
    }

    private static String humanize(String path) {
        String cleaned = path.replaceFirst("^(target|condition|flow|law_rule)_", "");
        StringBuilder result = new StringBuilder();

        for (String word : cleaned.split("_")) {
            if (!result.isEmpty()) {
                result.append(' ');
            }

            if (!word.isEmpty()) {
                result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }

        return result.toString();
    }

    private static void normalizeLaw(CompoundTag law, int slot) {
        if (law.contains("SchemaVersion", 99) && law.getInt("SchemaVersion") != 2) {
            throw new IllegalArgumentException("Unsupported law schema " + law.getInt("SchemaVersion"));
        }

        law.putInt("SchemaVersion", 2);
        law.putInt("Slot", slot);
        if (!law.hasUUID("Id")) {
            law.putUUID("Id", UUID.randomUUID());
        }

        if (!law.contains("Trigger", 10)) {
            law.put("Trigger", new CompoundTag());
        }

        normalizeNode(law.getCompound("Trigger"), 0);
        ListTag body = nodeList(law, "Body");

        for (int index = 0; index < body.size(); index++) {
            normalizeNode(body.getCompound(index), 0);
        }

        CompoundTag exceptions = law.contains("Exceptions", 10) ? law.getCompound("Exceptions") : new CompoundTag();
        law.put("Exceptions", exceptions);
        ListTag matchers = nodeList(exceptions, "ExactMatchers");

        for (int index = 0; index < matchers.size(); index++) {
            normalizeMatcher(matchers.getCompound(index));
        }
    }

    private static void normalizeNode(CompoundTag node, int depth) {
        if (depth > 64) {
            throw new IllegalArgumentException("Node nesting exceeds 64");
        }

        if (!node.hasUUID("NodeId")) {
            node.putUUID("NodeId", UUID.randomUUID());
        }

        if (!node.hasUUID("ThenBranchId")) {
            node.putUUID("ThenBranchId", UUID.randomUUID());
        }

        if (!node.hasUUID("ElseBranchId")) {
            node.putUUID("ElseBranchId", UUID.randomUUID());
        }

        if (!node.contains("Parameters", 10)) {
            node.put("Parameters", new CompoundTag());
        }

        normalizeMatchers(node.getCompound("Parameters"), 0);

        for (String key : List.of("Children", "Otherwise")) {
            ListTag children = nodeList(node, key);

            for (int index = 0; index < children.size(); index++) {
                normalizeNode(children.getCompound(index), depth + 1);
            }
        }

        ListTag branches = nodeList(node, "ElseIfBranches");

        for (int index = 0; index < branches.size(); index++) {
            CompoundTag branch = branches.getCompound(index);
            if (!branch.hasUUID("BranchId")) {
                branch.putUUID("BranchId", UUID.randomUUID());
            }

            if (!branch.contains("Condition", 10)) {
                branch.put("Condition", new CompoundTag());
            }

            normalizeNode(branch.getCompound("Condition"), depth + 1);
            ListTag branchBody = nodeList(branch, "Body");

            for (int bodyIndex = 0; bodyIndex < branchBody.size(); bodyIndex++) {
                normalizeNode(branchBody.getCompound(bodyIndex), depth + 1);
            }
        }
    }

    private static void normalizeMatchers(CompoundTag tag, int depth) {
        if (depth <= 8) {
            if (tag.contains("Type", 8) && tag.contains("Value", 8)) {
                normalizeMatcher(tag);
            }

            for (String key : tag.getAllKeys()) {
                if (tag.get(key) instanceof CompoundTag compound) {
                    normalizeMatchers(compound, depth + 1);
                }
            }
        }
    }

    private static void normalizeMatcher(CompoundTag matcher) {
        if (!matcher.hasUUID("MatcherId")) {
            matcher.putUUID("MatcherId", UUID.randomUUID());
        }
    }

    private static ListTag nodeList(CompoundTag owner, String key) {
        if (!owner.contains(key, 9)) {
            owner.put(key, new ListTag());
        }

        return owner.getList(key, 10);
    }

    private static JsonElement tagToJson(Tag tag) {
        if (tag == null) {
            return JsonNull.INSTANCE;
        }

        if (tag instanceof CompoundTag compound) {
            JsonObject object = new JsonObject();

            for (String key : compound.getAllKeys()) {
                object.add(key, tagToJson(compound.get(key)));
            }

            return object;
        } else if (!(tag instanceof ListTag list)) {
            if (tag instanceof ByteTag value) {
                return new JsonPrimitive(value.getAsByte() != 0);
            } else if (tag instanceof ShortTag value) {
                return new JsonPrimitive(value.getAsShort());
            } else if (tag instanceof IntTag value) {
                return new JsonPrimitive(value.getAsInt());
            } else if (tag instanceof LongTag value) {
                return typedNumber("long", Long.toString(value.getAsLong()));
            } else if (tag instanceof FloatTag value) {
                return new JsonPrimitive(value.getAsFloat());
            } else if (tag instanceof DoubleTag value) {
                return new JsonPrimitive(value.getAsDouble());
            } else if (tag instanceof StringTag value) {
                return new JsonPrimitive(value.getAsString());
            } else if (tag instanceof ByteArrayTag value) {
                return typedArray("byte_array", value.getAsByteArray());
            } else if (tag instanceof IntArrayTag value) {
                return typedArray("int_array", value.getAsIntArray());
            } else {
                return tag instanceof LongArrayTag value ? typedArray("long_array", value.getAsLongArray()) : new JsonPrimitive(tag.toString());
            }
        } else {
            JsonArray array = new JsonArray();

            for (Tag value : list) {
                array.add(tagToJson(value));
            }

            return array;
        }
    }

    private static JsonObject typedNumber(String type, String value) {
        JsonObject object = new JsonObject();
        object.addProperty("$type", type);
        object.addProperty("value", value);
        return object;
    }

    private static JsonObject typedArray(String type, byte[] values) {
        JsonObject object = new JsonObject();
        object.addProperty("$type", type);
        JsonArray array = new JsonArray();

        for (byte value : values) {
            array.add(value);
        }

        object.add("value", array);
        return object;
    }

    private static JsonObject typedArray(String type, int[] values) {
        JsonObject object = new JsonObject();
        object.addProperty("$type", type);
        JsonArray array = new JsonArray();

        for (int value : values) {
            array.add(value);
        }

        object.add("value", array);
        return object;
    }

    private static JsonObject typedArray(String type, long[] values) {
        JsonObject object = new JsonObject();
        object.addProperty("$type", type);
        JsonArray array = new JsonArray();

        for (long value : values) {
            array.add(Long.toString(value));
        }

        object.add("value", array);
        return object;
    }

    private static Tag jsonToTag(JsonElement element, int depth) {
        if (depth > 64) {
            throw new IllegalArgumentException("JSON nesting is too deep");
        }

        if (element == null || element.isJsonNull()) {
            return StringTag.valueOf("");
        }

        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("$type") && object.has("value")) {
                return typedJsonToTag(object);
            }

            CompoundTag compound = new CompoundTag();

            for (Entry<String, JsonElement> entry : object.entrySet()) {
                compound.put(entry.getKey(), jsonToTag(entry.getValue(), depth + 1));
            }

            return compound;
        } else if (element.isJsonArray()) {
            ListTag list = new ListTag();

            for (JsonElement child : element.getAsJsonArray()) {
                Tag decoded = jsonToTag(child, depth + 1);
                if (!list.add(decoded)) {
                    throw new IllegalArgumentException("NBT lists must contain one value type");
                }
            }

            return list;
        } else {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isBoolean()) {
                return ByteTag.valueOf(primitive.getAsBoolean());
            } else if (primitive.isString()) {
                return StringTag.valueOf(primitive.getAsString());
            } else {
                String number = primitive.getAsString();
                if (!number.contains(".") && !number.contains("e") && !number.contains("E")) {
                    long parsed = Long.parseLong(number);
                    return parsed >= -2147483648L && parsed <= 2147483647L ? IntTag.valueOf((int)parsed) : LongTag.valueOf(parsed);
                } else {
                    return DoubleTag.valueOf(Double.parseDouble(number));
                }
            }
        }
    }

    private static Tag typedJsonToTag(JsonObject object) {
        String type = object.get("$type").getAsString();
        JsonElement value = object.get("value");

        return switch (type) {
            case "long" -> LongTag.valueOf(Long.parseLong(value.getAsString()));
            case "byte_array" -> {
                JsonArray array = value.getAsJsonArray();
                byte[] values = new byte[array.size()];

                for (int index = 0; index < values.length; index++) {
                    values[index] = array.get(index).getAsByte();
                }

                yield new ByteArrayTag(values);
            }
            case "int_array" -> {
                JsonArray array = value.getAsJsonArray();
                int[] values = new int[array.size()];

                for (int index = 0; index < values.length; index++) {
                    values[index] = array.get(index).getAsInt();
                }

                yield new IntArrayTag(values);
            }
            case "long_array" -> {
                JsonArray array = value.getAsJsonArray();
                long[] values = new long[array.size()];

                for (int index = 0; index < values.length; index++) {
                    values[index] = array.get(index).getAsLong();
                }

                yield new LongArrayTag(values);
            }
            default -> throw new IllegalArgumentException("Unknown typed NBT value " + type);
        };
    }

    private static byte[] readBounded(InputStream stream, int maximum) throws IOException {
        byte[] buffer = new byte[8192];
        int total = 0;

        try (stream) {
            while (true) {
                int read = stream.read(buffer, total, Math.min(buffer.length - total, maximum + 1 - total));
                if (read < 0) {
                    break;
                }

                total += read;
                if (total > maximum) {
                    return null;
                }

                if (total == buffer.length) {
                    byte[] expanded = new byte[Math.min(maximum + 1, buffer.length * 2)];
                    System.arraycopy(buffer, 0, expanded, 0, total);
                    buffer = expanded;
                }
            }
        }

        byte[] result = new byte[total];
        System.arraycopy(buffer, 0, result, 0, total);
        return result;
    }

    private static void sendJson(HttpExchange exchange, int status, JsonObject object) throws IOException {
        sendBytes(exchange, status, GSON.toJson(object).getBytes(StandardCharsets.UTF_8), "application/json; charset=utf-8");
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        JsonObject error = messageJson(message);
        error.addProperty("error", true);
        sendJson(exchange, status, error);
    }

    private static JsonObject messageJson(String message) {
        JsonObject object = new JsonObject();
        object.addProperty("message", message);
        return object;
    }

    private static void sendText(HttpExchange exchange, int status, String text, String type) throws IOException {
        sendBytes(exchange, status, text.getBytes(StandardCharsets.UTF_8), type);
    }

    private static void sendBytes(HttpExchange exchange, int status, byte[] bytes, String type) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        exchange.getResponseHeaders()
            .set(
                "Content-Security-Policy",
                "default-src 'self'; connect-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; frame-ancestors 'none'"
            );
        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static boolean constantTimeEquals(String expected, String supplied) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }

    private static String messageFrom(CompoundTag data, String fallback) {
        String message = data.getString("Message");
        return message.isBlank() ? fallback : message;
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        if (message != null && !message.isBlank()) {
            return message.length() > 180 ? message.substring(0, 180) : message;
        } else {
            return exception.getClass().getSimpleName();
        }
    }

    private static boolean readPreference() {
        Path path = preferencePath();
        if (!Files.isRegularFile(path)) {
            return false;
        }

        Properties properties = new Properties();

        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            return Boolean.parseBoolean(properties.getProperty("externalLawEditor", "false"));
        } catch (IOException exception) {
            MinefinityGauntletMod.LOGGER.warn("Could not read client editor preference: {}", safeMessage(exception));
            return false;
        }
    }

    private static void writePreference(boolean enabled) {
        Path path = preferencePath();

        try {
            Files.createDirectories(path.getParent());
            Properties properties = new Properties();
            properties.setProperty("externalLawEditor", Boolean.toString(enabled));

            try (OutputStream output = Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                properties.store(output, "Minefinity Gauntlet client preferences");
            }
        } catch (IOException exception) {
            MinefinityGauntletMod.LOGGER.warn("Could not save client editor preference: {}", safeMessage(exception));
        }
    }

    private static Path preferencePath() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("minefinity_gauntlet-client.properties");
    }

    private static final class ExternalSession {
        private final String token;
        private final int slot;
        private final boolean exists;
        private final long expiresAtNanos;
        private int expectedRevision;
        private CompoundTag law;
        private UniversalLawExternalEditor.Pending pending = UniversalLawExternalEditor.Pending.NONE;
        private long pendingRequestId;
        private String status = "Connected to Minecraft. Changes are local until Save.";
        private String statusKind = "ready";
        private CompoundTag response = new CompoundTag();
        private long version = 1L;

        private ExternalSession(String token, CompoundTag envelope) {
            this.token = token;
            this.slot = envelope.getInt("Slot");
            this.exists = envelope.getBoolean("Exists");
            this.expectedRevision = envelope.getInt("ExpectedRevision");
            this.law = envelope.getCompound("Law").copy();
            this.expiresAtNanos = System.nanoTime() + 1800000000000L;
        }

        private void finish(String status, String kind, CompoundTag response) {
            this.pending = UniversalLawExternalEditor.Pending.NONE;
            this.status = status;
            this.statusKind = kind;
            this.response = response == null ? new CompoundTag() : response.copy();
            this.version++;
        }
    }

    private enum Pending {
        NONE("none"),
        VALIDATE("validate"),
        DRY_RUN("dry_run"),
        SAVE("save");

        private final String serialized;

        Pending(String serialized) {
            this.serialized = serialized;
        }
    }

    private record WebParameter(
        String key, String label, String type, boolean required, double minimum, double maximum, int maxLength, List<String> choices, JsonElement defaultValue
    ) {
        private static UniversalLawExternalEditor.WebParameter from(LawParameterSpec spec, JsonElement defaultValue) {
            return new UniversalLawExternalEditor.WebParameter(
                spec.key(),
                UniversalLawExternalEditor.humanize(spec.key()),
                spec.type().name().toLowerCase(Locale.ROOT),
                spec.required(),
                spec.minimum(),
                spec.maximum(),
                spec.maxLength(),
                spec.choices(),
                defaultValue
            );
        }

        private static UniversalLawExternalEditor.WebParameter integer(String key, String label, int minimum, int maximum, int value) {
            return new UniversalLawExternalEditor.WebParameter(key, label, "integer", false, minimum, maximum, 0, List.of(), new JsonPrimitive(value));
        }

        private static UniversalLawExternalEditor.WebParameter decimal(String key, String label, double minimum, double maximum, double value) {
            return new UniversalLawExternalEditor.WebParameter(key, label, "decimal", false, minimum, maximum, 0, List.of(), new JsonPrimitive(value));
        }

        private static UniversalLawExternalEditor.WebParameter bool(String key, String label, boolean value) {
            return new UniversalLawExternalEditor.WebParameter(key, label, "boolean", false, 0.0, 0.0, 0, List.of(), new JsonPrimitive(value));
        }

        private static UniversalLawExternalEditor.WebParameter choice(String key, String label, String... values) {
            return new UniversalLawExternalEditor.WebParameter(key, label, "choice", false, 0.0, 0.0, 64, List.of(values), new JsonPrimitive(values[0]));
        }

        private static UniversalLawExternalEditor.WebParameter text(String key, String label, int maxLength, String value) {
            return new UniversalLawExternalEditor.WebParameter(key, label, "text", false, 0.0, 0.0, maxLength, List.of(), new JsonPrimitive(value));
        }

        private JsonObject toJson() {
            JsonObject result = new JsonObject();
            result.addProperty("key", this.key);
            result.addProperty("label", this.label);
            result.addProperty("type", this.type);
            result.addProperty("required", this.required);
            result.addProperty("minimum", this.minimum);
            result.addProperty("maximum", this.maximum);
            result.addProperty("maxLength", this.maxLength);
            JsonArray values = new JsonArray();

            for (String choice : this.choices) {
                values.add(choice);
            }

            result.add("choices", values);
            result.add("default", this.defaultValue.deepCopy());
            return result;
        }
    }
}
