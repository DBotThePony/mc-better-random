package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import ru.dbotthepony.mc.prng.SFC64RandomSource;

@Mixin(RandomSource.class)
public interface RandomSourceMixin {
	@Overwrite
	@Final
	static RandomSource create() {
		return new SFC64RandomSource().source();
	}

	@Overwrite
	@Final
	static RandomSource create(long seed) {
		return new SFC64RandomSource(seed).source();
	}
}
