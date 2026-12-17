package dev.utilit.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.utilit.mixin.GameRendererInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** World to GUI coordinates, using the exact matrices of the frame being drawn (view bobbing included). */
public final class Projection {
	private static final Matrix4f MVP = new Matrix4f();
	private static final Vector4f TMP = new Vector4f();
	private static Vec3 cam = Vec3.ZERO;
	private static int width;
	private static int height;

	/** Clip-space values of the last projected point, usable for off-screen directions. */
	public static float clipX;
	public static float clipY;
	public static float clipW;

	private Projection() {}

	public static void update(Minecraft mc, int guiWidth, int guiHeight) {
		GameRenderState state = mc.gameRenderer.gameRenderState();
		CameraRenderState cs = state.levelRenderState.cameraRenderState;
		PoseStack bob = new PoseStack();
		GameRendererInvoker inv = (GameRendererInvoker) mc.gameRenderer;
		inv.utilit$bobHurt(cs, bob);
		if (state.optionsRenderState.bobView) {
			inv.utilit$bobView(cs, bob);
		}
		MVP.set(cs.projectionMatrix).mul(bob.last().pose()).mul(cs.viewRotationMatrix);
		cam = cs.pos;
		width = guiWidth;
		height = guiHeight;
	}

	public static Vec3 camera() {
		return cam;
	}

	/**
	 * Writes screen x/y into out[0..1]. Returns false when the point is behind the camera
	 * (clipX/clipY/clipW are still set so callers can find an edge direction).
	 */
	public static boolean project(double x, double y, double z, float[] out) {
		TMP.set((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z), 1f);
		MVP.transform(TMP);
		clipX = TMP.x;
		clipY = TMP.y;
		clipW = TMP.w;
		if (TMP.w <= 0.01f) {
			return false;
		}
		float nx = TMP.x / TMP.w;
		float ny = TMP.y / TMP.w;
		out[0] = (nx * 0.5f + 0.5f) * width;
		out[1] = (0.5f - ny * 0.5f) * height;
		return true;
	}
}
