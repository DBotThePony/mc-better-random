package ru.dbotthepony.mc.prng;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.RandomSequence;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.level.saveddata.SavedDataType;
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

	public BetterRandomSequences() {
		super();
	}

	public BetterRandomSequences(CompoundTag tag) {
		super();

		self().better_random$includeWorldSeed(tag.getBoolean("includeWorldSeed").orElseThrow());
		self().better_random$includeSequenceId(tag.getBoolean("includeSequenceId").orElseThrow());
		self().better_random$salt(tag.getInt("salt").orElseThrow());

		var compound = tag.getCompound("sequences").orElseThrow();

		for (var key : compound.keySet()) {
			try {
				var location = Identifier.parse(key);
				var rng = ChaChaRandomSource.CODEC.decode(NbtOps.INSTANCE, compound.get(key)).map(Pair::getFirst).getOrThrow();
				betterSequences.put(location, new BetterRandomSequence(rng.source()));
			} catch (RuntimeException err) {
				LOGGER.error("Unable to deserialize random sequence at {}", key, err);
			}
		}
	}

	private final HashMap<Identifier, BetterRandomSequence> betterSequences = new HashMap<>();

	public @NotNull CompoundTag save() {
		var tag = new CompoundTag();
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
	public @NotNull RandomSource get(@NotNull Identifier location, long seed) {
		return new DirtyMarkingRandomSource(betterSequences.computeIfAbsent(location, it -> createSequence(it, seed)).actualRandom);
	}

	private BetterRandomSequence createSequence(Identifier location, long seed) {
		return this.createSequence(location, seed, self().better_random$salt(), self().better_random$includeWorldSeed(), self().better_random$includeSequenceId());
	}

	private BetterRandomSequence createSequence(Identifier location, long seed, int salt, boolean includeWorldSeed, boolean includeSequenceId) {
		return new BetterRandomSequence(location, salt, seed, includeWorldSeed, includeSequenceId);
	}

	@Override
	public void forAllSequences(@NotNull BiConsumer<Identifier, RandomSequence> action) {
		betterSequences.forEach(action);
	}

	@Override
	public int clear() {
		int i = betterSequences.size();
		betterSequences.clear();
		return i;
	}

	@Override
	public void reset(@NotNull Identifier sequence, long seed) {
		betterSequences.put(sequence, createSequence(sequence, seed));
	}

	@Override
	public void reset(@NotNull Identifier sequence, long seed, int salt, boolean includeWorldSeed, boolean includeSequenceId) {
		betterSequences.put(sequence, createSequence(sequence, seed, salt, includeWorldSeed, includeSequenceId));
	}

	public static final SavedDataType<BetterRandomSequences> TYPE = new SavedDataType<>(
		BetterRandom.SAVEDATA_LOCATION,
		BetterRandomSequences::new,
		Codec.PASSTHROUGH.xmap(it -> new BetterRandomSequences((CompoundTag) it.convert(NbtOps.INSTANCE).getValue()), it -> new Dynamic<>(NbtOps.INSTANCE, it.save())),
		DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES
	);
}
