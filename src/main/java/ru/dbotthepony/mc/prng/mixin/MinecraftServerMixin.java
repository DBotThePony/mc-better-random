package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomSequences;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import ru.dbotthepony.mc.prng.BetterRandomSequences;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Nullable
	private BetterRandomSequences betterRandomSequences;

	private MinecraftServer self$brng() {
		return (MinecraftServer) (Object) this;
	}

	@Overwrite
	public RandomSource getRandomSequence(Identifier location) {
		return getRandomSequences().get(location, self$brng().getWorldGenSettings().options().seed());
	}

	@Overwrite
	public RandomSequences getRandomSequences() {
		if (this.betterRandomSequences == null) {
			this.betterRandomSequences = self$brng()
				.getDataStorage()
				.computeIfAbsent(BetterRandomSequences.TYPE);
		}

		return this.betterRandomSequences;
	}
}
