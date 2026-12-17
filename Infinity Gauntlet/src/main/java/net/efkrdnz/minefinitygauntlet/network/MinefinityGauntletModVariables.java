package net.efkrdnz.minefinitygauntlet.network;

import java.util.function.Supplier;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.AbilityFavorites;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries.Keys;

@EventBusSubscriber(bus = Bus.MOD)
public class MinefinityGauntletModVariables {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(Keys.ATTACHMENT_TYPES, "minefinity_gauntlet");
    public static final Supplier<AttachmentType<MinefinityGauntletModVariables.PlayerVariables>> PLAYER_VARIABLES = ATTACHMENT_TYPES.register(
        "player_variables",
        () -> AttachmentType.<CompoundTag, MinefinityGauntletModVariables.PlayerVariables>serializable(
                () -> new MinefinityGauntletModVariables.PlayerVariables()
            )
            .build()
    );

    @SubscribeEvent
    public static void init(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(
            MinefinityGauntletModVariables.SavedDataSyncMessage.TYPE,
            MinefinityGauntletModVariables.SavedDataSyncMessage.STREAM_CODEC,
            MinefinityGauntletModVariables.SavedDataSyncMessage::handleData
        );
        MinefinityGauntletMod.addNetworkMessage(
            MinefinityGauntletModVariables.PlayerVariablesSyncMessage.TYPE,
            MinefinityGauntletModVariables.PlayerVariablesSyncMessage.STREAM_CODEC,
            MinefinityGauntletModVariables.PlayerVariablesSyncMessage::handleData
        );
        MinefinityGauntletMod.addNetworkMessage(
            BeamStateSync.BeamStateMessage.TYPE, BeamStateSync.BeamStateMessage.STREAM_CODEC, BeamStateSync.BeamStateMessage::handleData
        );
        MinefinityGauntletMod.addNetworkMessage(PowerFxNetwork.Message.TYPE, PowerFxNetwork.Message.STREAM_CODEC, PowerFxNetwork.Message::handleData);
    }

