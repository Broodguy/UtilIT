package dev.utilit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.utilit.module.Modules;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom: slower mouse while zoomed, and scrolling changes the zoom instead of the hotbar slot. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "INVOKE", target = "Ljava/lang/Double;doubleValue()D", ordinal = 0))
	private double utilit$zoomSensitivity(double sensitivity) {
		double scale = Modules.ZOOM.sensitivityScale();
		if (scale >= 1.0) {
			return sensitivity;
		}
		// vanilla uses (s * 0.6 + 0.2)^3; scale the inner term so the result scales by scale^3
		return Math.max(0.0, ((sensitivity * 0.6 + 0.2) * scale - 0.2) / 0.6);
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void utilit$zoomScroll(long window, double xoffset, double yoffset, CallbackInfo ci) {
		if (Modules.ZOOM.onScroll(yoffset)) {
			ci.cancel();
		}
	}
}
