package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import ru.dbotthepony.mc.prng.BetterRandomSequences;

import java.util.Objects;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Nullable
	private BetterRandomSequences betterRandomSequences;

	private ServerLevel self$brng() {
		return (ServerLevel) (Object) this;
	}

	@Overwrite
	public RandomSource getRandomSequence(Identifier location) {
		return getRandomSequences().get(location, self$brng().getSeed());
	}

	@Overwrite
	public RandomSequences getRandomSequences() {
		if (this.betterRandomSequences == null) {
			ServerLevel overworld = Objects.requireNonNull(
				self$brng()
				.getServer()
				.getLevel(Level.OVERWORLD), "MinecraftServer lacks an Overworld Level, cannot continue. (exception thrown by BetterRandom)");

			this.betterRandomSequences = overworld
				.getDataStorage()
				.computeIfAbsent(BetterRandomSequences.TYPE);
		}

		return this.betterRandomSequences;
	}
}
