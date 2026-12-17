package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.potion.DecayMobEffect;
import net.efkrdnz.minefinitygauntlet.potion.ScreenShakeMobEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class MinefinityGauntletModMobEffects {
    public static final DeferredRegister<MobEffect> REGISTRY = DeferredRegister.create(Registries.MOB_EFFECT, "minefinity_gauntlet");
    public static final DeferredHolder<MobEffect, MobEffect> SCREEN_SHAKE = REGISTRY.register("screen_shake", () -> new ScreenShakeMobEffect());
    public static final DeferredHolder<MobEffect, MobEffect> DECAY = REGISTRY.register("decay", () -> new DecayMobEffect());
}
