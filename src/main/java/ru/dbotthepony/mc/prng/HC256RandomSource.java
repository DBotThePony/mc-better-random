package ru.dbotthepony.mc.prng;

import com.mojang.logging.annotations.MethodsReturnNonnullByDefault;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.io.FastByteArrayInputStream;
import it.unimi.dsi.fastutil.io.FastByteArrayOutputStream;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import org.jetbrains.annotations.NotNull;

import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

@MethodsReturnNonnullByDefault
public final class HC256RandomSource implements RandomGenerator {
	private final int @NotNull [] p = new int[1024];
	private final int @NotNull [] q = new int[1024];
	private long i = 0L;
	private boolean shouldBePersistent = false;

	public boolean isShouldBePersistent() {
		return shouldBePersistent;
	}

	public static final Codec<HC256RandomSource> CODEC = RecordCodecBuilder.create((it) -> {
		return it.group(
			Codec.INT_STREAM.fieldOf("p").forGetter((i) -> Arrays.stream(i.p)),
			Codec.INT_STREAM.fieldOf("q").forGetter((i) -> Arrays.stream(i.q)),
			Codec.LONG.fieldOf("i").forGetter((i) -> i.i)
		).apply(it, HC256RandomSource::new);
	});

	private static final HC256RandomSource GLOBAL;

