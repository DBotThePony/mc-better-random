package ru.dbotthepony.mc.prng.mixin;

import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.atomic.AtomicLong;

@Mixin(LegacyRandomSource.class)
public interface LCGAccessor {
	@Accessor("seed")
	AtomicLong better_random$seed();
}
