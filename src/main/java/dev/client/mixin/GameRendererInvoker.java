package dev.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererInvoker {
	@Invoker("bobHurt")
	void client$bobHurt(CameraRenderState cameraState, PoseStack poseStack);

	@Invoker("bobView")
	void client$bobView(CameraRenderState cameraState, PoseStack poseStack);
}
