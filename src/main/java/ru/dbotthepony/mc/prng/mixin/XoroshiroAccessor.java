package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.world.level.levelgen.Xoroshiro128PlusPlus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Xoroshiro128PlusPlus.class)
public interface XoroshiroAccessor {
	@Accessor("seedLo")
	long better_random$seedLo();
	@Accessor("seedHi")
	long better_random$seedHi();
}
