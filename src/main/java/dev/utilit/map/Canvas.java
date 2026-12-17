package dev.utilit.map;

/**
 * A small software raster in screen pixels (straight-alpha ARGB). Every shape is anti-aliased by
 * coverage, so the minimap stays sharp at any GUI scale and rotation.
 */
public final class Canvas {
	public int w;
	public int h;
	public int[] px = new int[0];

	public void resize(int w, int h) {
		if (w != this.w || h != this.h) {
			this.w = w;
			this.h = h;
			this.px = new int[w * h];
		}
	}

	public void copyFrom(int[] src) {
		System.arraycopy(src, 0, this.px, 0, Math.min(src.length, this.px.length));
	}

	/** Source-over of color at coverage a (0..1). */
	public static int over(int dst, int src, float a) {
		float sa = ((src >>> 24) / 255f) * a;
		if (sa <= 0.002f) {
			return dst;
		}
		if (sa >= 0.998f) {
			return src | 0xFF000000;
		}
		float da = (dst >>> 24) / 255f;
		float oa = sa + da * (1f - sa);
		if (oa <= 0f) {
			return 0;
		}
		float k = da * (1f - sa);
		int r = Math.round((((src >> 16) & 0xFF) * sa + ((dst >> 16) & 0xFF) * k) / oa);
		int g = Math.round((((src >> 8) & 0xFF) * sa + ((dst >> 8) & 0xFF) * k) / oa);
		int b = Math.round(((src & 0xFF) * sa + (dst & 0xFF) * k) / oa);
		return (Math.round(oa * 255f) << 24) | (r << 16) | (g << 8) | b;
	}

	public void blend(int x, int y, int color, float a) {
		if (x < 0 || y < 0 || x >= this.w || y >= this.h || a <= 0f) {
			return;
		}
		int i = y * this.w + x;
		this.px[i] = over(this.px[i], color, Math.min(1f, a));
	}

	public void disc(float cx, float cy, float r, int color) {
		int x0 = (int) Math.floor(cx - r - 1), x1 = (int) Math.ceil(cx + r + 1);
		int y0 = (int) Math.floor(cy - r - 1), y1 = (int) Math.ceil(cy + r + 1);
		for (int y = y0; y <= y1; y++) {
			float dy = y + 0.5f - cy;
			for (int x = x0; x <= x1; x++) {
				float dx = x + 0.5f - cx;
				float cov = r - (float) Math.sqrt(dx * dx + dy * dy) + 0.5f;
				if (cov > 0f) {
					this.blend(x, y, color, cov);
				}
			}
		}
	}

	/** Rounded rectangle centred on (cx, cy), grown outwards by grow pixels (for outlines). */
	public void roundRect(float cx, float cy, float hw, float hh, float r, float grow, int color) {
		float ex = hw + grow, ey = hh + grow, er = r + grow;
		int x0 = (int) Math.floor(cx - ex - 1), x1 = (int) Math.ceil(cx + ex + 1);
		int y0 = (int) Math.floor(cy - ey - 1), y1 = (int) Math.ceil(cy + ey + 1);
		for (int y = y0; y <= y1; y++) {
			float qy = Math.abs(y + 0.5f - cy) - (ey - er);
			for (int x = x0; x <= x1; x++) {
				float qx = Math.abs(x + 0.5f - cx) - (ex - er);
				float ox = Math.max(qx, 0f), oy = Math.max(qy, 0f);
				float sdf = (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0f) - er;
				float cov = 0.5f - sdf;
				if (cov > 0f) {
					this.blend(x, y, color, cov);
				}
			}
		}
	}

	/** Ring of the given stroke width centred on radius r. */
	public void ring(float cx, float cy, float r, float width, int color) {
		float o = r + width / 2f;
		int x0 = (int) Math.floor(cx - o - 1), x1 = (int) Math.ceil(cx + o + 1);
		int y0 = (int) Math.floor(cy - o - 1), y1 = (int) Math.ceil(cy + o + 1);
		for (int y = y0; y <= y1; y++) {
			float dy = y + 0.5f - cy;
			for (int x = x0; x <= x1; x++) {
				float dx = x + 0.5f - cx;
				float cov = width / 2f - Math.abs((float) Math.sqrt(dx * dx + dy * dy) - r) + 0.5f;
				if (cov > 0f) {
					this.blend(x, y, color, cov);
				}
			}
		}
	}

	/** Convex polygon {x0,y0,x1,y1,...}, grown outwards by grow pixels (for outlines). */
	public void convex(float[] p, float grow, int color) {
		int n = p.length / 2;
		float area = 0;
		float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			area += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1];
			minX = Math.min(minX, p[2 * i]);
			maxX = Math.max(maxX, p[2 * i]);
			minY = Math.min(minY, p[2 * i + 1]);
			maxY = Math.max(maxY, p[2 * i + 1]);
		}
		float sign = area >= 0 ? 1f : -1f;
		float[] nx = new float[n], ny = new float[n], nd = new float[n];
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			float ex = p[2 * j] - p[2 * i], ey = p[2 * j + 1] - p[2 * i + 1];
			float len = (float) Math.sqrt(ex * ex + ey * ey);
			if (len < 1e-4f) {
				len = 1e-4f;
			}
			// inward normal
			nx[i] = -ey / len * sign;
			ny[i] = ex / len * sign;
			nd[i] = nx[i] * p[2 * i] + ny[i] * p[2 * i + 1];
		}
		int x0 = (int) Math.floor(minX - grow - 1), x1 = (int) Math.ceil(maxX + grow + 1);
		int y0 = (int) Math.floor(minY - grow - 1), y1 = (int) Math.ceil(maxY + grow + 1);
		for (int y = y0; y <= y1; y++) {
			float fy = y + 0.5f;
			for (int x = x0; x <= x1; x++) {
				float fx = x + 0.5f;
				float d = Float.MAX_VALUE;
				for (int i = 0; i < n; i++) {
					d = Math.min(d, nx[i] * fx + ny[i] * fy - nd[i]);
				}
				float cov = d + grow + 0.5f;
				if (cov > 0f) {
					this.blend(x, y, color, cov);
				}
			}
		}
	}
}
