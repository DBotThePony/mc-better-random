package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.world.level.levelgen.Xoroshiro128PlusPlus;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(XoroshiroRandomSource.class)
public interface XoroshiroRNGAccessor {
	@Accessor("randomNumberGenerator")
	Xoroshiro128PlusPlus better_random$randomNumberGenerator();
}
