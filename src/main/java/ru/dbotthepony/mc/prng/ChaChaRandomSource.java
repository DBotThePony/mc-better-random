package ru.dbotthepony.mc.prng;

import com.mojang.logging.annotations.MethodsReturnNonnullByDefault;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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
public final class ChaChaRandomSource implements RandomGenerator {
	private static final int CONST0 = 0x65787061; // expa
	private static final int CONST1 = 0x6e642033; // nd 3
	private static final int CONST2 = 0x322d6279; // 2-by
	private static final int CONST3 = 0x7465206b; // te k

	private final int[] generatedBlock = new int[16];
	private int positionInBlock = 16;

	private int[] key;
	private final int rounds;
	private long counter0;
	private long counter1;

	private boolean shouldBePersistent = false;

	public boolean isShouldBePersistent() {
		return shouldBePersistent;
	}

	public record SerializedState(int rounds, int[] key, int[] generatedBlock, long counter0, long counter1) {
		public static final Codec<SerializedState> CODEC = RecordCodecBuilder.create(it -> {
			return it.group(
				Codec.INT.optionalFieldOf("rounds", 20).forGetter(SerializedState::rounds),
				Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of)
					.validate(v -> { if (v.length != 8) return DataResult.error(() -> "Incoming key is not 8 ints in length"); else return DataResult.success(v); })
					.fieldOf("key").forGetter(SerializedState::key),
				Codec.INT_STREAM.fieldOf("generated_block")
					.xmap(IntStream::toArray, IntStream::of)
						.validate(v -> { if (v.length > 16) return DataResult.error(() -> "Incoming generated_block is bigger than allowed 16 32int block"); else return DataResult.success(v); })
						.forGetter(SerializedState::generatedBlock),
				Codec.LONG.optionalFieldOf("counter0", 0L).forGetter(SerializedState::counter0),
				Codec.LONG.optionalFieldOf("counter1", 0L).forGetter(SerializedState::counter1)
			).apply(it, SerializedState::new);
		});
	}

	public static final Codec<ChaChaRandomSource> CODEC = SerializedState.CODEC.xmap(ChaChaRandomSource::new, ChaChaRandomSource::serialize);

	public SerializedState serialize() {
		return new SerializedState(rounds, key.clone(), Arrays.copyOfRange(generatedBlock, positionInBlock, 16), counter0, counter1);
	}

	public ChaChaRandomSource(int rounds, int[] key, long counter0, long counter1) {
		if (key.length != 8)
			throw new IllegalArgumentException("Key must be 8 ints in length, " + key.length + " given");

		this.key = key;
		this.rounds = rounds;
		this.counter0 = counter0;
		this.counter1 = counter1;
	}

	public ChaChaRandomSource(int rounds, int[] key) {
		this(rounds, key, 0L, 0L);
	}

	public ChaChaRandomSource(SerializedState state) {
		this(state.rounds, state.key, state.counter0, state.counter1);

		if (state.generatedBlock.length != 0) {
			positionInBlock = 16 - state.generatedBlock.length;
			System.arraycopy(state.generatedBlock, 0, generatedBlock, positionInBlock, state.generatedBlock.length);
		}

		shouldBePersistent = true;
	}

	public static ChaChaRandomSource fromSeed(long seed) {
		var rng = new SFC64RandomSource(seed);
		int[] key = new int[8];

		for (int i = 0; i < 8; i++)
			key[i] = rng.nextInt();

		return new ChaChaRandomSource(12, key);
	}

	public static ChaChaRandomSource fromStream(int rounds, DataInput stream) {
		try {
			return new ChaChaRandomSource(rounds, new int[] {
				stream.readInt(), stream.readInt(),
				stream.readInt(), stream.readInt(),
				stream.readInt(), stream.readInt(),
				stream.readInt(), stream.readInt(),
			});
		} catch (IOException err) {
			throw new RuntimeException(err);
		}
	}

	public static ChaChaRandomSource fromDigest(int rounds, MessageDigest digest) {
		return fromStream(rounds, new DataInputStream(new FastByteArrayInputStream(digest.digest())));
	}

	private static final ChaChaRandomSource GLOBAL;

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

			var hash = MessageDigest.getInstance("SHA3-256");
			hash.update(output.array, 0, output.length);
			GLOBAL = fromDigest(20, hash);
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

	private void qr(int ai, int bi, int ci, int di) {
		var a = generatedBlock[ai];
		var b = generatedBlock[bi];
		var c = generatedBlock[ci];
		var d = generatedBlock[di];

		a += b;
		d = Integer.rotateLeft(d ^ a, 16);

		c += d;
		b = Integer.rotateLeft(b ^ c, 12);

		a += b;
		d = Integer.rotateLeft(d ^ a, 8);

		c += d;
		b = Integer.rotateLeft(b ^ c, 7);

		generatedBlock[ai] = a;
		generatedBlock[bi] = b;
		generatedBlock[ci] = c;
		generatedBlock[di] = d;
	}

	private void generate() {
		generatedBlock[0] = CONST0;
		generatedBlock[1] = CONST1;
		generatedBlock[2] = CONST2;
		generatedBlock[3] = CONST3;

		generatedBlock[4] = key[0];
		generatedBlock[5] = key[1];
		generatedBlock[6] = key[2];
		generatedBlock[7] = key[3];
		generatedBlock[8] = key[4];
		generatedBlock[9] = key[5];
		generatedBlock[10] = key[6];
		generatedBlock[11] = key[7];

		generatedBlock[12] = (int) (counter0 >>> 32);
		generatedBlock[13] = (int) counter0;

		generatedBlock[14] = (int) (counter1 >>> 32);
		generatedBlock[15] = (int) counter1;

		var originalBlock = generatedBlock.clone();

		for (int round = 0; round < rounds >>> 1; round++) {
			qr(0, 4, 8,  12);
			qr(1, 5, 9,  13);
			qr(2, 6, 10, 14);
			qr(3, 7, 11, 15);

			qr(0, 5, 10, 15);
			qr(1, 6, 11, 12);
			qr(2, 7, 8,  13);
			qr(3, 4, 9,  14);
		}

		for (int i = 0; i < 16; i++) {
			generatedBlock[i] += originalBlock[i];
		}

		if (++this.counter0 == 0L)
			counter1++;

		positionInBlock = 0;
		shouldBePersistent = true;
	}

	@Override
	public long nextLong() {
		return (((long) nextInt()) << 32) | (nextInt() & 0xFFFFFFFFL);
	}

	@Override
	public int nextInt() {
		if (positionInBlock == 16)
			generate();

		return generatedBlock[positionInBlock++];
	}

	public void setSeed(long l) {
		shouldBePersistent = true;
		var rng = new SFC64RandomSource(l);
		int[] key = new int[8];

		for (int i = 0; i < 8; i++)
			key[i] = rng.nextInt();

		this.key = key;
	}

	public Source source() {
		return new Source();
	}

	public final class Source extends RandomGenerator2Source {
		public static final Codec<Source> CODEC = ChaChaRandomSource.CODEC.xmap(ChaChaRandomSource::source, Source::generator);

		@Override
		public ChaChaRandomSource generator() {
			return ChaChaRandomSource.this;
		}

		@Override
		public ChaChaRandomSource.Source fork() {
			int[] data = new int[8];

			for (int i = 0; i < 8; i++)
				data[i] = ChaChaRandomSource.this.nextInt();

			return new ChaChaRandomSource(rounds, data).source();
		}

		@Override
		public PositionalRandomFactory forkPositional() {
			int[] data = new int[16];

			for (int i = 0; i < 16; i++)
				data[i] = ChaChaRandomSource.this.nextInt();

			return new Positional(data);
		}

		@Override
		public void setSeed(long l) {
			ChaChaRandomSource.this.setSeed(l);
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

		private ChaChaRandomSource.Source increaseEntropy(ChaChaRandomSource.Positional.EntropyFn block) {
			var stream = new FastByteArrayOutputStream();
			var data = new DataOutputStream(stream);

			try {
				for (int j : entropy) data.writeInt(j);
				block.invoke(data);
			} catch (IOException err) {
				throw new RuntimeException(err);
			}

			try {
				var digest = MessageDigest.getInstance("SHA3-256");
				digest.update(stream.array, 0, stream.length);
				return fromDigest(20, digest).source();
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
