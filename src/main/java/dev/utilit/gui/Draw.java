package dev.utilit.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

/**
 * Sub-pixel 2D primitives on top of GuiGraphicsExtractor.fill, plus the client's visual language:
 * thin coloured strokes over a dark shadow stroke, faint tinted fills, dark rounded pills with white
 * text and grey values, and framed bars. Everything on screen should be built from these.
 */
public final class Draw {
	/** Dark under-stroke drawn below every coloured line. */
	public static final int SHADOW = 0x90000000;
	/** Background of labels and small panels. */
	public static final int PILL = 0x90000000;
	/** Background of larger panels (minimap disc). */
	public static final int PANEL = 0xC80C0C12;
	public static final int TEXT = 0xFFFFFFFF;
	public static final int VALUE = 0xFFA9A9B8;
	/** Alpha of tinted fills inside outlines. */
	public static final int FILL = 0x22;
	public static final float STROKE = 1.2f;
	public static final float SHADOW_STROKE = 3f;

	private Draw() {}

	public static int alpha(int c, float a) {
		int na = Math.round(((c >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
		return (na << 24) | (c & 0xFFFFFF);
	}

	public static int withAlpha(int c, int a) {
		return (a << 24) | (c & 0xFFFFFF);
	}

	public static int lerp(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
	}

	public static int healthColor(float frac) {
		return frac > 0.5f ? lerp(0xFFFFD23D, 0xFF4DFF88, (frac - 0.5f) * 2f) : lerp(0xFFFF3B4A, 0xFFFFD23D, frac * 2f);
	}

	public static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
		if (x1 <= x0 || y1 <= y0 || (color >>> 24) == 0) {
			return;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x0, y0);
		pose.scale(x1 - x0, y1 - y0);
		g.fill(0, 0, 1, 1, color);
		pose.popMatrix();
	}

	public static void outline(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float t, int color) {
		rect(g, x0, y0, x1, y0 + t, color);
		rect(g, x0, y1 - t, x1, y1, color);
		rect(g, x0, y0 + t, x0 + t, y1 - t, color);
		rect(g, x1 - t, y0 + t, x1, y1 - t, color);
	}

	public static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width, int color) {
		float dx = x1 - x0;
		float dy = y1 - y0;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 0.25f) {
			return;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x0, y0);
		pose.rotate((float) Math.atan2(dy, dx));
		pose.translate(0f, -width / 2f);
		pose.scale(len, width);
		g.fill(0, 0, 1, 1, color);
		pose.popMatrix();
	}

