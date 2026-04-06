package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.dbotthepony.mc.prng.SFC64RandomSource;

@Mixin(value = WorldgenRandom.class, priority = 10000) // ensure this mixin is applied over other "regular" mixins
public abstract class WorldgenRandomMixin {
	@Shadow
	@Mutable
	private RandomSource randomSource;

	// This is a mixed bag of a solution.
	// On one hand, we cover all cases where WorldgenRandom getting called within vanilla code,
	// on other hand it also detours and redirects calls done by mods, which *may* delibarately use LCG or Xoroshiro128++
	// But we also need to consider that mods will likely just copy/do what vanilla code does, and hence
	// they expect code to follow same behavior as vanilla, so in such case us redirecting PRNG is completely desirable
	@Redirect(
		method = "<init>(Lnet/minecraft/util/RandomSource;)V",
		at = @At(
			value = "FIELD",
			target = "randomSource:Lnet/minecraft/util/RandomSource;",
			opcode = Opcodes.PUTFIELD
		)
	)
	public void constructorMix(WorldgenRandom self, RandomSource randomSource) {
		if (randomSource instanceof LCGAccessor rng) {
			this.randomSource = new SFC64RandomSource(rng.better_random$seed().get()).source();
		} else if (randomSource instanceof XoroshiroRNGAccessor rng) {
			var underlying = (XoroshiroAccessor) rng.better_random$randomNumberGenerator();
			this.randomSource = new SFC64RandomSource(underlying.better_random$seedHi(), underlying.better_random$seedLo()).source();
		} else {
			this.randomSource = randomSource;
		}
	}

	@Overwrite
	public static RandomSource seedSlimeChunk(int chunkX, int chunkZ, long levelSeed, long salt) {
		return new LegacyRandomSource(
			levelSeed
				+ (chunkX * chunkX * 4987142L)
				+ (chunkX * 5947611L)
				+ ((long) chunkZ) * chunkZ * 4392871L
				+ (chunkZ * 389711L)
				^ salt
		);
	}
}
