package ru.dbotthepony.mc.prng;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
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

	public BetterRandomSequences(Context context) {
		super(context.worldSeed());
	}

	public BetterRandomSequences(long seed, CompoundTag tag) {
		super(seed);

		self().better_random$includeWorldSeed(tag.getBoolean("includeWorldSeed").orElseThrow());
		self().better_random$includeSequenceId(tag.getBoolean("includeSequenceId").orElseThrow());
		self().better_random$salt(tag.getInt("salt").orElseThrow());

		var compound = tag.getCompound("sequences").orElseThrow();

		for (var key : compound.keySet()) {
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

	private static Codec<BetterRandomSequences> codec(Context context) {
		return Codec.PASSTHROUGH.xmap(it -> new BetterRandomSequences(context.worldSeed(), (CompoundTag) it.convert(NbtOps.INSTANCE).getValue()), it -> new Dynamic<>(NbtOps.INSTANCE, it.save()));
	}

	public static final SavedDataType<BetterRandomSequences> TYPE = new SavedDataType<>(BetterRandom.SAVEDATA_LOCATION, BetterRandomSequences::new, BetterRandomSequences::codec, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);
}
