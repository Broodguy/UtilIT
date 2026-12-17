package dev.client.mixin;

import dev.client.module.Modules;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Auto Tool: pick the tool before the game sends the start of a block break. */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
	@Inject(method = "startDestroyBlock", at = @At("HEAD"))
	private void client$autoTool(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		Modules.AUTO_TOOL.beforeBreak(pos);
	}
}
