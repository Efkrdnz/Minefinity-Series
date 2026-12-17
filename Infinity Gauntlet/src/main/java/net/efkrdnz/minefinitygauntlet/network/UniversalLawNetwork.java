package net.efkrdnz.minefinitygauntlet.network;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.law.UniversalLawAccess;
import net.efkrdnz.minefinitygauntlet.law.model.LawCooldownPolicy;
import net.efkrdnz.minefinitygauntlet.law.model.LawElseIfBranch;
import net.efkrdnz.minefinitygauntlet.law.model.LawExceptionPolicy;
import net.efkrdnz.minefinitygauntlet.law.model.LawLimits;
import net.efkrdnz.minefinitygauntlet.law.model.LawNode;
import net.efkrdnz.minefinitygauntlet.law.model.LawOwnerExceptionMode;
import net.efkrdnz.minefinitygauntlet.law.model.LawScope;
import net.efkrdnz.minefinitygauntlet.law.model.LawTrigger;
import net.efkrdnz.minefinitygauntlet.law.model.LawValidationIssue;
import net.efkrdnz.minefinitygauntlet.law.model.LawValidationResult;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawIds;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawValidator;
import net.efkrdnz.minefinitygauntlet.law.runtime.UniversalLawEngine;
import net.efkrdnz.minefinitygauntlet.law.storage.UniversalLawSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_gauntlet", bus = Bus.MOD)
public final class UniversalLawNetwork {
    private static final byte REQUEST_LIST = 0;
    private static final byte REQUEST_OPEN = 1;
    private static final byte REQUEST_VALIDATE = 2;
    private static final byte REQUEST_DRY_RUN = 3;
    private static final byte REQUEST_SAVE = 4;
    private static final byte REQUEST_DELETE = 5;
    private static final byte REQUEST_TOGGLE = 6;
    private static final byte REQUEST_RUN_MANUAL = 7;
    private static final byte REQUEST_CLONE = 8;
    private static final byte SHOW_MANAGER = 0;
    private static final byte SHOW_EDITOR = 1;
    private static final byte VALIDATION = 2;
    private static final byte DRY_RUN = 3;
    private static final byte ERROR = 4;
    private static final int SLOT_COUNT = 5;
    private static final int MAX_NBT_BYTES = 262144;
    private static final int MAX_NBT_DEPTH = 64;
    private static final long SESSION_TTL_TICKS = 12000L;
    private static final int MAX_REQUESTS_PER_SECOND = 80;
    private static final int MAX_OPEN_REQUESTS_PER_SECOND = 10;
    private static final UUID NO_SESSION = new UUID(0L, 0L);
    private static final Map<UUID, UniversalLawNetwork.EditorSession> SERVER_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, UniversalLawNetwork.RequestWindow> OPEN_REQUESTS = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> CLIENT_REVISIONS = new ConcurrentHashMap<>();
    private static final Map<Integer, UUID> CLIENT_LAW_IDS = new ConcurrentHashMap<>();
    private static volatile UUID clientSession = NO_SESSION;
    private static volatile BiConsumer<Integer, CompoundTag> clientResponseHandler = (operation, data) -> {};

    private UniversalLawNetwork() {
    }

    public static void initializeServer(MinecraftServer server) {
        storage(server);
    }

