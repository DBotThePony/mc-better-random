package ru.dbotthepony.mc.prng;

import net.minecraft.util.RandomSource;

import java.util.random.RandomGenerator;

public abstract class RandomGenerator2Source implements RandomSource {
	public abstract RandomGenerator generator();

	@Override
	public final int nextInt() {
		return generator().nextInt();
	}

	@Override
	public final int nextInt(int i) {
		return generator().nextInt(i);
	}

	@Override
	public final long nextLong() {
		return generator().nextLong();
	}

	@Override
	public final boolean nextBoolean() {
		return generator().nextBoolean();
	}

	@Override
	public final float nextFloat() {
		return generator().nextFloat();
	}

	@Override
	public final double nextDouble() {
		return generator().nextDouble();
	}

	@Override
	public final double nextGaussian() {
		return generator().nextGaussian();
	}
}
