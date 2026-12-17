package dev.utilit.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small line icons, centred on (cx, cy), about 9 units across. */
public final class Icons {
	private static final float W = 1.2f;

	private Icons() {}

	/** Eye: lens outline with a pupil; struck through when off. */
	public static void eye(GuiGraphicsExtractor g, float cx, float cy, int color, boolean off) {
		int seg = 10;
		float rx = 4.6f, ry = 2.6f;
		for (int side = -1; side <= 1; side += 2) {
			float px = cx - rx, py = cy;
			for (int i = 1; i <= seg; i++) {
				double t = Math.PI * i / seg;
				float nx = cx - (float) Math.cos(t) * rx, ny = cy + side * (float) Math.sin(t) * ry;
				Draw.line(g, px, py, nx, ny, W, color);
				px = nx;
				py = ny;
			}
		}
		Draw.circle(g, cx, cy, 1.4f, color);
		if (off) {
			Draw.line(g, cx - 4, cy + 4, cx + 4, cy - 4, W, color);
		}
	}

	/** Folded map; struck through when off. */
	public static void map(GuiGraphicsExtractor g, float cx, float cy, int color, boolean off) {
		float[][] pts = {{cx - 4.5f, cy - 2.8f}, {cx - 1.5f, cy - 3.8f}, {cx + 1.5f, cy - 2.8f}, {cx + 4.5f, cy - 3.8f},
			{cx + 4.5f, cy + 2.8f}, {cx + 1.5f, cy + 3.8f}, {cx - 1.5f, cy + 2.8f}, {cx - 4.5f, cy + 3.8f}};
		for (int i = 0; i < pts.length; i++) {
			float[] a = pts[i], b = pts[(i + 1) % pts.length];
			Draw.line(g, a[0], a[1], b[0], b[1], W, color);
		}
		Draw.line(g, cx - 1.5f, cy - 3.8f, cx - 1.5f, cy + 2.8f, W * 0.8f, color);
		Draw.line(g, cx + 1.5f, cy - 2.8f, cx + 1.5f, cy + 3.8f, W * 0.8f, color);
		if (off) {
			Draw.line(g, cx - 4.5f, cy + 4.5f, cx + 4.5f, cy - 4.5f, W, color);
		}
	}

	public static void plus(GuiGraphicsExtractor g, float cx, float cy, int color) {
		Draw.line(g, cx - 4, cy, cx + 4, cy, W * 1.2f, color);
		Draw.line(g, cx, cy - 4, cx, cy + 4, W * 1.2f, color);
	}

	public static void cross(GuiGraphicsExtractor g, float cx, float cy, int color) {
		Draw.line(g, cx - 3, cy - 3, cx + 3, cy + 3, W * 1.2f, color);
		Draw.line(g, cx - 3, cy + 3, cx + 3, cy - 3, W * 1.2f, color);
	}

	/** Crosshair target (move to my position). */
	public static void target(GuiGraphicsExtractor g, float cx, float cy, int color) {
		Draw.ring(g, cx, cy, 3f, W, color);
		Draw.line(g, cx, cy - 5, cx, cy - 2, W, color);
		Draw.line(g, cx, cy + 2, cx, cy + 5, W, color);
		Draw.line(g, cx - 5, cy, cx - 2, cy, W, color);
		Draw.line(g, cx + 2, cy, cx + 5, cy, W, color);
	}
}
