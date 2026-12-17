package dev.utilit.map;

/**
 * Turns tiles into the map image: a shaded block grid around the player, then one sample per
 * screen pixel (rotated, sub-block smooth, edges anti-aliased) masked to a rounded square
 * with the frame on its edge. The result is cached until the view changes.
 */
public final class MapView {
	private int[] grid = new int[0];
	private short[] gh = new short[0];
	private boolean[] gw = new boolean[0];
	private int size;
	private int gx0;
	private int gz0;
	private int gridVersion = -1;
	private int gridCx = Integer.MIN_VALUE;
	private int gridCz;
	private int gridR;
	private boolean gridShade;

	public final Canvas base = new Canvas();
	private double lastX = Double.NaN;
	private double lastZ;
	private float lastRot;
	private float lastBpp;
	private int lastKey;
	private int lastGrid;
	private int gridStamp;
	private int panel;

	/** Frame geometry, in pixels, for overlays. */
	public float center;
	public float half;
	public float border;
	public float corner;

	/**
	 * @param d        image size in pixels
	 * @param bpp      blocks per pixel
	 * @param rot      view rotation (world to screen), radians
	 */
	public void prepare(MapTiles tiles, double meX, double meZ, float rot, int d, float bpp, int radius, boolean shade,
			float border, float corner, int frameColor, int panel) {
		int bx = (int) Math.floor(meX), bz = (int) Math.floor(meZ);
		if (panel != this.panel) {
			this.panel = panel;
			this.gridVersion = -1;
		}
		if (tiles.version != this.gridVersion || bx != this.gridCx || bz != this.gridCz || radius != this.gridR || shade != this.gridShade) {
			this.buildGrid(tiles, bx, bz, radius, shade);
			this.gridVersion = tiles.version;
			this.gridCx = bx;
			this.gridCz = bz;
			this.gridR = radius;
			this.gridShade = shade;
			this.gridStamp++;
		}
		int key = d * 31 + frameColor * 7 + Float.floatToIntBits(border) * 13 + Float.floatToIntBits(corner) * 17;
		if (meX == this.lastX && meZ == this.lastZ && rot == this.lastRot && bpp == this.lastBpp && key == this.lastKey
				&& this.gridStamp == this.lastGrid) {
			return;
		}
		this.lastX = meX;
		this.lastZ = meZ;
		this.lastRot = rot;
		this.lastBpp = bpp;
		this.lastKey = key;
		this.lastGrid = this.gridStamp;

		if (key != this.maskKey || this.base.w != d) {
			this.buildMask(d, border, corner, frameColor);
			this.maskKey = key;
		}

		float sin = (float) Math.sin(rot), cos = (float) Math.cos(rot);
		float relX = (float) (meX - this.gx0), relZ = (float) (meZ - this.gz0);
		int bands = d >= 160 ? 8 : 1;
		int per = (d + bands - 1) / bands;
		if (bands == 1) {
			this.rows(0, d, d, sin, cos, relX, relZ, bpp);
		} else {
			java.util.stream.IntStream.range(0, bands).parallel()
				.forEach(b -> this.rows(b * per, Math.min(d, (b + 1) * per), d, sin, cos, relX, relZ, bpp));
		}
	}

	private void rows(int y0, int y1, int d, float sin, float cos, float relX, float relZ, float bpp) {
		float k = 1f / bpp;
		int[] out = this.base.px;
		float[] mask = this.mask;
		int[] ring = this.ring;
		float du = cos * bpp, dv = -sin * bpp;
		for (int y = y0; y < y1; y++) {
			int lo = this.spanLo[y], hi = this.spanHi[y];
			if (lo >= hi) {
				continue;
			}
			float sy = y + 0.5f - this.center;
			float sx0 = lo + 0.5f - this.center;
			float u = relX + (sx0 * cos + sy * sin) * bpp;
			float v = relZ + (-sx0 * sin + sy * cos) * bpp;
			int row = y * d;
			for (int i = row + lo, end = row + hi; i < end; i++, u += du, v += dv) {
				float m = mask[i];
				int c = 0;
				if (m > 0f) {
					c = this.sample(u, v, k);
					if (m < 1f) {
						c = (Math.round((c >>> 24) * m) << 24) | (c & 0xFFFFFF);
					}
				}
				int r = ring[i];
				if (r != 0) {
					c = Canvas.over(c, r, 1f);
				}
				out[i] = c;
			}
		}
	}

	private float[] mask = new float[0];
	private int[] ring = new int[0];
	private int[] spanLo = new int[0];
	private int[] spanHi = new int[0];
	private int maskKey;

	/** Terrain coverage, frame overlay and the pixel span of each row, for the current geometry. */
	private void buildMask(int d, float border, float corner, int frameColor) {
		this.base.resize(d, d);
		java.util.Arrays.fill(this.base.px, 0);
		this.center = d / 2f;
		this.half = d / 2f;
		this.border = border;
		this.corner = corner;
		this.mask = new float[d * d];
		this.ring = new int[d * d];
		this.spanLo = new int[d];
		this.spanHi = new int[d];
		float shade = border * 3.2f;
		for (int y = 0; y < d; y++) {
			float sy = y + 0.5f - this.center;
			int lo = d, hi = 0;
			for (int x = 0; x < d; x++) {
				float sx = x + 0.5f - this.center;
				float sdf = this.sdf(sx, sy);
				int i = y * d + x;
				float inside = Math.clamp(0.5f - sdf, 0f, 1f);
				this.mask[i] = Math.clamp(0.5f - (sdf + border * 0.5f), 0f, 1f);
				int r = 0;
				// soft shadow just inside the frame
				float depth = -(sdf + border);
				if (depth > 0f && depth < shade) {
					float k = 1f - depth / shade;
					r = Canvas.over(r, 0xFF000000, 0.32f * k * k);
				}
				// one bright pixel along the inner edge
				float hl = Math.clamp(sdf + border + 1.5f, 0f, 1f) - Math.clamp(sdf + border + 0.5f, 0f, 1f);
				if (hl > 0f) {
					r = Canvas.over(r, 0x2CFFFFFF, hl);
				}
				float fc = inside * Math.clamp(sdf + border + 0.5f, 0f, 1f);
				if (fc > 0f) {
					r = Canvas.over(r, frameColor, fc);
				}
				this.ring[i] = r;
				if (inside > 0f) {
					lo = Math.min(lo, x);
					hi = x + 1;
				}
			}
			this.spanLo[y] = lo;
			this.spanHi[y] = hi;
		}
	}

