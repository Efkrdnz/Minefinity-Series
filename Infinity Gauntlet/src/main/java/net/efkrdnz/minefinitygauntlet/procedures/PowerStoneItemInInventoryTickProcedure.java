package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMobEffects;
import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LevelAccessor;

public class PowerStoneItemInInventoryTickProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity, ItemStack itemstack) {
        if (entity != null) {
            if (entity instanceof LivingEntity _entity && !_entity.level().isClientSide()) {
                _entity.addEffect(new MobEffectInstance(MinefinityGauntletModMobEffects.DECAY, 5, 0));
            }

            if (itemstack.getEnchantmentLevel(world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK)) == 0) {
                itemstack.enchant(world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK), 4);
            }

            if (world instanceof ServerLevel && entity.tickCount % 12 == 0) {
                PowerFxNetwork.sendAttached(entity, PowerFxNetwork.FxType.PASSIVE_AURA, 1.0F);
            }
        }
    }
}
