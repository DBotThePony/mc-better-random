package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.LootContext;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import ru.dbotthepony.mc.prng.ChaChaRandomSource;

@Mixin(LootContext.Builder.class)
public abstract class LootContextBuilderMixin {
	@Nullable
	@Shadow
	private RandomSource random;

	private LootContext.Builder self() {
		return (LootContext.Builder) (Object) this;
	}

	@Overwrite
	public LootContext.Builder withOptionalRandomSeed(long seed) {
		if (seed != 0L)
			this.random = ChaChaRandomSource.fromSeed(seed).source();

		return self();
	}
}