    public static void clearServerState(MinecraftServer server) {
        SERVER_SESSIONS.entrySet().removeIf(entry -> entry.getValue().server() == server);
        OPEN_REQUESTS.entrySet().removeIf(entry -> entry.getValue().server() == server);
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            UniversalLawNetwork.Message.TYPE, UniversalLawNetwork.Message.STREAM_CODEC, UniversalLawNetwork.Message::handleData
        );
    }

    public static void requestList() {
        sendRequest((byte)0, -1, new CompoundTag());
    }

    public static void bindClientResponseHandler(BiConsumer<Integer, CompoundTag> handler) {
        clientResponseHandler = handler == null ? (operation, data) -> {} : handler;
    }

    public static void requestOpen(int clientSlot) {
        sendRequest((byte)1, clientSlot, new CompoundTag());
    }

    public static void requestValidate(CompoundTag envelope) {
        sendEnvelope((byte)2, envelope);
    }

    public static void requestDryRun(CompoundTag envelope) {
        sendEnvelope((byte)3, envelope);
    }

    public static void requestSave(CompoundTag envelope) {
        sendEnvelope((byte)4, envelope);
    }

    public static void requestDelete(int clientSlot) {
        CompoundTag data = new CompoundTag();
        data.putInt("ExpectedRevision", CLIENT_REVISIONS.getOrDefault(clientSlot, -1));
        UUID lawId = CLIENT_LAW_IDS.get(clientSlot);
        if (lawId != null) {
            data.putUUID("ExpectedLawId", lawId);
        }

        sendRequest((byte)5, clientSlot, data);
    }

    public static void requestToggle(int clientSlot) {
        CompoundTag data = new CompoundTag();
        data.putInt("ExpectedRevision", CLIENT_REVISIONS.getOrDefault(clientSlot, -1));
        UUID lawId = CLIENT_LAW_IDS.get(clientSlot);
        if (lawId != null) {
            data.putUUID("ExpectedLawId", lawId);
        }

        sendRequest((byte)6, clientSlot, data);
    }

    public static void requestRunManual(int clientSlot) {
        CompoundTag data = new CompoundTag();
        data.putInt("ExpectedRevision", CLIENT_REVISIONS.getOrDefault(clientSlot, -1));
        UUID lawId = CLIENT_LAW_IDS.get(clientSlot);
        if (lawId != null) {
            data.putUUID("ExpectedLawId", lawId);
        }

        sendRequest((byte)7, clientSlot, data);
    }

    public static void requestClone(int clientSlot) {
        CompoundTag data = new CompoundTag();
        data.putInt("ExpectedRevision", CLIENT_REVISIONS.getOrDefault(clientSlot, -1));
        UUID lawId = CLIENT_LAW_IDS.get(clientSlot);
        if (lawId != null) {
            data.putUUID("ExpectedLawId", lawId);
        }

        sendRequest((byte)8, clientSlot, data);
    }

    public static void openManager(ServerPlayer player) {
        if (!UniversalLawAccess.mayOpen(player)) {
            sendError(player, NO_SESSION, "Hold the Infinity Gauntlet with All Stones selected to command Universal Laws.");
        } else {
            UniversalLawNetwork.EditorSession session = createSession(player);
            UniversalLawSavedData data = storage(player.server);
            lawFx(player, 7, 2.6F);
            send(player, (byte)0, -1, session.token(), managerSnapshot(data, session, player, "Universal Law authority synchronized."));
        }
    }

    private static void sendEnvelope(byte operation, CompoundTag envelope) {
        CompoundTag safe = envelope == null ? new CompoundTag() : envelope.copy();
        int slot = safe.contains("Slot", 99) ? safe.getInt("Slot") : -1;
        sendRequest(operation, slot, safe);
    }

    private static void sendRequest(byte operation, int clientSlot, CompoundTag data) {
        PacketDistributor.sendToServer(new UniversalLawNetwork.Message(operation, clientSlot, clientSession, data));
    }

    private static void handleServer(UniversalLawNetwork.Message message, ServerPlayer player) {
        try {
            if (message.operation() == 0) {
                if (!allowOpenRequest(player)) {
                    sendError(player, NO_SESSION, "Too many Universal Law manager requests; malformed packet flood rejected.");
                    return;
                }

                openManager(player);
                return;
            }

            UniversalLawNetwork.EditorSession session = requireSession(player, message.sessionToken());
            if (session == null) {
                return;
            }

            if (!validClientSlot(message.clientSlot())) {
                sendError(player, session.token(), "Universal Law slot must be between 1 and 5.");
                return;
            }

            if ((message.operation() == 2 || message.operation() == 3 || message.operation() == 4)
                && message.data().contains("Slot", 99)
                && message.data().getInt("Slot") != message.clientSlot()) {
                sendError(player, session.token(), "Editor envelope slot does not match the requested slot.");
                return;
            }

            UniversalLawSavedData data = storage(player.server);
            switch (message.operation()) {
                case 1:
                    openEditor(player, session, data, message.clientSlot());
                    break;
                case 2:
                    validateDraft(player, session, data, message.clientSlot(), message.data(), false);
                    break;
                case 3:
                    validateDraft(player, session, data, message.clientSlot(), message.data(), true);
                    break;
                case 4:
                    saveDraft(player, session, data, message.clientSlot(), message.data());
                    break;
                case 5:
                    deleteLaw(player, session, data, message.clientSlot(), message.data());
                    break;
                case 6:
                    toggleLaw(player, session, data, message.clientSlot(), message.data());
                    break;
                case 7:
                    runManual(player, session, data, message.clientSlot(), message.data());
                    break;
                case 8:
                    cloneLaw(player, session, data, message.clientSlot(), message.data());
                    break;
                default:
                    sendError(player, session.token(), "Unknown Universal Law operation.");
            }
        } catch (RuntimeException exception) {
            MinefinityGauntletMod.LOGGER.warn("Rejected Universal Law request from {}: {}", player.getGameProfile().getName(), safeMessage(exception));
            UniversalLawNetwork.EditorSession session = SERVER_SESSIONS.get(player.getUUID());
            sendError(player, session == null ? NO_SESSION : session.token(), "The server rejected that law definition: " + safeMessage(exception));
        }
    }

    private static void openEditor(ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot) {
        int storedSlot = clientSlot;
        UniversalLaw law = data.getSlot(storedSlot).orElse(null);
        if (law != null && !UniversalLawAccess.mayEdit(player, law)) {
            sendError(player, session.token(), "Only this law's owner may rewrite that slot.");
        } else {
            if (law == null) {
                law = defaultDraft(storedSlot, player);
            }

            CompoundTag envelope = editorEnvelope(
                clientSlot, data.getSlot(storedSlot).isPresent(), law, data.getSlot(storedSlot).map(UniversalLaw::revision).orElse(-1)
            );
            envelope.putUUID("Session", session.token());
            send(player, (byte)1, clientSlot, session.token(), envelope);
        }
    }

    private static void validateDraft(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag envelope, boolean dryRun
    ) {
        UniversalLawNetwork.PreparedLaw prepared = prepareLaw(player, data, clientSlot, envelope);
        LawValidationResult result = UniversalLawValidator.validate(prepared.law());
        CompoundTag response = validationTag(result, prepared.law());
        copyRequestIdentity(envelope, response);
        response.putInt("Slot", clientSlot);
        response.putInt("ExpectedRevision", prepared.expectedRevision());
        if (dryRun && result.valid()) {
            UniversalLawEngine.DryRunResult simulation = UniversalLawEngine.dryRun(prepared.law(), player);
            response.putBoolean("WouldExecute", simulation.wouldExecute());
            response.putInt("MatchedTargets", simulation.matchedTargets());
            response.putInt("PlannedActions", simulation.plannedActions());
            response.putString("Message", simulation.message());
        } else if (dryRun) {
            response.putBoolean("WouldExecute", false);
            response.putString("Message", result.firstErrorOr("Law failed validation."));
        }

        send(player, (byte)(dryRun ? 3 : 2), clientSlot, session.token(), response);
    }

    private static void saveDraft(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag envelope
    ) {
        if (envelope.contains("Law", 10) && envelope.contains("ExpectedRevision", 99) && envelope.contains("Slot", 99)) {
            UniversalLawNetwork.PreparedLaw prepared = prepareLaw(player, data, clientSlot, envelope);
            LawValidationResult validation = UniversalLawValidator.validate(prepared.law());
            if (!validation.valid()) {
                CompoundTag response = validationTag(validation, prepared.law());
                copyRequestIdentity(envelope, response);
                response.putString("Message", validation.firstErrorOr("Law failed validation."));
                send(player, (byte)2, clientSlot, session.token(), response);
            } else {
                UniversalLawSavedData.MutationResult mutation = data.upsert(prepared.law(), prepared.expectedRevision());
                if (!mutation.success()) {
                    sendError(player, session.token(), mutation.message());
                } else {
                    UniversalLawEngine.invalidate(player.server);
                    lawFx(player, 3, 2.4F);
                    CompoundTag response = managerSnapshot(data, session, player, mutation.message());
                    copyRequestIdentity(envelope, response);
                    send(player, (byte)0, -1, session.token(), response);
                }
            }
        } else {
            sendError(player, session.token(), "The editor save envelope is incomplete; reload this slot before saving.");
        }
    }

    private static void deleteLaw(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag request
    ) {
        UniversalLaw law = data.getSlot(clientSlot).orElse(null);
        if (law == null) {
            sendError(player, session.token(), "That Universal Law slot is already empty.");
        } else if (!UniversalLawAccess.mayEdit(player, law)) {
            sendError(player, session.token(), "Only this law's owner may erase it.");
        } else if (request.hasUUID("ExpectedLawId") && request.getUUID("ExpectedLawId").equals(law.id())) {
            int expected = request.contains("ExpectedRevision", 99) ? request.getInt("ExpectedRevision") : -1;
            UniversalLawSavedData.MutationResult mutation = data.delete(law.id(), expected);
            if (!mutation.success()) {
                sendError(player, session.token(), mutation.message());
            } else {
                UniversalLawEngine.invalidate(player.server);
                lawFx(player, 10, 2.2F);
                send(player, (byte)0, -1, session.token(), managerSnapshot(data, session, player, mutation.message()));
            }
        } else {
            sendError(player, session.token(), "That slot now contains a different law; refresh before deleting.");
        }
    }

    private static void toggleLaw(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag request
    ) {
        UniversalLaw law = data.getSlot(clientSlot).orElse(null);
        if (law == null) {
            sendError(player, session.token(), "Create a Universal Law before enabling that slot.");
        } else if (!UniversalLawAccess.mayEdit(player, law)) {
            sendError(player, session.token(), "Only this law's owner may enable or disable it.");
        } else if (!request.hasUUID("ExpectedLawId") || !request.getUUID("ExpectedLawId").equals(law.id())) {
            sendError(player, session.token(), "That slot now contains a different law; refresh before toggling.");
        } else if (!UniversalLawAccess.mayUseScope(player, law.scope())) {
            sendError(player, session.token(), "Your current Infinity authority cannot impose that scope.");
        } else if (law.trigger().typeId().equals(UniversalLawIds.WHILE_ENABLED) && law.scope() == LawScope.PERSONAL) {
            sendError(player, session.token(), "Persistent world rules require Dimension or World scope.");
        } else {
            int expected = request.contains("ExpectedRevision", 99) ? request.getInt("ExpectedRevision") : -1;
            UniversalLawSavedData.MutationResult mutation = data.toggle(law.id(), !law.enabled(), expected);
            if (!mutation.success()) {
                sendError(player, session.token(), mutation.message());
            } else {
                UniversalLawEngine.invalidate(player.server);
                lawFx(player, mutation.law().map(UniversalLaw::enabled).orElse(false) ? 7 : 10, 3.0F);
                send(player, (byte)0, -1, session.token(), managerSnapshot(data, session, player, mutation.message()));
            }
        }
    }

    private static void runManual(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag request
    ) {
        UniversalLaw law = data.getSlot(clientSlot).orElse(null);
        if (law != null && UniversalLawAccess.mayEdit(player, law)) {
            if (!law.trigger().typeId().equals(UniversalLawIds.MANUAL)) {
                sendError(player, session.token(), "Only a Manual trigger can be invoked directly.");
            } else if (request.hasUUID("ExpectedLawId")
                && request.getUUID("ExpectedLawId").equals(law.id())
                && request.contains("ExpectedRevision", 99)
                && request.getInt("ExpectedRevision") == law.revision()) {
                UniversalLawEngine.ExecutionResult result = UniversalLawEngine.dispatchManual(player, law);
                if (result.executed()) {
                    lawFx(player, 7, 3.8F);
                }

                CompoundTag response = new CompoundTag();
                response.putBoolean("WouldExecute", result.executed());
                response.putInt("MatchedTargets", result.targets());
                response.putInt("PlannedActions", result.actions());
                response.putString("Message", result.message());
                send(player, (byte)3, clientSlot, session.token(), response);
            } else {
                sendError(player, session.token(), "That Manual law changed; refresh before unleashing it.");
            }
        } else {
            sendError(player, session.token(), "No owned Universal Law occupies that slot.");
        }
    }

    private static void cloneLaw(
        ServerPlayer player, UniversalLawNetwork.EditorSession session, UniversalLawSavedData data, int clientSlot, CompoundTag request
    ) {
        UniversalLaw source = data.getSlot(clientSlot).orElse(null);
        if (source != null && UniversalLawAccess.mayEdit(player, source)) {
            if (!request.hasUUID("ExpectedLawId")
                || !request.getUUID("ExpectedLawId").equals(source.id())
                || !request.contains("ExpectedRevision", 99)
                || request.getInt("ExpectedRevision") != source.revision()) {
                sendError(player, session.token(), "That law changed; refresh before cloning it.");
            } else if (!UniversalLawAccess.mayUseScope(player, source.scope())) {
                sendError(player, session.token(), "You cannot clone that law's current scope.");
            } else if (source.trigger().typeId().equals(UniversalLawIds.WHILE_ENABLED) && source.scope() == LawScope.PERSONAL) {
                sendError(player, session.token(), "Persistent world rules require Dimension or World scope.");
            } else {
                int targetSlot = -1;

                for (int slot = 1; slot <= 5; slot++) {
                    if (data.getSlot(slot).isEmpty()) {
                        targetSlot = slot;
                        break;
                    }
                }

                if (targetSlot < 0) {
                    sendError(player, session.token(), "All five Universal Law slots are occupied.");
                } else {
                    String name = source.name() + " Copy";
                    if (name.length() > 48) {
                        name = name.substring(0, 48).stripTrailing();
                    }

                    long now = System.currentTimeMillis();
                    UniversalLaw clone = new UniversalLaw(
                        2,
                        UUID.randomUUID(),
                        0,
                        targetSlot,
                        name,
                        player.getUUID(),
                        false,
                        source.scope(),
                        source.scopeDimension().orElse(null),
                        source.trigger(),
                        source.body(),
                        source.cooldownPolicy(),
                        source.limits(),
                        source.exceptionPolicy(),
                        now,
                        now,
                        "Cloned law is disabled"
                    );
                    UniversalLawSavedData.MutationResult mutation = data.upsert(clone, -1);
                    if (!mutation.success()) {
                        sendError(player, session.token(), mutation.message());
                    } else {
                        UniversalLawEngine.invalidate(player.server);
                        lawFx(player, 3, 2.2F);
                        send(player, (byte)0, -1, session.token(), managerSnapshot(data, session, player, "Cloned law into slot " + targetSlot + "."));
                    }
                }
            }
        } else {
            sendError(player, session.token(), "No editable Universal Law occupies that slot.");
        }
    }

    private static UniversalLawNetwork.PreparedLaw prepareLaw(ServerPlayer player, UniversalLawSavedData data, int clientSlot, CompoundTag envelope) {
        int storedSlot = clientSlot;
        UniversalLaw existing = data.getSlot(storedSlot).orElse(null);
        if (existing != null && !UniversalLawAccess.mayEdit(player, existing)) {
            throw new IllegalArgumentException("Only this law's owner may rewrite that slot");
        }

        CompoundTag rawLaw = envelope.contains("Law", 10) ? envelope.getCompound("Law").copy() : envelope.copy();
        int sourceSchema = rawLaw.getInt("SchemaVersion");
        if (sourceSchema != 1 && sourceSchema != 2) {
            throw new IllegalArgumentException("Unsupported Universal Law schema " + sourceSchema);
        }

        canonicalizeDefinition(rawLaw);
        UniversalLaw decoded = UniversalLaw.fromTag(rawLaw);
        int expectedRevision = envelope.contains("ExpectedRevision", 99) ? envelope.getInt("ExpectedRevision") : (existing == null ? -1 : decoded.revision());
        if (existing == null && expectedRevision != -1) {
            throw new IllegalArgumentException("That empty slot changed; reload the manager");
        }

        if (existing == null || decoded.id().equals(existing.id()) && expectedRevision == existing.revision()) {
            if (!UniversalLawAccess.mayUseScope(player, decoded.scope())) {
                throw new IllegalArgumentException("Your current Infinity authority cannot impose that scope");
            }

            if (decoded.trigger().typeId().equals(UniversalLawIds.WHILE_ENABLED) && decoded.scope() == LawScope.PERSONAL) {
                throw new IllegalArgumentException("Persistent world rules require Dimension or World scope");
            }

            ResourceLocation dimension = decoded.scope() == LawScope.DIMENSION
                ? (
                    existing != null && existing.scope() == LawScope.DIMENSION
                        ? existing.scopeDimension().orElse(player.level().dimension().location())
                        : player.level().dimension().location()
                )
                : null;
            UUID id = existing == null ? decoded.id() : existing.id();
            if (id.equals(UniversalLaw.NIL_UUID)) {
                id = UUID.randomUUID();
            }

            boolean enabled = existing != null && existing.enabled();
            long createdAt = existing == null ? 0L : existing.createdAt();
            UUID owner = existing == null ? player.getUUID() : existing.ownerUuid();
            LawCooldownPolicy requestedCooldown = decoded.cooldownPolicy();
            LawCooldownPolicy cooldown = decoded.trigger().typeId().equals(UniversalLawIds.MANUAL)
                ? LawCooldownPolicy.NONE
                : new LawCooldownPolicy(Math.max(5, requestedCooldown.globalTicks()), requestedCooldown.perTargetTicks());
            UniversalLaw sanitized = new UniversalLaw(
                2,
                id,
                existing == null ? 0 : existing.revision(),
                storedSlot,
                decoded.name().trim(),
                owner,
                enabled,
                decoded.scope(),
                dimension,
                decoded.trigger(),
                decoded.body(),
                cooldown,
                decoded.limits(),
                decoded.exceptionPolicy(),
                createdAt,
                0L,
                enabled ? "" : "Disabled until enabled from the manager"
            );
            return new UniversalLawNetwork.PreparedLaw(sanitized, expectedRevision);
        } else {
            throw new IllegalArgumentException("That law changed; reload before saving");
        }
    }

    private static void canonicalizeDefinition(CompoundTag law) {
        if (law.contains("Trigger", 10)) {
            CompoundTag trigger = law.getCompound("Trigger");
            if (trigger.contains("Parameters", 10)) {
                canonicalizeParameters(trigger.getCompound("Parameters"));
            }
        }

        if (law.contains("Body", 9)) {
            canonicalizeNodes(law.getList("Body", 10), 0);
        }
    }

    private static void canonicalizeNodes(ListTag nodes, int depth) {
        if (depth <= 13) {
            for (int index = 0; index < nodes.size(); index++) {
                CompoundTag node = nodes.getCompound(index);
                if (node.contains("Parameters", 10)) {
                    canonicalizeParameters(node.getCompound("Parameters"));
                }

                if (node.contains("Children", 9)) {
                    canonicalizeNodes(node.getList("Children", 10), depth + 1);
                }

                if (node.contains("Otherwise", 9)) {
                    canonicalizeNodes(node.getList("Otherwise", 10), depth + 1);
                }

                if (node.contains("ElseIfBranches", 9)) {
                    ListTag branches = node.getList("ElseIfBranches", 10);

                    for (int branchIndex = 0; branchIndex < branches.size(); branchIndex++) {
                        CompoundTag branch = branches.getCompound(branchIndex);
                        if (branch.contains("Condition", 10)) {
                            CompoundTag condition = branch.getCompound("Condition");
                            if (condition.contains("Parameters", 10)) {
                                canonicalizeParameters(condition.getCompound("Parameters"));
                            }
                        }

                        if (branch.contains("Body", 9)) {
                            canonicalizeNodes(branch.getList("Body", 10), depth + 1);
                        }
                    }
                }
            }
        }
    }

    private static void canonicalizeParameters(CompoundTag parameters) {
        alias(parameters, "IntervalTicks", "interval_ticks");
        alias(parameters, "Radius", "radius");
        alias(parameters, "Limit", "limit");
        alias(parameters, "Chance", "chance");
        alias(parameters, "Ticks", "ticks");
        alias(parameters, "Duration", "duration_ticks");
        alias(parameters, "DurationTicks", "duration_ticks");
        alias(parameters, "Amount", "amount");
        alias(parameters, "Amplifier", "amplifier");
        alias(parameters, "Effect", "effect");
        alias(parameters, "Message", "message");
        alias(parameters, "Strength", "strength");
        alias(parameters, "Speed", "speed");
        alias(parameters, "Target", "target");
    }

    private static void alias(CompoundTag parameters, String oldKey, String canonicalKey) {
        if (!parameters.contains(canonicalKey) && parameters.contains(oldKey)) {
            Tag value = parameters.get(oldKey);
            if (value != null) {
                parameters.put(canonicalKey, value.copy());
            }
        }

        parameters.remove(oldKey);
    }

    private static UniversalLaw defaultDraft(int storedSlot, ServerPlayer player) {
        CompoundTag message = new CompoundTag();
        message.putString("message", "Reality obeys your law.");
        long now = System.currentTimeMillis();
        return new UniversalLaw(
            2,
            UUID.randomUUID(),
            0,
            storedSlot,
            "Untitled Universal Law",
            player.getUUID(),
            false,
            LawScope.PERSONAL,
            null,
            new LawTrigger(UniversalLawIds.MANUAL, new CompoundTag()),
            List.of(new LawNode(UniversalLawIds.MIND_MESSAGE, message)),
            LawCooldownPolicy.NONE,
            LawLimits.DEFAULT,
            LawExceptionPolicy.NONE,
            now,
            now,
            "Draft not saved"
        );
    }

    private static CompoundTag editorEnvelope(int clientSlot, boolean exists, UniversalLaw law, int expectedRevision) {
        CompoundTag envelope = new CompoundTag();
        envelope.putInt("Slot", clientSlot);
        envelope.putBoolean("Exists", exists);
        envelope.putInt("ExpectedRevision", expectedRevision);
        envelope.put("Law", law.toTag());
        return envelope;
    }

    private static CompoundTag managerSnapshot(UniversalLawSavedData data, UniversalLawNetwork.EditorSession session, ServerPlayer player, String message) {
        CompoundTag snapshot = new CompoundTag();
        snapshot.putUUID("Session", session.token());
        ListTag summaries = new ListTag();

        for (int clientSlot = 1; clientSlot <= 5; clientSlot++) {
            CompoundTag summary = new CompoundTag();
            summary.putInt("Slot", clientSlot);
            UniversalLaw law = data.getSlot(clientSlot).orElse(null);
            summary.putBoolean("Occupied", law != null);
            if (law != null) {
                summary.putBoolean("CanEdit", UniversalLawAccess.mayEdit(player, law));
                summary.putUUID("Id", law.id());
                summary.putInt("Revision", law.revision());
                summary.putString("Name", law.name());
                summary.putBoolean("Enabled", law.enabled());
                summary.putString("Scope", law.scope().serializedName());
                summary.putString("TriggerType", law.trigger().typeId().toString());
                summary.put("Trigger", law.trigger().toTag());
                UniversalLawNetwork.LawSummaryCounts counts = countNodes(law.body());
                summary.putInt("NodeCount", counts.nodes());
                summary.putInt("DestructiveCount", counts.destructive());
                summary.putInt("WorldRuleCount", counts.worldRules());
                summary.putBoolean(
                    "HasExceptions",
                    law.exceptionPolicy().ownerMode() != LawOwnerExceptionMode.NONE
                        || law.exceptionPolicy().excludeAllFullGauntletHolders()
                        || !law.exceptionPolicy().exactMatchers().isEmpty()
                );
                if (!law.disabledReason().isBlank()) {
                    summary.putString("DisabledReason", law.disabledReason());
                }
            }

            summaries.add(summary);
        }

        snapshot.put("Laws", summaries);
        if (message != null && !message.isBlank()) {
            snapshot.putString("Message", message);
        }

        return snapshot;
    }

    private static UniversalLawNetwork.LawSummaryCounts countNodes(List<LawNode> nodes) {
        int count = 0;
        int destructive = 0;
        int worldRules = 0;

        for (LawNode node : nodes) {
            count++;
            if (UniversalLawIds.DESTRUCTIVE_ACTIONS.contains(node.typeId())) {
                destructive++;
            }

            if (UniversalLawIds.WORLD_RULES.contains(node.typeId())) {
                worldRules++;
            }

            UniversalLawNetwork.LawSummaryCounts nested = countNodes(node.children());
            count += nested.nodes();
            destructive += nested.destructive();
            worldRules += nested.worldRules();

            for (LawElseIfBranch branch : node.elseIfBranches()) {
                UniversalLawNetwork.LawSummaryCounts predicate = countNodes(List.of(branch.condition()));
                UniversalLawNetwork.LawSummaryCounts body = countNodes(branch.body());
                count += predicate.nodes() + body.nodes();
                destructive += predicate.destructive() + body.destructive();
                worldRules += predicate.worldRules() + body.worldRules();
            }

            nested = countNodes(node.otherwise());
            count += nested.nodes();
            destructive += nested.destructive();
            worldRules += nested.worldRules();
        }

        return new UniversalLawNetwork.LawSummaryCounts(count, destructive, worldRules);
    }

    private static CompoundTag validationTag(LawValidationResult validation, UniversalLaw law) {
        CompoundTag result = new CompoundTag();
        result.putBoolean("Valid", validation.valid());
        result.putInt("NodeCount", validation.nodeCount());
        result.putInt("ActionCount", validation.actionCount());
        result.putInt("EstimatedCost", validation.estimatedCost());
        result.put("Law", law.toTag());
        Map<String, UUID> nodeAddresses = new HashMap<>();
        Map<String, UUID> branchAddresses = new HashMap<>();
        indexValidationAddresses(law.body(), "body", nodeAddresses, branchAddresses);
        ListTag issues = new ListTag();

        for (LawValidationIssue issue : validation.issues()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Severity", issue.severity().name());
            tag.putString("Code", issue.code());
            tag.putString("Path", issue.path());
            tag.putString("Message", issue.message());
            bestAddress(issue.path(), nodeAddresses).ifPresent(id -> tag.putUUID("NodeId", id));
            bestAddress(issue.path(), branchAddresses).ifPresent(id -> tag.putUUID("BranchId", id));
            issues.add(tag);
        }

        result.put("Issues", issues);
        return result;
    }

    private static void indexValidationAddresses(List<LawNode> nodes, String base, Map<String, UUID> nodeAddresses, Map<String, UUID> branchAddresses) {
        for (int index = 0; index < nodes.size(); index++) {
            LawNode node = nodes.get(index);
            String path = base + "[" + index + "]";
            nodeAddresses.put(path, node.nodeId());
            indexValidationAddresses(node.children(), path + ".children", nodeAddresses, branchAddresses);

            for (int branchIndex = 0; branchIndex < node.elseIfBranches().size(); branchIndex++) {
                LawElseIfBranch branch = node.elseIfBranches().get(branchIndex);
                String branchPath = path + ".elseIfBranches[" + branchIndex + "]";
                branchAddresses.put(branchPath, branch.branchId());
                nodeAddresses.put(branchPath + ".condition", branch.condition().nodeId());
                indexValidationAddresses(branch.body(), branchPath + ".body", nodeAddresses, branchAddresses);
            }

            indexValidationAddresses(node.otherwise(), path + ".otherwise", nodeAddresses, branchAddresses);
        }
    }

    private static Optional<UUID> bestAddress(String issuePath, Map<String, UUID> addresses) {
        return addresses.entrySet()
            .stream()
            .filter(entry -> issuePath.startsWith(entry.getKey()))
            .max(Comparator.comparingInt(entry -> entry.getKey().length()))
            .map(Entry::getValue);
    }

    private static void copyRequestIdentity(CompoundTag request, CompoundTag response) {
        for (String key : List.of("ClientRequestId", "DraftFingerprint")) {
            Tag value = request.get(key);
            if (value != null) {
                response.put(key, value.copy());
            }
        }
    }

    private static UniversalLawSavedData storage(MinecraftServer server) {
        UniversalLawSavedData data = UniversalLawSavedData.get(server);
        if (!data.legacyMigrationComplete()) {
            ServerLevel overworld = server.overworld();
            ArrayList<CompoundTag> sources = new ArrayList<>();
            ArrayList<MinefinityGauntletModVariables.WorldVariables> worldStores = new ArrayList<>();

            for (ServerLevel level : server.getAllLevels()) {
                MinefinityGauntletModVariables.WorldVariables legacy = MinefinityGauntletModVariables.WorldVariables.get(level);
                worldStores.add(legacy);
                sources.add(legacy.universal_laws.copy());
            }

            MinefinityGauntletModVariables.MapVariables mapStore = MinefinityGauntletModVariables.MapVariables.get(overworld);
            sources.add(mapStore.UniversalLaws.copy());
            data.importLegacy(sources.toArray(CompoundTag[]::new));

            for (MinefinityGauntletModVariables.WorldVariables legacy : worldStores) {
                legacy.universal_laws = new CompoundTag();
                legacy.setDirty();
            }

            mapStore.UniversalLaws = new CompoundTag();
            mapStore.setDirty();
            UniversalLawEngine.invalidate(server);
        }

        return data;
    }

    private static boolean allowOpenRequest(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        UniversalLawNetwork.RequestWindow window = OPEN_REQUESTS.get(player.getUUID());
        if (window == null || window.server() != player.server || now - window.startedAt() >= 20L) {
            OPEN_REQUESTS.put(player.getUUID(), new UniversalLawNetwork.RequestWindow(player.server, now, 1));
            return true;
        }

        if (window.requests() >= 10) {
            return false;
        }

        OPEN_REQUESTS.put(player.getUUID(), new UniversalLawNetwork.RequestWindow(player.server, window.startedAt(), window.requests() + 1));
        return true;
    }

    private static void lawFx(ServerPlayer player, int profile, float intensity) {
        long seed = player.serverLevel().getGameTime() ^ player.getUUID().getLeastSignificantBits();
        AbilityFx.burst(player.serverLevel(), player.position().add(0.0, 1.0, 0.0), 6, profile, 9.0F, intensity, 70, seed);
        AbilityFx.ring(player.serverLevel(), player.position(), 6, profile, 13.0F, intensity, 80, seed ^ 1515870810L);
    }

    private static UniversalLawNetwork.EditorSession createSession(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        UniversalLawNetwork.EditorSession session = new UniversalLawNetwork.EditorSession(player.server, UUID.randomUUID(), now + 12000L, now, 0);
        SERVER_SESSIONS.put(player.getUUID(), session);
        return session;
    }

    private static UniversalLawNetwork.EditorSession requireSession(ServerPlayer player, UUID token) {
        if (!UniversalLawAccess.mayOpen(player)) {
            sendError(player, token, "Universal Law authority was lost; hold the Infinity Gauntlet and reopen the manager.");
            return null;
        }

        UniversalLawNetwork.EditorSession session = SERVER_SESSIONS.get(player.getUUID());
        long now = player.serverLevel().getGameTime();
        if (session != null && session.server() == player.server && now <= session.expiresAt()) {
            if (now - session.windowStartedAt() >= 20L) {
                session = new UniversalLawNetwork.EditorSession(player.server, session.token(), session.expiresAt(), now, 0);
            }

            if (session.requestsInWindow() >= 80) {
                sendError(player, NO_SESSION, "Too many editor requests; wait a moment and retry.");
                return null;
            } else {
                session = new UniversalLawNetwork.EditorSession(
                    player.server, session.token(), session.expiresAt(), session.windowStartedAt(), session.requestsInWindow() + 1
                );
                SERVER_SESSIONS.put(player.getUUID(), session);
                if (!session.token().equals(token)) {
                    sendError(player, NO_SESSION, "Universal Law editor session expired; reopen the manager.");
                    return null;
                } else {
                    session = new UniversalLawNetwork.EditorSession(
                        player.server, session.token(), now + 12000L, session.windowStartedAt(), session.requestsInWindow()
                    );
                    SERVER_SESSIONS.put(player.getUUID(), session);
                    return session;
                }
            }
        } else {
            if (session != null && session.server() == player.server) {
                SERVER_SESSIONS.remove(player.getUUID());
            }

            sendError(player, NO_SESSION, "Universal Law editor session expired; reopen the manager.");
            return null;
        }
    }

    private static void sendError(ServerPlayer player, UUID session, String message) {
        CompoundTag error = new CompoundTag();
        error.putString("Message", message != null && !message.isBlank() ? message : "The server rejected that Universal Law operation.");
        send(player, (byte)4, -1, session, error);
    }

    private static void send(ServerPlayer player, byte operation, int clientSlot, UUID session, CompoundTag data) {
        PacketDistributor.sendToPlayer(player, new UniversalLawNetwork.Message(operation, clientSlot, session, data));
    }

    private static void handleClient(UniversalLawNetwork.Message message) {
        if (!message.sessionToken().equals(NO_SESSION)) {
            clientSession = message.sessionToken();
        }

        if (message.operation() == 0) {
            CLIENT_REVISIONS.clear();
            CLIENT_LAW_IDS.clear();
            ListTag laws = message.data().getList("Laws", 10);

            for (int index = 0; index < laws.size(); index++) {
                CompoundTag summary = laws.getCompound(index);
                if (summary.getBoolean("Occupied")) {
                    CLIENT_REVISIONS.put(summary.getInt("Slot"), summary.getInt("Revision"));
                    if (summary.hasUUID("Id")) {
                        CLIENT_LAW_IDS.put(summary.getInt("Slot"), summary.getUUID("Id"));
                    }
                }
            }
        }

        clientResponseHandler.accept(Integer.valueOf(message.operation()), message.data());
    }

    private static boolean validClientSlot(int slot) {
        return slot >= 1 && slot <= 5;
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null && !message.isBlank()) {
            return message.length() > 180 ? message.substring(0, 180) : message;
        } else {
            return exception.getClass().getSimpleName();
        }
    }

    private record EditorSession(MinecraftServer server, UUID token, long expiresAt, long windowStartedAt, int requestsInWindow) {
    }

    private record LawSummaryCounts(int nodes, int destructive, int worldRules) {
    }

    public record Message(byte operation, int clientSlot, UUID sessionToken, CompoundTag data) implements CustomPacketPayload {
        public static final Type<UniversalLawNetwork.Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "universal_law"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UniversalLawNetwork.Message> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
            buffer.writeByte(message.operation());
            buffer.writeVarInt(message.clientSlot());
            buffer.writeUUID(message.sessionToken());
            buffer.writeNbt(message.data());
        }, buffer -> {
            byte operation = buffer.readByte();
            int slot = buffer.readVarInt();
            UUID session = buffer.readUUID();
            if (buffer.readNbt(new NbtAccounter(262144L, 64)) instanceof CompoundTag compound) {
                return new UniversalLawNetwork.Message(operation, slot, session, compound);
            } else {
                throw new IllegalArgumentException("Universal Law payload must contain a compound tag");
            }
        });

        public Message {
            sessionToken = sessionToken == null ? UniversalLawNetwork.NO_SESSION : sessionToken;
            data = data == null ? new CompoundTag() : data.copy();
        }

        @Override
        public Type<UniversalLawNetwork.Message> type() {
            return TYPE;
        }

        private static void handleData(UniversalLawNetwork.Message message, IPayloadContext context) {
            if (context.flow() == PacketFlow.SERVERBOUND) {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        UniversalLawNetwork.handleServer(message, player);
                    }
                });
            } else if (context.flow() == PacketFlow.CLIENTBOUND) {
                context.enqueueWork(() -> UniversalLawNetwork.handleClient(message));
            }
        }
    }

    private record PreparedLaw(UniversalLaw law, int expectedRevision) {
    }

    private record RequestWindow(MinecraftServer server, long startedAt, int requests) {
    }

    @EventBusSubscriber(modid = "minefinity_gauntlet")
    public static final class SessionLifecycle {
        private SessionLifecycle() {
        }

        @SubscribeEvent
        public static void onLogout(PlayerLoggedOutEvent event) {
            UUID playerId = event.getEntity().getUUID();
            UniversalLawNetwork.SERVER_SESSIONS.remove(playerId);
            UniversalLawNetwork.OPEN_REQUESTS.remove(playerId);
        }
    }
}
