package ru.dbotthepony.mc.prng;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.RandomSequence;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.level.saveddata.SavedData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import ru.dbotthepony.mc.prng.mixin.RandomSequencesAccessor;

import java.util.HashMap;
import java.util.function.BiConsumer;

public final class BetterRandomSequences extends RandomSequences {
	private static final Logger LOGGER = LogManager.getLogger();

	private RandomSequencesAccessor self() {
		return (RandomSequencesAccessor) (Object) this;
	}

	public BetterRandomSequences(long seed) {
		super(seed);
	}

	public BetterRandomSequences(long seed, CompoundTag tag, HolderLookup.Provider provider) {
		super(seed);

		self().better_random$includeWorldSeed(tag.getBoolean("includeWorldSeed"));
		self().better_random$includeSequenceId(tag.getBoolean("includeSequenceId"));
		self().better_random$salt(tag.getInt("salt"));

		var compound = tag.getCompound("sequences");

		for (var key : compound.getAllKeys()) {
			try {
				var location = ResourceLocation.parse(key);
				var rng = ChaChaRandomSource.CODEC.decode(NbtOps.INSTANCE, compound.get(key)).map(Pair::getFirst).getOrThrow();
				betterSequences.put(location, new BetterRandomSequence(rng.source()));
			} catch (RuntimeException err) {
				LOGGER.error("Unable to deserialize random sequence at {}", key, err);
			}
		}
	}

	private final HashMap<ResourceLocation, BetterRandomSequence> betterSequences = new HashMap<>();

	@Override
	public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
		// super.save(tag, registries);
		tag.putBoolean("includeWorldSeed", self().better_random$includeWorldSeed());
		tag.putBoolean("includeSequenceId", self().better_random$includeSequenceId());
		tag.putInt("salt", self().better_random$salt());

		var compound = new CompoundTag();
		tag.put("sequences", compound);

		for (var entry : betterSequences.entrySet()) {
			if (entry.getValue().actualRandom.generator().isShouldBePersistent()) // don't inflate sequences file, seeding time is negligible for HC-256 once JIT has done its magic
				compound.put(entry.getKey().toString(), ChaChaRandomSource.CODEC.encodeStart(NbtOps.INSTANCE, entry.getValue().actualRandom.generator()).getOrThrow());
		}

		return tag;
	}

	@Override
	public @NotNull RandomSource get(@NotNull ResourceLocation location) {
		return new DirtyMarkingRandomSource(betterSequences.computeIfAbsent(location, this::createSequence).actualRandom);
	}

	private BetterRandomSequence createSequence(ResourceLocation location) {
		return this.createSequence(location, self().better_random$salt(), self().better_random$includeWorldSeed(), self().better_random$includeSequenceId());
	}

	private BetterRandomSequence createSequence(ResourceLocation location, int salt, boolean includeWorldSeed, boolean includeSequenceId) {
		return new BetterRandomSequence(location, salt, self().better_random$worldSeed(), includeWorldSeed, includeSequenceId);
	}

	@Override
	public void forAllSequences(@NotNull BiConsumer<ResourceLocation, RandomSequence> action) {
		betterSequences.forEach(action);
	}

	@Override
	public int clear() {
		int i = betterSequences.size();
		betterSequences.clear();
		return i;
	}

	@Override
	public void reset(@NotNull ResourceLocation sequence) {
		betterSequences.put(sequence, createSequence(sequence));
	}

	@Override
	public void reset(@NotNull ResourceLocation sequence, int seed, boolean includeWorldSeed, boolean includeSequenceId) {
		betterSequences.put(sequence, createSequence(sequence, seed, includeWorldSeed, includeSequenceId));
	}

	public static SavedData.Factory<BetterRandomSequences> betterFactory(final long seed) {
		return new SavedData.Factory<>(
			() -> new BetterRandomSequences(seed),
			(tag, provider) -> new BetterRandomSequences(seed, tag, provider),
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES
		);
	}
}