	public static void roundRect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, int color) {
		r = Math.min(r, Math.min((x1 - x0) / 2f, (y1 - y0) / 2f));
		int steps = Math.max(1, Math.round(r));
		float h = r / steps;
		for (int i = 0; i < steps; i++) {
			float cy = r - (i + 0.5f) * h;
			float inset = r - (float) Math.sqrt(Math.max(0f, r * r - cy * cy));
			rect(g, x0 + inset, y0 + i * h, x1 - inset, y0 + (i + 1) * h, color);
			rect(g, x0 + inset, y1 - (i + 1) * h, x1 - inset, y1 - i * h, color);
		}
		rect(g, x0, y0 + r, x1, y1 - r, color);
	}

	public static void circle(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
		int rows = Math.max(2, Math.round(r));
		float h = r / rows;
		for (int i = 0; i < rows; i++) {
			float y = r - (i + 0.5f) * h;
			float half = (float) Math.sqrt(Math.max(0f, r * r - y * y));
			rect(g, cx - half, cy - r + i * h, cx + half, cy - r + (i + 1) * h, color);
			rect(g, cx - half, cy + r - (i + 1) * h, cx + half, cy + r - i * h, color);
		}
	}

	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, float width, int color) {
		int seg = Math.max(24, Math.round(r * 1.6f));
		float px = cx + r, py = cy;
		for (int i = 1; i <= seg; i++) {
			double a = Math.PI * 2 * i / seg;
			float nx = cx + (float) Math.cos(a) * r;
			float ny = cy + (float) Math.sin(a) * r;
			line(g, px, py, nx, ny, width, color);
			px = nx;
			py = ny;
		}
	}

	public static float ease(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return 1f - (1f - t) * (1f - t) * (1f - t);
	}

	public static float approach(float cur, float target, float speed, float dt) {
		return cur + (target - cur) * (1f - (float) Math.exp(-speed * dt));
	}

	/** A coloured line over its dark shadow line. */
	public static void stroke(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
		line(g, x0, y0, x1, y1, SHADOW_STROKE, alpha(SHADOW, ((color >>> 24) & 0xFF) / 255f));
		line(g, x0, y0, x1, y1, STROKE, color);
	}

	/** Closed polygon outline in the stroke style, with optional tinted fill. */
	public static void polygon(GuiGraphicsExtractor g, float[][] pts, int color, boolean fill) {
		if (fill) {
			fillPolygon(g, pts, withAlpha(color, Math.round(FILL * (((color >>> 24) & 0xFF) / 255f))));
		}
		int n = pts.length;
		for (int i = 0; i < n; i++) {
			float[] a = pts[i], b = pts[(i + 1) % n];
			line(g, a[0], a[1], b[0], b[1], SHADOW_STROKE, alpha(SHADOW, ((color >>> 24) & 0xFF) / 255f));
		}
		for (int i = 0; i < n; i++) {
			float[] a = pts[i], b = pts[(i + 1) % n];
			line(g, a[0], a[1], b[0], b[1], STROKE, color);
		}
	}

	/** Scanline fill of a convex polygon. */
	public static void fillPolygon(GuiGraphicsExtractor g, float[][] pts, int color) {
		float y0 = Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
		for (float[] p : pts) {
			y0 = Math.min(y0, p[1]);
			y1 = Math.max(y1, p[1]);
		}
		int n = pts.length;
		for (float y = y0; y < y1; y += 1f) {
			float yc = Math.min(y + 0.5f, y1 - 0.01f);
			float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				float[] a = pts[i], b = pts[(i + 1) % n];
				if ((a[1] <= yc && b[1] > yc) || (b[1] <= yc && a[1] > yc)) {
					float x = a[0] + (yc - a[1]) / (b[1] - a[1]) * (b[0] - a[0]);
					lo = Math.min(lo, x);
					hi = Math.max(hi, x);
				}
			}
			if (hi > lo) {
				rect(g, lo, y, hi, Math.min(y + 1, y1), color);
			}
		}
	}

	/** Ring in the stroke style. */
	public static void strokeRing(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
		ring(g, cx, cy, r, SHADOW_STROKE, alpha(SHADOW, ((color >>> 24) & 0xFF) / 255f));
		ring(g, cx, cy, r, STROKE, color);
	}

	/** Width of a pill holding a white label and a grey value. */
	public static float pillWidth(Font font, String label, String value) {
		int gap = !label.isEmpty() && !value.isEmpty() ? 4 : 0;
		return font.width(label) + gap + font.width(value) + 6;
	}

	/** Dark rounded label: white text then a grey value, centred on cx with its bottom at y. Returns its top. */
	public static float pill(GuiGraphicsExtractor g, Font font, float cx, float bottom, String label, String value, float alpha) {
		int nw = font.width(label);
		int gap = !label.isEmpty() && !value.isEmpty() ? 4 : 0;
		float tw = nw + gap + font.width(value);
		float ty = bottom - font.lineHeight;
		float tx = cx - tw / 2f;
		roundRect(g, tx - 3, ty - 2, tx + tw + 3, ty + font.lineHeight, 2f, alpha(PILL, alpha));
		int ix = Math.round(tx), iy = Math.round(ty);
		if (!label.isEmpty()) {
			g.text(font, label, ix, iy, alpha(TEXT, alpha), true);
		}
		if (!value.isEmpty()) {
			g.text(font, value, ix + nw + gap, iy, alpha(VALUE, alpha), true);
		}
		return ty - 2;
	}

	/** Framed progress bar (the ESP health bar look). */
	public static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float frac, int color, float alpha) {
		rect(g, x - 1, y - 1, x + w + 1, y + h + 1, alpha(0xB0000000, alpha));
		rect(g, x, y, x + w, y + h, alpha(0x40FFFFFF, alpha));
		rect(g, x, y, x + w * Math.clamp(frac, 0f, 1f), y + h, alpha(color, alpha));
	}

	/** Same pill, left edge at x. Returns its width. */
	public static float pillLeft(GuiGraphicsExtractor g, Font font, float x, float bottom, String label, String value, float alpha) {
		float w = pillWidth(font, label, value);
		pill(g, font, x + w / 2f, bottom, label, value, alpha);
		return w;
	}

	/** Rounded square in a colour with a letter on it (waypoints), centred near (cx, cy) on whole units. */
	public static void badge(GuiGraphicsExtractor g, Font font, float cx, float cy, String letter, int color, float alpha) {
		int x = Math.round(cx - 4.5f), y = Math.round(cy - 4.5f);
		roundRect(g, x - 0.75f, y - 0.75f, x + 9.75f, y + 9.75f, 2.6f, alpha(0xD0000000, alpha));
		roundRect(g, x, y, x + 9, y + 9, 2f, alpha(color | 0xFF000000, alpha));
		if (!letter.isEmpty()) {
			int w = font.width(letter) - 1;
			g.text(font, letter, x + (10 - w) / 2, y + 1, alpha(readableOn(color), alpha), false);
		}
	}

	/** Near-black or white, whichever reads better on the colour. */
	public static int readableOn(int color) {
		int r = (color >> 16) & 0xFF, gr = (color >> 8) & 0xFF, b = color & 0xFF;
		return 0.299f * r + 0.587f * gr + 0.114f * b > 160 ? 0xFF15151A : 0xFFFFFFFF;
	}

	/** First character of a name, upper case. */
	public static String initial(String name) {
		return name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT);
	}

	/** Small diamond marker in the stroke style. */
	public static void diamond(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
		polygon(g, new float[][] {{cx, cy - r}, {cx + r * 0.8f, cy}, {cx, cy + r}, {cx - r * 0.8f, cy}}, color, true);
	}

	/** Coloured dot with a dark rim. */
	public static void dot(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
		circle(g, cx, cy, r + 0.8f, alpha(0xB0000000, ((color >>> 24) & 0xFF) / 255f));
		circle(g, cx, cy, r, color);
	}

	/** Screen frame with two blocks in it (HUD editor button), centred on cx, cy. */
	public static void layoutIcon(GuiGraphicsExtractor g, float cx, float cy, int color) {
		outline(g, cx - 8, cy - 6, cx + 8, cy + 6, 1.2f, color);
		rect(g, cx - 5.5f, cy - 3.5f, cx - 1.5f, cy + 0.5f, color);
		rect(g, cx + 1f, cy + 1.5f, cx + 5.5f, cy + 3.5f, color);
	}

	/** Circular arrow (reset), centred on cx, cy. */
	public static void resetIcon(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
		int seg = 14;
		double a0 = -Math.PI * 0.35, a1 = Math.PI * 1.45;
		float px = cx + (float) Math.cos(a0) * r, py = cy + (float) Math.sin(a0) * r;
		for (int i = 1; i <= seg; i++) {
			double a = a0 + (a1 - a0) * i / seg;
			float nx = cx + (float) Math.cos(a) * r, ny = cy + (float) Math.sin(a) * r;
			line(g, px, py, nx, ny, 1.2f, color);
			px = nx;
			py = ny;
		}
		float ex = cx + (float) Math.cos(a0) * r, ey = cy + (float) Math.sin(a0) * r;
		line(g, ex, ey, ex - 3f, ey - 0.6f, 1.2f, color);
		line(g, ex, ey, ex + 0.4f, ey - 3f, 1.2f, color);
	}
}
