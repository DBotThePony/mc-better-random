package ru.dbotthepony.mc.prng;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.function.Supplier;

public final class BetterRandom implements ModInitializer {
	public static final String MOD_ID = "better_random";
	public static final Identifier SAVEDATA_LOCATION = Identifier.fromNamespaceAndPath(MOD_ID, "sequences");

	//private static RandomSource createWorldRandomC2ME(Supplier<Thread> thread) {
		// TODO: actually implement proper integration
		//  also, this shouldn't be synchronized, per say, in this way, but instead throw an exception when
		//  concurrently accessed (to match C2ME and vanilla behavior)
		//return new SynchronizedGJRAND64RandomSource();
	//}

	public static RandomSource createWorldRandom(Supplier<Thread> thread) {
		//if (ModList.get().isLoaded("c2me"))
		//	return createWorldRandomC2ME(thread);

		return new SFC64RandomSource().source();
	}

	@Override
	public void onInitialize() {

	}
}
