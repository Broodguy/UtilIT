package dev.utilit.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.utilit.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zoom: narrows the field of view. */
@Mixin(Camera.class)
public class CameraMixin {
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float utilit$zoom(float fov) {
		return fov / Modules.ZOOM.fovDivisor();
	}
}
