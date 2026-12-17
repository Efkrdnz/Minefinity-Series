package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

public class SoulCaptureSystemProcedure {
    public static void captureEntity(Entity sourceEntity, Entity targetEntity) {
        if (sourceEntity instanceof ServerPlayer player) {
            if (!(targetEntity instanceof Player) && targetEntity.isAlive()) {
                ServerLevel level = (ServerLevel)player.level();
                CompoundTag entityData = new CompoundTag();
                targetEntity.save(entityData);
                CompoundTag playerData = player.getPersistentData();
                ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);
                capturedList.add(entityData);
                playerData.put("SoulStoneCaptured", capturedList);
                player.onUpdateAbilities();
                targetEntity.discard();
                level.sendParticles(ParticleTypes.SOUL, targetEntity.getX(), targetEntity.getY() + 1.0, targetEntity.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
                player.displayClientMessage(Component.literal("Entity captured! Total: " + getCapturedCount(player)), true);
            }
        }
    }

    public static void releaseNewest(Entity sourceEntity) {
        if (sourceEntity instanceof ServerPlayer player) {
            ServerLevel level = (ServerLevel)player.level();
            CompoundTag playerData = player.getPersistentData();
            ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);
            if (capturedList.isEmpty()) {
                player.displayClientMessage(Component.literal("No captured entities!"), true);
            } else {
                int index = capturedList.size() - 1;
                CompoundTag entityData = capturedList.getCompound(index);
                EntityType<?> type = EntityType.by(entityData).orElse(null);
                if (type != null) {
                    Entity entity = type.create(level);
                    if (entity != null) {
                        double x = player.getX() + player.getLookAngle().x * 3.0;
                        double y = player.getY();
                        double z = player.getZ() + player.getLookAngle().z * 3.0;
                        entity.load(entityData);
                        entity.absMoveTo(x, y, z, player.getYRot(), 0.0F);
                        level.addFreshEntity(entity);
                        capturedList.remove(index);
                        playerData.put("SoulStoneCaptured", capturedList);
                        player.onUpdateAbilities();
                        level.sendParticles(ParticleTypes.SOUL, x, y + 1.0, z, 30, 0.5, 0.5, 0.5, 0.1);
                        player.displayClientMessage(Component.literal("Entity released! Remaining: " + getCapturedCount(player)), true);
                    }
                }
            }
        }
    }

    public static void releaseAtIndex(Entity sourceEntity, double indexNum) {
        if (sourceEntity instanceof ServerPlayer player) {
            ServerLevel level = (ServerLevel)player.level();
            int index = (int)indexNum;
            CompoundTag playerData = player.getPersistentData();
            ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);
            if (index >= 0 && index < capturedList.size()) {
                CompoundTag entityData = capturedList.getCompound(index);
                EntityType<?> type = EntityType.by(entityData).orElse(null);
                if (type != null) {
                    Entity entity = type.create(level);
                    if (entity != null) {
                        double x = player.getX() + player.getLookAngle().x * 3.0;
                        double y = player.getY();
                        double z = player.getZ() + player.getLookAngle().z * 3.0;
                        entity.load(entityData);
                        entity.absMoveTo(x, y, z, player.getYRot(), 0.0F);
                        level.addFreshEntity(entity);
                        capturedList.remove(index);
                        playerData.put("SoulStoneCaptured", capturedList);
                        player.onUpdateAbilities();
                        level.sendParticles(ParticleTypes.SOUL, x, y + 1.0, z, 30, 0.5, 0.5, 0.5, 0.1);
                        player.displayClientMessage(Component.literal("Entity released!"), true);
                    }
                }
            }
        }
    }

    public static double getCapturedCount(Entity sourceEntity) {
        if (sourceEntity instanceof Player player) {
            CompoundTag playerData = player.getPersistentData();
            ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);
            return capturedList.size();
        } else {
            return 0.0;
        }
    }

    public static String getEntityName(Entity sourceEntity, double indexNum) {
        if (sourceEntity instanceof Player player) {
            int index = (int)indexNum;
            CompoundTag playerData = player.getPersistentData();
            ListTag capturedList = playerData.getList("SoulStoneCaptured", 10);
            if (index >= 0 && index < capturedList.size()) {
                try {
                    CompoundTag entityData = capturedList.getCompound(index);
                    String entityId = entityData.getString("id");
                    if (entityId != null && !entityId.isEmpty()) {
                        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(entityId));
                        if (type != null) {
                            String name = type.getDescription().getString();
                            return name != null ? name : "";
                        } else {
                            return "";
                        }
                    } else {
                        return "";
                    }
                } catch (Exception e) {
                    return "";
                }
            } else {
                return "";
            }
        } else {
            return "";
        }
    }
}
