package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.world.level.levelgen.RandomSupport;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import ru.dbotthepony.mc.prng.ChaChaRandomSource;

@Mixin(RandomSupport.class)
public abstract class RandomSupportMixin {
	@Overwrite
	@Final
	public static long generateUniqueSeed() {
		return ChaChaRandomSource.generateSeed();
	}
}