	/** Signed distance to the outer edge of the rounded square (negative inside). */
	public float sdf(float x, float y) {
		float r = this.corner;
		float qx = Math.abs(x) - (this.half - r), qy = Math.abs(y) - (this.half - r);
		float ox = Math.max(qx, 0f), oy = Math.max(qy, 0f);
		return (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0f) - r;
	}

	/** Nearest-block sampling with a one-pixel blend across block edges. */
	private int sample(float u, float v, float k) {
		float fu0 = u - 0.5f, fv0 = v - 0.5f;
		int iu = (int) fu0, iv = (int) fv0;
		if (fu0 < iu) {
			iu--;
		}
		if (fv0 < iv) {
			iv--;
		}
		float tu = (fu0 - iu - 0.5f) * k + 0.5f;
		float tv = (fv0 - iv - 0.5f) * k + 0.5f;
		int wu = tu <= 0f ? 0 : tu >= 1f ? 256 : (int) (tu * 256f);
		int wv = tv <= 0f ? 0 : tv >= 1f ? 256 : (int) (tv * 256f);
		if ((wu == 0 || wu == 256) && (wv == 0 || wv == 256)) {
			return this.cell(iu + (wu >> 8), iv + (wv >> 8));
		}
		int top = mix(this.cell(iu, iv), this.cell(iu + 1, iv), wu);
		if (wv == 0) {
			return top;
		}
		int bottom = mix(this.cell(iu, iv + 1), this.cell(iu + 1, iv + 1), wu);
		return mix(top, bottom, wv);
	}

	/** a..b by w/256, all four channels. */
	private static int mix(int a, int b, int w) {
		if (w <= 0 || a == b) {
			return a;
		}
		if (w >= 256) {
			return b;
		}
		int iw = 256 - w;
		int rb = (((a & 0x00FF00FF) * iw + (b & 0x00FF00FF) * w) >>> 8) & 0x00FF00FF;
		int ag = ((((a >>> 8) & 0x00FF00FF) * iw + ((b >>> 8) & 0x00FF00FF) * w)) & 0xFF00FF00;
		return ag | rb;
	}

	private int cell(int x, int z) {
		if (x < 0 || z < 0 || x >= this.size || z >= this.size) {
			return this.panel;
		}
		return this.grid[z * this.size + x];
	}

	private void buildGrid(MapTiles tiles, int bx, int bz, int radius, boolean shade) {
		int r = radius + 3;
		int n = r * 2 + 1;
		if (n != this.size) {
			this.size = n;
			this.grid = new int[n * n];
			this.gh = new short[n * n];
			this.gw = new boolean[n * n];
		}
		this.gx0 = bx - r;
		this.gz0 = bz - r;
		for (int j = 0; j < n; j++) {
			int z = this.gz0 + j;
			MapTiles.Tile t = null;
			int tcx = Integer.MIN_VALUE;
			for (int i = 0; i < n; i++) {
				int x = this.gx0 + i;
				if ((x >> 4) != tcx) {
					tcx = x >> 4;
					t = tiles.get(tcx, z >> 4);
				}
				int idx = j * n + i;
				if (t == null) {
					this.grid[idx] = this.panel;
					this.gh[idx] = MapTiles.UNKNOWN;
					this.gw[idx] = false;
				} else {
					int ti = (z & 15) * 16 + (x & 15);
					this.grid[idx] = t.color[ti] == 0 ? this.panel : t.color[ti];
					this.gh[idx] = t.height[ti];
					this.gw[idx] = t.water[ti];
				}
			}
		}
		if (!shade) {
			return;
		}
		// light from the north-west: slopes facing it brighten, the far side darkens
		for (int j = n - 1; j >= 0; j--) {
			for (int i = n - 1; i >= 0; i--) {
				int idx = j * n + i;
				int c = this.grid[idx];
				short h = this.gh[idx];
				if (h == MapTiles.UNKNOWN || this.gw[idx]) {
					continue;
				}
				short hw = i > 0 ? this.gh[idx - 1] : h, hn = j > 0 ? this.gh[idx - n] : h;
				if (hw == MapTiles.UNKNOWN) {
					hw = h;
				}
				if (hn == MapTiles.UNKNOWN) {
					hn = h;
				}
				int diff = (h - hw) + (h - hn);
				if (diff == 0) {
					continue;
				}
				float f = 1f + Math.clamp(diff, -4, 4) * 0.075f;
				this.grid[idx] = scale(c, f);
			}
		}
	}

	private static int scale(int c, float f) {
		int r = Math.min(255, Math.round(((c >> 16) & 0xFF) * f));
		int g = Math.min(255, Math.round(((c >> 8) & 0xFF) * f));
		int b = Math.min(255, Math.round((c & 0xFF) * f));
		return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
	}
}
