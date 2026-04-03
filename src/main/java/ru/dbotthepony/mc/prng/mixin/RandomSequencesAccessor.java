package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.world.RandomSequences;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RandomSequences.class)
public interface RandomSequencesAccessor {
	@Accessor("includeWorldSeed")
	boolean better_random$includeWorldSeed();
	@Accessor("includeSequenceId")
	boolean better_random$includeSequenceId();
	@Accessor("salt")
	int better_random$salt();
	@Accessor("worldSeed")
	long better_random$worldSeed();

	@Accessor("includeWorldSeed")
	void better_random$includeWorldSeed(boolean value);
	@Accessor("includeSequenceId")
	void better_random$includeSequenceId(boolean value);
	@Accessor("salt")
	void better_random$salt(int value);
}
