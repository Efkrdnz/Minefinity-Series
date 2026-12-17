package net.efkrdnz.minefinitygauntlet.procedures;

import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent.Pre;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber
public class S5ShootProcedure {
    @SubscribeEvent
    public static void onEntityTick(Pre event) {
        execute(event, event.getEntity().level(), event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), event.getEntity());
    }

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        execute(null, world, x, y, z, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            double X = 0.0;
            double angle = 0.0;
            double Y = 0.0;
            double Z = 0.0;
            double Numerical_value = 0.0;
            double yaw = 0.0;
            if (entity instanceof Player
                && (
                    (entity instanceof LivingEntity _livEnt ? _livEnt.getMainHandItem() : ItemStack.EMPTY).getItem() == MinefinityGauntletModItems.S_5.get()
                        || (entity instanceof LivingEntity _livEnt ? _livEnt.getMainHandItem() : ItemStack.EMPTY).getItem()
                            == MinefinityGauntletModItems.INFINITY_GAUNTLET.get()
                )
                && GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), 0) == 1
                && entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).block_to_telekinesis.getBlock() != Blocks.AIR) {
                Numerical_value = entity.getBbWidth() + 2.5;
                yaw = entity.getYRot();
                angle = entity.getXRot();

                for (int index0 = 0; index0 < 1; index0++) {
                    X = x - Numerical_value * Math.cos(Math.toRadians(angle)) * Math.sin(Math.toRadians(yaw));
                    Y = y + 1.5 - Numerical_value * Math.sin(Math.toRadians(angle));
                    Z = z + Numerical_value * Math.cos(Math.toRadians(angle)) * Math.cos(Math.toRadians(yaw));
                    if (world instanceof ServerLevel _serverLevel) {
                        Entity entityinstance = EntityType.FALLING_BLOCK.create(_serverLevel);
                        if (entityinstance != null) {
                            CompoundTag _compoundTag = entityinstance.saveWithoutId(new CompoundTag());
                            _compoundTag.put(
                                "BlockState", NbtUtils.writeBlockState(entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).block_to_telekinesis)
                            );
                            entityinstance.load(_compoundTag);
                            entityinstance.setPos(X, Y, Z);
                            entityinstance.getPersistentData()
                                .putString(
                                    "id_block",
                                    BuiltInRegistries.BLOCK
                                        .getKey(entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).block_to_telekinesis.getBlock())
                                        .toString()
                                );
                            entityinstance.getPersistentData().putString("ownerentity", entity.getStringUUID());

                            for (int index1 = 0; index1 < 20; index1++) {
                                entityinstance.setDeltaMovement(
                                    new Vec3(3.0 * entity.getLookAngle().x, 3.0 * entity.getLookAngle().y, 3.0 * entity.getLookAngle().z)
                                );
                            }

                            _serverLevel.addFreshEntity(entityinstance);
                        }
                    }

                    Numerical_value += 0.2;
                }

                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.block_to_telekinesis = Blocks.AIR.defaultBlockState();
                _vars.syncPlayerVariables(entity);
            }
        }
    }
}
