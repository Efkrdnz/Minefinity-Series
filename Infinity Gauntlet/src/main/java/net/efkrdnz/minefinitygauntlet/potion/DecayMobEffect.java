package net.efkrdnz.minefinitygauntlet.potion;

import java.util.Set;
import net.efkrdnz.minefinitygauntlet.procedures.DecayOnEffectActiveTickProcedure;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.EffectCure;

public class DecayMobEffect extends MobEffect {
    public DecayMobEffect() {
        super(MobEffectCategory.HARMFUL, -10092442);
    }

    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effectInstance) {
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        DecayOnEffectActiveTickProcedure.execute(entity.level(), entity);
        return super.applyEffectTick(entity, amplifier);
    }
}
