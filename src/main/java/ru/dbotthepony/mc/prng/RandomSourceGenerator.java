package ru.dbotthepony.mc.prng;

import net.minecraft.util.RandomSource;

import java.util.random.RandomGenerator;

public interface RandomSourceGenerator extends RandomSource, RandomGenerator {
	@Override
	public default int nextInt() {
		return RandomGenerator.super.nextInt();
	}

	@Override
	public default int nextInt(int bound) {
		return RandomGenerator.super.nextInt(bound);
	}

	@Override
	public default int nextInt(int origin, int bound) {
		return RandomGenerator.super.nextInt(origin, bound);
	}

	@Override
	public default float nextFloat() {
		return RandomGenerator.super.nextFloat();
	}

	@Override
	public default boolean nextBoolean() {
		return RandomGenerator.super.nextBoolean();
	}

	@Override
	public default double nextDouble() {
		return RandomGenerator.super.nextDouble();
	}

	@Override
	public default double nextGaussian() {
		return RandomGenerator.super.nextGaussian();
	}
}