	static {
		var output = new FastByteArrayOutputStream();
		var stream = new DataOutputStream(output);

		try {
			stream.writeLong(System.nanoTime());
			stream.writeInt(System.identityHashCode(Runtime.getRuntime()));
			stream.writeInt(Runtime.getRuntime().availableProcessors());
			stream.writeLong(Runtime.getRuntime().maxMemory());
			stream.writeLong(Runtime.getRuntime().freeMemory());
			stream.writeLong(Runtime.getRuntime().totalMemory());
			stream.writeLong(System.currentTimeMillis());
			stream.writeBytes(Runtime.version().toString());
			stream.writeLong(ProcessHandle.current().pid());

			ProcessHandle.current().info().commandLine().ifPresent(it -> {
				try {
					stream.writeBytes(it);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});

			ProcessHandle.current().info().user().ifPresent(it -> {
				try {
					stream.writeBytes(it);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});

			ProcessHandle.current().info().totalCpuDuration().ifPresent(it -> {
				try {
					stream.writeLong(it.toNanos());
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});

			ProcessHandle.current().info().startInstant().ifPresent(it -> {
				try {
					stream.writeLong(it.getEpochSecond());
					stream.writeLong(it.getNano());
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});

			var hash = MessageDigest.getInstance("SHA3-512");
			hash.update(output.array, 0, output.length);
			GLOBAL = new HC256RandomSource(hash);
		} catch (IOException | NoSuchAlgorithmException err) {
			throw new RuntimeException(err);
		}
	}

	public record SFC64Seed(long a, long b, long c) {}

	public static long generateSeed() {
		synchronized (GLOBAL) {
			return GLOBAL.nextLong();
		}
	}

	public static SFC64Seed generateSFC64Seed() {
		synchronized (GLOBAL) {
			return new SFC64Seed(GLOBAL.nextLong(), GLOBAL.nextLong(), GLOBAL.nextLong());
		}
	}

	private static int fn1(int x) {
		return Integer.rotateRight(x, 7) ^ Integer.rotateRight(x, 18) ^ (x >>> 3);
	}

	private static int fn2(int x) {
		return Integer.rotateRight(x, 17) ^ Integer.rotateRight(x, 19) ^ (x >>> 10);
	}

	private int g1(int x, int y) {
		int index = (x ^ y) & 1023;
		return (Integer.rotateRight(x, 10) ^ Integer.rotateRight(y, 23)) + q[index];
	}

	private int g2(int x, int y) {
		int index = (x ^ y) & 1023;
		return (Integer.rotateRight(x, 10) ^ Integer.rotateRight(y, 23)) + p[index];
	}

	private int h1(int x) {
		int i0 = x & 255;
		int i1 = (x >>> 8) & 255;
		int i2 = (x >>> 16) & 255;
		int i3 = (x >>> 24) & 255;
		return q[i0] + q[256 + i1] + q[512 + i2] + q[768 + i3];
	}

	private int h2(int x) {
		int i0 = x & 255;
		int i1 = (x >>> 8) & 255;
		int i2 = (x >>> 16) & 255;
		int i3 = (x >>> 24) & 255;
		return p[i0] + p[256 + i1] + p[512 + i2] + p[768 + i3];
	}

	private int round() {
		shouldBePersistent = true;
		int j = (int) (i & 1023L);

		if ((i & 2047) < 1024) {
			p[j] += p[(j - 10) & 1023] + g1(p[(j - 3) & 1023], p[(j - 1023) & 1023]);
			i++;
			return h1(p[(j - 12) & 1023]) ^ p[j];
		} else {
			q[j] += q[(j - 10) & 1023] + g2(q[(j - 3) & 1023], q[(j - 1023) & 1023]);
			i++;
			return h2(q[(j - 12) & 1023]) ^ q[j];
		}
	}

	private HC256RandomSource(IntStream p, IntStream q, long i) {
		System.arraycopy(p.toArray(), 0, this.p, 0, this.p.length);
		System.arraycopy(q.toArray(), 0, this.q, 0, this.q.length);
		this.i = i;
		shouldBePersistent = true;
	}

	private void initialize(int @NotNull [] key) {
		boolean remember = shouldBePersistent;
		i = 0L;
		int[] w = new int[2560];
		System.arraycopy(key, 0, w, 0, 16);

		for (int i = 16; i <= 2559; i++) {
			w[i] = fn2(w[i - 2]) + w[i - 7] + fn1(w[i - 15]) + w[i - 16] + i;
		}

		System.arraycopy(w, 512, p, 0, p.length);
		System.arraycopy(w, 1536, q, 0, q.length);

		for (int i = 0; i < 4096; i++)
			round();

		i = 0L;
		shouldBePersistent = remember;
	}

	public HC256RandomSource(int @NotNull [] key) {
		initialize(key);
	}

	private static int[] toKey(DataInput key) {
		int[] data = new int[16];

		try {
			for (int i = 0; i < 16; i++)
				data[i] = key.readInt();
		} catch (IOException err) {
			throw new RuntimeException(err);
		}

		return data;
	}

	public HC256RandomSource(MessageDigest key) {
		this(toKey(new DataInputStream(new FastByteArrayInputStream(key.digest()))));
	}

	public HC256RandomSource(long seed) {
		setSeed(seed);
	}

	@Override
	public long nextLong() {
		return (((long) round()) << 32) | (round() & 0xFFFFFFFFL);
	}

	@Override
	public int nextInt() {
		return round();
	}

	public Source source() {
		return new Source();
	}

	public void setSeed(long l) {
		shouldBePersistent = true;
		var rng = new SFC64RandomSource(l);
		int[] key = new int[16];

		for (int i = 0; i < 16; i++)
			key[i] = rng.nextInt();

		initialize(key);
	}

	public final class Source extends RandomGenerator2Source {
		@Override
		public HC256RandomSource generator() {
			return HC256RandomSource.this;
		}

		@Override
		public Source fork() {
			int[] data = new int[16];

			for (int i = 0; i < 16; i++)
				data[i] = round();

			return new HC256RandomSource(data).source();
		}

		@Override
		public PositionalRandomFactory forkPositional() {
			int[] entropy = new int[16];

			for (int i = 0; i < 16; i++)
				entropy[i] = round();

			return new Positional(entropy);
		}

		@Override
		public void setSeed(long l) {
			HC256RandomSource.this.setSeed(l);
		}
	}

	public static final class Positional implements PositionalRandomFactory {
		private final int @NotNull [] entropy;

		public Positional(int @NotNull [] entropy) {
			this.entropy = entropy;
		}

		@FunctionalInterface
		private interface EntropyFn {
			void invoke(DataOutput stream) throws IOException;
		}

		private HC256RandomSource.Source increaseEntropy(EntropyFn block) {
			var stream = new FastByteArrayOutputStream();
			var data = new DataOutputStream(stream);

			try {
				for (int j : entropy) data.writeInt(j);
				block.invoke(data);
			} catch (IOException err) {
				throw new RuntimeException(err);
			}

			try {
				var digest = MessageDigest.getInstance("SHA3-512");
				digest.update(stream.array, 0, stream.length);
				return new HC256RandomSource(digest).source();
			} catch (NoSuchAlgorithmException e) {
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
