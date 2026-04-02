package ru.dbotthepony.mc.prng;

import it.unimi.dsi.fastutil.io.FastByteArrayOutputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomSequence;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;

public final class BetterRandomSequence extends RandomSequence {
	private static final XoroshiroRandomSource DUMMY = new XoroshiroRandomSource(0, 0);

	public final HC256RandomSource actualRandom;

	public BetterRandomSequence(HC256RandomSource random) {
		super(DUMMY);
		this.actualRandom = random;
	}

	public BetterRandomSequence(ResourceLocation location, int salt, long worldSeed, boolean includeWorldSeed, boolean includeSequenceId) {
		super(DUMMY);

		try {
			var stream = new FastByteArrayOutputStream();
			var data = new DataOutputStream(stream);

			if (includeWorldSeed)
				data.writeLong(worldSeed);

			data.writeInt(salt);

			if (includeSequenceId) {
				data.writeBytes(location.getNamespace());
				data.writeByte(0);
				data.writeBytes(location.getPath());
			}

			var digest = MessageDigest.getInstance("SHA3-512");
			digest.update(stream.array, 0, stream.length);
			actualRandom = new HC256RandomSource(digest);
		} catch (NoSuchAlgorithmException | IOException e) {
			throw new RuntimeException(e);
		}
	}

	@Override
	public @NotNull RandomSource random() {
		return actualRandom;
	}
}
