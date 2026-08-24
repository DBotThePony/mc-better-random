package ru.dbotthepony.mc.prng;

import com.mojang.logging.annotations.MethodsReturnNonnullByDefault;
import it.unimi.dsi.fastutil.io.FastByteArrayInputStream;
import it.unimi.dsi.fastutil.io.FastByteArrayOutputStream;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.random.RandomGenerator;

@MethodsReturnNonnullByDefault
public class SFC64RandomSource implements RandomGenerator {
	private long a, b, c, counter = 0L;

	// From PractRand docs:
	// good sets include {24,11,3},{25,12,3},{},{} ; older versions used {25,12,3}, which is decent
	private static final int BARREL_SHIFT = 24;
	private static final int RSHIFT = 11;
	private static final int LSHIFT = 3;

	public SFC64RandomSource() {
		var seed = ChaChaRandomSource.generateSFC64Seed();
		a = seed.a();
		b = seed.b();
		c = seed.c();
	}

	public SFC64RandomSource(long seed) {
		a = seed;
		b = seed;
		c = seed;

		for (int i = 0; i < 12; i++)
			round();
	}

	public SFC64RandomSource(long seed0, long seed1) {
		a = seed0;
		b = seed1;
		c = seed0;

		for (int i = 0; i < 14; i++)
			round();
	}

	public SFC64RandomSource(long seed0, long seed1, long seed2) {
		a = seed0;
		b = seed1;
		c = seed2;

		for (int i = 0; i < 18; i++)
			round();
	}

	protected final long round() {
		long tmp = a + b + counter++;
		a = b ^ (b >>> RSHIFT);
		b = c + (c << LSHIFT);
		c = Long.rotateLeft(c, BARREL_SHIFT) + tmp;
		return tmp;
	}

	@Override
	public long nextLong() {
		return round();
	}

	public Source source() {
		return new Source();
	}

	public final class Source extends RandomGenerator2Source {
		@Override
		public RandomGenerator generator() {
			return SFC64RandomSource.this;
		}

		@Override
		public Source fork() {
			return new SFC64RandomSource(nextLong(), nextLong(), nextLong()).source();
		}

		@Override
		public PositionalRandomFactory forkPositional() {
			return new Positional(new long[] { nextLong(), nextLong(), nextLong(), nextLong() });
		}

		@Override
		public void setSeed(long l) {
			a = l;
			b = 0L;
			c = 0L;
			counter = 0L;

			for (int i = 0; i < 12; i++)
				round();
		}
	}

	public static final class Positional implements PositionalRandomFactory {
		private final long[] entropy;

		public Positional(long[] entropy) {
			this.entropy = entropy;
		}

		@FunctionalInterface
		private interface EntropyFn {
			void invoke(DataOutput stream) throws IOException;
		}

		private SFC64RandomSource.Source increaseEntropy(EntropyFn block) {
			var stream = new FastByteArrayOutputStream();
			var data = new DataOutputStream(stream);

			try {
				for (long j : entropy) data.writeLong(j);
				block.invoke(data);
			} catch (IOException err) {
				throw new RuntimeException(err);
			}

			try {
				var digest = MessageDigest.getInstance("SHA-256");
				digest.update(stream.array, 0, stream.length);
				var source = new DataInputStream(new FastByteArrayInputStream(digest.digest()));
				return new SFC64RandomSource(source.readLong(), source.readLong(), source.readLong()).source();
			} catch (NoSuchAlgorithmException | IOException e) {
				throw new RuntimeException(e);
			}
		}

		@Override
		public RandomSource fromHashOf(String s) {
			return increaseEntropy(it -> {
				it.writeByte(0);
				it.writeBytes(s);
			});
		}

		@Override
		public RandomSource fromSeed(long l) {
			return increaseEntropy(it -> {
				it.writeByte(1);
				it.writeLong(l);
			});
		}

		@Override
		public RandomSource at(int i, int i1, int i2) {
			return increaseEntropy(it -> {
				it.writeByte(2);
				it.writeInt(i);
				it.writeInt(i1);
				it.writeInt(i2);
			});
		}

		@Override
		public void parityConfigString(StringBuilder stringBuilder) {
			throw new UnsupportedOperationException();
		}
	}
}
