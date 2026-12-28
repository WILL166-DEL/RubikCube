package com.rubikcube.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;

import com.rubikcube.event.Protection;

/** Fabric has no event for this, so the list of blocks to destroy is filtered right after vanilla works it out. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
	@Inject(method = "calculateExplodedPositions", at = @At("RETURN"))
	private void rubikcube$protectBlocks(CallbackInfoReturnable<List<BlockPos>> info) {
		Protection.filterExplosion((Explosion) (Object) this, info.getReturnValue());
	}
}