    @EventBusSubscriber
    public static class EventBusVariableHandlers {
        @SubscribeEvent
        public static void onPlayerLoggedInSyncPlayerVariables(PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                clearBeamState(player);
                player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).syncPlayerVariables(event.getEntity());
            }
        }

        @SubscribeEvent
        public static void onPlayerRespawnedSyncPlayerVariables(PlayerRespawnEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).syncPlayerVariables(event.getEntity());
            }
        }

        @SubscribeEvent
        public static void onPlayerChangedDimensionSyncPlayerVariables(PlayerChangedDimensionEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                clearBeamState(player);
                player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).syncPlayerVariables(event.getEntity());
            }
        }

        @SubscribeEvent
        public static void clonePlayer(Clone event) {
            MinefinityGauntletModVariables.PlayerVariables original = event.getOriginal().getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            MinefinityGauntletModVariables.PlayerVariables clone = new MinefinityGauntletModVariables.PlayerVariables();
            clone.ancX = original.ancX;
            clone.ancY = original.ancY;
            clone.ancZ = original.ancZ;
            clone.SelectedStone = original.SelectedStone;
            clone.SelectedPower = original.SelectedPower;
            clone.s1s = original.s1s;
            clone.s1p = original.s1p;
            clone.s2s = original.s2s;
            clone.s2p = original.s2p;
            clone.s3s = original.s3s;
            clone.s3p = original.s3p;
            clone.s4s = original.s4s;
            clone.s4p = original.s4p;
            clone.s5s = original.s5s;
            clone.s5p = original.s5p;
            clone.s6s = original.s6s;
            clone.s6p = original.s6p;
            clone.abilityFavorites = (int[])original.abilityFavorites.clone();
            clone.block_to_telekinesis = original.block_to_telekinesis;
            clone.soul_barrier = original.soul_barrier;
            if (!event.isWasDeath()) {
                clone.r1rc = original.r1rc;
                clone.teleblock = original.teleblock;
                clone.apending = original.apending;
                clone.singularity = original.singularity;
                clone.singularityShrink = original.singularityShrink;
            }

            event.getEntity().setData(MinefinityGauntletModVariables.PLAYER_VARIABLES, clone);
        }

        private static void clearBeamState(ServerPlayer player) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            variables.beamPower = false;
            variables.beamSoul = false;
        }

        @SubscribeEvent
        public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                SavedData mapdata = MinefinityGauntletModVariables.MapVariables.get(event.getEntity().level());
                SavedData worlddata = MinefinityGauntletModVariables.WorldVariables.get(event.getEntity().level());
                if (mapdata != null) {
                    PacketDistributor.sendToPlayer(player, new MinefinityGauntletModVariables.SavedDataSyncMessage(0, mapdata));
                }

                if (worlddata != null) {
                    PacketDistributor.sendToPlayer(player, new MinefinityGauntletModVariables.SavedDataSyncMessage(1, worlddata));
                }
            }
        }

        @SubscribeEvent
        public static void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                SavedData worlddata = MinefinityGauntletModVariables.WorldVariables.get(event.getEntity().level());
                if (worlddata != null) {
                    PacketDistributor.sendToPlayer(player, new MinefinityGauntletModVariables.SavedDataSyncMessage(1, worlddata));
                }
            }
        }
    }

    public static class MapVariables extends SavedData {
        public static final String DATA_NAME = "minefinity_gauntlet_mapvars";
        public boolean colorshift = false;
        @Deprecated(forRemoval = true)
        public CompoundTag UniversalLaws = new CompoundTag();
        public String WorldSunderBlocks = "\"\"";
        static MinefinityGauntletModVariables.MapVariables clientSide = new MinefinityGauntletModVariables.MapVariables();

        public static MinefinityGauntletModVariables.MapVariables load(CompoundTag tag, Provider lookupProvider) {
            MinefinityGauntletModVariables.MapVariables data = new MinefinityGauntletModVariables.MapVariables();
            data.read(tag, lookupProvider);
            return data;
        }

        public void read(CompoundTag nbt, Provider lookupProvider) {
            this.colorshift = nbt.getBoolean("colorshift");
            this.UniversalLaws = nbt.get("UniversalLaws") instanceof CompoundTag UniversalLaws ? UniversalLaws : new CompoundTag();
            this.WorldSunderBlocks = nbt.getString("WorldSunderBlocks");
        }

        @Override
        public CompoundTag save(CompoundTag nbt, Provider lookupProvider) {
            nbt.putBoolean("colorshift", this.colorshift);
            nbt.put("UniversalLaws", this.UniversalLaws);
            nbt.putString("WorldSunderBlocks", this.WorldSunderBlocks);
            return nbt;
        }

        public void syncData(LevelAccessor world) {
            this.setDirty();
            if (world instanceof Level && !world.isClientSide()) {
                PacketDistributor.sendToAllPlayers(new MinefinityGauntletModVariables.SavedDataSyncMessage(0, this));
            }
        }

        public static MinefinityGauntletModVariables.MapVariables get(LevelAccessor world) {
            return world instanceof ServerLevelAccessor serverLevelAcc
                ? serverLevelAcc.getLevel()
                    .getServer()
                    .getLevel(Level.OVERWORLD)
                    .getDataStorage()
                    .computeIfAbsent(
                        new Factory<>(MinefinityGauntletModVariables.MapVariables::new, MinefinityGauntletModVariables.MapVariables::load),
                        "minefinity_gauntlet_mapvars"
                    )
                : clientSide;
        }
    }

    public static class PlayerVariables implements INBTSerializable<CompoundTag> {
        public boolean beamPower = false;
        public boolean r1rc = false;
        public double ancX = 0.0;
        public double ancY = 0.0;
        public double ancZ = 0.0;
        public boolean teleblock = false;
        public double SelectedStone = 0.0;
        public double SelectedPower = 0.0;
        public double s1s = 0.0;
        public double s1p = 0.0;
        public double s2s = 0.0;
        public double s2p = 0.0;
        public double s3s = 0.0;
        public double s3p = 0.0;
        public double s4s = 0.0;
        public double s4p = 0.0;
        public double s5s = 0.0;
        public double s5p = 0.0;
        public double apending = 0.0;
        public double s6s = 0.0;
        public double s6p = 0.0;
        public int[] abilityFavorites = new int[0];
        public BlockState block_to_telekinesis = Blocks.AIR.defaultBlockState();
        public boolean soul_barrier = false;
        public boolean beamSoul = false;
        public boolean singularity = false;
        public boolean singularityShrink = false;

        public CompoundTag serializeNBT(Provider lookupProvider) {
            CompoundTag nbt = new CompoundTag();
            nbt.putBoolean("beamPower", this.beamPower);
            nbt.putBoolean("r1rc", this.r1rc);
            nbt.putDouble("ancX", this.ancX);
            nbt.putDouble("ancY", this.ancY);
            nbt.putDouble("ancZ", this.ancZ);
            nbt.putBoolean("teleblock", this.teleblock);
            nbt.putDouble("SelectedStone", this.SelectedStone);
            nbt.putDouble("SelectedPower", this.SelectedPower);
            nbt.putDouble("s1s", this.s1s);
            nbt.putDouble("s1p", this.s1p);
            nbt.putDouble("s2s", this.s2s);
            nbt.putDouble("s2p", this.s2p);
            nbt.putDouble("s3s", this.s3s);
            nbt.putDouble("s3p", this.s3p);
            nbt.putDouble("s4s", this.s4s);
            nbt.putDouble("s4p", this.s4p);
            nbt.putDouble("s5s", this.s5s);
            nbt.putDouble("s5p", this.s5p);
            nbt.putDouble("apending", this.apending);
            nbt.putDouble("s6s", this.s6s);
            nbt.putDouble("s6p", this.s6p);
            nbt.putIntArray("AbilityFavorites", AbilityFavorites.sanitize(this.abilityFavorites));
            nbt.put("block_to_telekinesis", NbtUtils.writeBlockState(this.block_to_telekinesis));
            nbt.putBoolean("soul_barrier", this.soul_barrier);
            nbt.putBoolean("beamSoul", this.beamSoul);
            nbt.putBoolean("singularity", this.singularity);
            nbt.putBoolean("singularityShrink", this.singularityShrink);
            return nbt;
        }

        public void deserializeNBT(Provider lookupProvider, CompoundTag nbt) {
            this.beamPower = nbt.getBoolean("beamPower");
            this.r1rc = nbt.getBoolean("r1rc");
            this.ancX = nbt.getDouble("ancX");
            this.ancY = nbt.getDouble("ancY");
            this.ancZ = nbt.getDouble("ancZ");
            this.teleblock = nbt.getBoolean("teleblock");
            this.SelectedStone = nbt.getDouble("SelectedStone");
            this.SelectedPower = nbt.getDouble("SelectedPower");
            this.s1s = nbt.getDouble("s1s");
            this.s1p = nbt.getDouble("s1p");
            this.s2s = nbt.getDouble("s2s");
            this.s2p = nbt.getDouble("s2p");
            this.s3s = nbt.getDouble("s3s");
            this.s3p = nbt.getDouble("s3p");
            this.s4s = nbt.getDouble("s4s");
            this.s4p = nbt.getDouble("s4p");
            this.s5s = nbt.getDouble("s5s");
            this.s5p = nbt.getDouble("s5p");
            this.apending = nbt.getDouble("apending");
            this.s6s = nbt.getDouble("s6s");
            this.s6p = nbt.getDouble("s6p");
            this.abilityFavorites = AbilityFavorites.sanitize(nbt.getIntArray("AbilityFavorites"));
            this.block_to_telekinesis = NbtUtils.readBlockState(
                lookupProvider.lookupOrThrow(BuiltInRegistries.BLOCK.key()), nbt.getCompound("block_to_telekinesis")
            );
            this.soul_barrier = nbt.getBoolean("soul_barrier");
            this.beamSoul = nbt.getBoolean("beamSoul");
            this.singularity = nbt.getBoolean("singularity");
            this.singularityShrink = nbt.getBoolean("singularityShrink");
        }

        public void syncPlayerVariables(Entity entity) {
            if (entity instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer, new MinefinityGauntletModVariables.PlayerVariablesSyncMessage(this));
            }
        }
    }

    public record PlayerVariablesSyncMessage(MinefinityGauntletModVariables.PlayerVariables data) implements CustomPacketPayload {
        public static final Type<MinefinityGauntletModVariables.PlayerVariablesSyncMessage> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "player_variables_sync")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, MinefinityGauntletModVariables.PlayerVariablesSyncMessage> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> buffer.writeNbt(message.data().serializeNBT(buffer.registryAccess())),
            buffer -> {
                MinefinityGauntletModVariables.PlayerVariablesSyncMessage message = new MinefinityGauntletModVariables.PlayerVariablesSyncMessage(
                    new MinefinityGauntletModVariables.PlayerVariables()
                );
                message.data.deserializeNBT(buffer.registryAccess(), buffer.readNbt());
                return message;
            }
        );

        @Override
        public Type<MinefinityGauntletModVariables.PlayerVariablesSyncMessage> type() {
            return TYPE;
        }

        public static void handleData(MinefinityGauntletModVariables.PlayerVariablesSyncMessage message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND && message.data != null) {
                context.enqueueWork(
                        () -> context.player()
                            .getData(MinefinityGauntletModVariables.PLAYER_VARIABLES)
                            .deserializeNBT(context.player().registryAccess(), message.data.serializeNBT(context.player().registryAccess()))
                    )
                    .exceptionally(e -> {
                        context.connection().disconnect(Component.literal(e.getMessage()));
                        return null;
                    });
            }
        }
    }

    public record SavedDataSyncMessage(int dataType, SavedData data) implements CustomPacketPayload {
        public static final Type<MinefinityGauntletModVariables.SavedDataSyncMessage> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "saved_data_sync")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, MinefinityGauntletModVariables.SavedDataSyncMessage> STREAM_CODEC = StreamCodec.of(
            (buffer, message) -> {
                buffer.writeInt(message.dataType);
                if (message.data != null) {
                    buffer.writeNbt(message.data.save(new CompoundTag(), buffer.registryAccess()));
                }
            }, buffer -> {
                int dataType = buffer.readInt();
                CompoundTag nbt = buffer.readNbt();
                SavedData data = null;
                if (nbt != null) {
                    data = dataType == 0 ? new MinefinityGauntletModVariables.MapVariables() : new MinefinityGauntletModVariables.WorldVariables();
                    if (data instanceof MinefinityGauntletModVariables.MapVariables mapVariables) {
                        mapVariables.read(nbt, buffer.registryAccess());
                    } else if (data instanceof MinefinityGauntletModVariables.WorldVariables worldVariables) {
                        worldVariables.read(nbt, buffer.registryAccess());
                    }
                }

                return new MinefinityGauntletModVariables.SavedDataSyncMessage(dataType, data);
            }
        );

        @Override
        public Type<MinefinityGauntletModVariables.SavedDataSyncMessage> type() {
            return TYPE;
        }

        public static void handleData(MinefinityGauntletModVariables.SavedDataSyncMessage message, IPayloadContext context) {
            if (context.flow() == PacketFlow.CLIENTBOUND && message.data != null) {
                context.enqueueWork(
                        () -> {
                            if (message.dataType == 0) {
                                MinefinityGauntletModVariables.MapVariables.clientSide
                                    .read(message.data.save(new CompoundTag(), context.player().registryAccess()), context.player().registryAccess());
                            } else {
                                MinefinityGauntletModVariables.WorldVariables.clientSide
                                    .read(message.data.save(new CompoundTag(), context.player().registryAccess()), context.player().registryAccess());
                            }
                        }
                    )
                    .exceptionally(e -> {
                        context.connection().disconnect(Component.literal(e.getMessage()));
                        return null;
                    });
            }
        }
    }

    public static class WorldVariables extends SavedData {
        public static final String DATA_NAME = "minefinity_gauntlet_worldvars";
        public boolean TimeSlow = false;
        public boolean TimeStop = false;
        public ListTag reality_scaffolds = new ListTag();
        @Deprecated(forRemoval = true)
        public CompoundTag universal_laws = new CompoundTag();
        public boolean corridor_init = false;
        public double corridor_loop_count = 0.0;
        static MinefinityGauntletModVariables.WorldVariables clientSide = new MinefinityGauntletModVariables.WorldVariables();

        public static MinefinityGauntletModVariables.WorldVariables load(CompoundTag tag, Provider lookupProvider) {
            MinefinityGauntletModVariables.WorldVariables data = new MinefinityGauntletModVariables.WorldVariables();
            data.read(tag, lookupProvider);
            return data;
        }

        public void read(CompoundTag nbt, Provider lookupProvider) {
            this.TimeSlow = nbt.getBoolean("TimeSlow");
            this.TimeStop = nbt.getBoolean("TimeStop");
            this.reality_scaffolds = nbt.getList("RealityScaffolds", 10);
            this.universal_laws = nbt.get("universal_laws") instanceof CompoundTag universal_laws ? universal_laws : new CompoundTag();
            this.corridor_init = nbt.getBoolean("corridor_init");
            this.corridor_loop_count = nbt.getDouble("corridor_loop_count");
        }

        @Override
        public CompoundTag save(CompoundTag nbt, Provider lookupProvider) {
            nbt.putBoolean("TimeSlow", this.TimeSlow);
            nbt.putBoolean("TimeStop", this.TimeStop);
            nbt.put("RealityScaffolds", this.reality_scaffolds);
            nbt.put("universal_laws", this.universal_laws);
            nbt.putBoolean("corridor_init", this.corridor_init);
            nbt.putDouble("corridor_loop_count", this.corridor_loop_count);
            return nbt;
        }

        public void syncData(LevelAccessor world) {
            this.setDirty();
            if (world instanceof ServerLevel level) {
                PacketDistributor.sendToPlayersInDimension(level, new MinefinityGauntletModVariables.SavedDataSyncMessage(1, this));
            }
        }

        public static MinefinityGauntletModVariables.WorldVariables get(LevelAccessor world) {
            return world instanceof ServerLevel level
                ? level.getDataStorage()
                    .computeIfAbsent(
                        new Factory<>(MinefinityGauntletModVariables.WorldVariables::new, MinefinityGauntletModVariables.WorldVariables::load),
                        "minefinity_gauntlet_worldvars"
                    )
                : clientSide;
        }
    }
}
