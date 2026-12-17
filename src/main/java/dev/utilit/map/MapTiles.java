package dev.utilit.map;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * Per-chunk map tiles (colour + height per column), filled nearest-first and refreshed on a
 * rolling schedule from the client tick. Tiles of chunks that unload are kept for the session.
 */
public final class MapTiles {
	public static final int SURFACE = Integer.MIN_VALUE;
	public static final short UNKNOWN = Short.MIN_VALUE;

	public static final class Tile {
		public final int[] color = new int[256];
		public final short[] height = new short[256];
		public final boolean[] water = new boolean[256];
		int mode;
	}

	private final Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
	private final Palette palette = new Palette();
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private ClientLevel level;
	private int px;
	private int pz;
	private boolean ceiling;
	private int mode = SURFACE;
	private int ticks;
	private int roll;
	/** Bumped whenever any tile changes. */
	public int version;

	public static long key(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	public Tile get(int cx, int cz) {
		return this.tiles.get(key(cx, cz));
	}

	public void tick(Minecraft mc, int radiusBlocks, boolean caves) {
		ClientLevel lvl = mc.level;
		LocalPlayer p = mc.player;
		if (this.palette.reloaded(mc) || lvl != this.level) {
			this.tiles.clear();
			this.level = lvl;
			this.version++;
		}
		this.mode = this.pickMode(lvl, p, caves);
		this.px = p.getBlockX();
		this.pz = p.getBlockZ();
		this.ceiling = lvl.dimensionType().hasCeiling();
		if (this.mode != SURFACE && !this.ceiling) {
			this.reach(p.getBlockY() + 1);
		}
		int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4;
		int cr = ((radiusBlocks + 2) >> 4) + 1;

		// missing or out-of-date tiles, nearest first
		int budget = 12;
		for (int ring = 0; ring <= cr && budget > 0; ring++) {
			for (int i = -ring; i <= ring && budget > 0; i++) {
				budget -= this.ensure(pcx + i, pcz - ring);
				if (ring > 0) {
					budget -= this.ensure(pcx + i, pcz + ring);
				}
				if (i > -ring && i < ring) {
					budget -= this.ensure(pcx - ring, pcz + i);
					budget -= this.ensure(pcx + ring, pcz + i);
				}
			}
		}

		// the chunks right around the player change most
		if (++this.ticks % 10 == 0) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dx = -1; dx <= 1; dx++) {
					this.refresh(pcx + dx, pcz + dz);
				}
			}
		}

		// everything else on a slow rotation
		int side = cr * 2 + 1;
		for (int k = 0; k < 4; k++) {
			this.roll = (this.roll + 1) % (side * side);
			this.refresh(pcx + this.roll % side - cr, pcz + this.roll / side - cr);
		}

		if (this.ticks % 200 == 0) {
			int keep = cr + 32;
			this.tiles.long2ObjectEntrySet().removeIf(e -> {
				int cx = (int) (e.getLongKey() >> 32), cz = (int) e.getLongKey();
				return Math.abs(cx - pcx) > keep || Math.abs(cz - pcz) > keep;
			});
		}
	}

	private int pickMode(ClientLevel lvl, LocalPlayer p, boolean caves) {
		int feet = p.getBlockY();
		if (lvl.dimensionType().hasCeiling()) {
			return feet + 1;
		}
		if (!caves) {
			return SURFACE;
		}
		int surface = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
		int need = this.mode == SURFACE ? 8 : 5;
		return surface - feet > need ? feet + 1 : SURFACE;
	}

	/** Builds the tile if it is missing or made for another mode. Returns 1 if it did work. */
	private int ensure(int cx, int cz) {
		Tile t = this.tiles.get(key(cx, cz));
		if ((t != null && t.mode == this.mode) || !this.level.hasChunk(cx, cz)) {
			return 0;
		}
		this.build(cx, cz, t);
		return 1;
	}

	private void refresh(int cx, int cz) {
		Tile t = this.tiles.get(key(cx, cz));
		if (t != null && this.level.hasChunk(cx, cz)) {
			this.build(cx, cz, t);
		}
	}

	private final Tile scratch = new Tile();

	private void build(int cx, int cz, Tile old) {
		Tile t = this.scratch;
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int i = lz * 16 + lx;
				int x = (cx << 4) + lx, z = (cz << 4) + lz;
				t.color[i] = 0;
				t.height[i] = UNKNOWN;
				t.water[i] = false;
				if (this.mode == SURFACE) {
					this.column(t, i, x, this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z, 64);
				} else {
					this.cave(t, i, x, this.mode, z);
				}
			}
		}
		if (old != null && old.mode == this.mode && java.util.Arrays.equals(old.color, t.color) && java.util.Arrays.equals(old.height, t.height)) {
			return;
		}
		if (old == null) {
			old = new Tile();
			this.tiles.put(key(cx, cz), old);
		}
		old.mode = this.mode;
		System.arraycopy(t.color, 0, old.color, 0, 256);
		System.arraycopy(t.height, 0, old.height, 0, 256);
		System.arraycopy(t.water, 0, old.water, 0, 256);
		this.version++;
	}

	private boolean blocks(BlockState s) {
		return s.is(BlockTags.LEAVES) || s.getBlock() instanceof SnowLayerBlock || !s.getCollisionShape(this.level, this.pos).isEmpty();
	}

	private static final int ROCK = 0xFF3A3A42;
	private static final int NEAR = 16;
	private static final int SIDE = NEAR * 2 + 1;
	private final boolean[] reached = new boolean[SIDE * SIDE];
	private final int[] queue = new int[SIDE * SIDE];

	/** Open cells at head height connected to the player, within NEAR blocks. */
	private void reach(int y) {
		java.util.Arrays.fill(this.reached, false);
		int head = 0, tail = 0;
		int start = NEAR * SIDE + NEAR;
		this.reached[start] = true;
		this.queue[tail++] = start;
		while (head < tail) {
			int c = this.queue[head++];
			int cx = c % SIDE, cz = c / SIDE;
			for (int d = 0; d < 4; d++) {
				int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0);
				if (nx < 0 || nz < 0 || nx >= SIDE || nz >= SIDE) {
					continue;
				}
				int n = nz * SIDE + nx;
				int dx = nx - NEAR, dz = nz - NEAR;
				if (this.reached[n] || dx * dx + dz * dz > NEAR * NEAR) {
					continue;
				}
				BlockState s = this.level.getBlockState(this.pos.set(this.px + dx, y, this.pz + dz));
				if (s.isAir() || !s.getFluidState().isEmpty() || !this.blocks(s)) {
					this.reached[n] = true;
					this.queue[tail++] = n;
				}
			}
		}
	}

	/**
	 * Cross-section at head height. Rock is one flat colour (nothing behind walls shows), and
	 * underground in the overworld open space only shows near the player or where it is lit.
	 */
	private void cave(Tile t, int i, int x, int y, int z) {
		BlockState s = this.level.getBlockState(this.pos.set(x, y, z));
		boolean open = !s.getFluidState().isEmpty() || s.isAir() || !this.blocks(s);
		if (open && !this.ceiling) {
			int dx = x - this.px + NEAR, dz = z - this.pz + NEAR;
			boolean near = dx >= 0 && dz >= 0 && dx < SIDE && dz < SIDE && this.reached[dz * SIDE + dx];
			open = near || this.level.getRawBrightness(this.pos.set(x, y, z), 0) > 0;
		}
		if (!open) {
			t.color[i] = ROCK;
			t.height[i] = (short) (y + 1);
			return;
		}
		this.column(t, i, x, y, z, 40);
	}

	/** Walks down from y to the first block that stops it; plants and the like on top tint it. */
	private void column(Tile t, int i, int x, int y, int z, int steps) {
		ClientLevel lvl = this.level;
		int min = lvl.getMinY();
		int deco = 0;
		for (int k = 0; k < steps && y >= min; k++, y--) {
			BlockState s = lvl.getBlockState(this.pos.set(x, y, z));
			FluidState f = s.getFluidState();
			if (!f.isEmpty()) {
				int fc = this.palette.fluid(lvl, f, this.pos);
				t.height[i] = (short) y;
				if (!f.is(FluidTags.WATER)) {
					t.color[i] = fc;
					return;
				}
				int depth = 0, floor = 0;
				for (int fy = y - 1; fy >= min && depth < 24; fy--) {
					depth++;
					BlockState b = lvl.getBlockState(this.pos.set(x, fy, z));
					if (b.getFluidState().isEmpty()) {
						floor = this.palette.block(lvl, b, this.pos);
						break;
					}
				}
				float a = Math.clamp(0.5f + depth * 0.045f, 0.5f, 0.92f);
				t.color[i] = floor == 0 ? fc : lerp(floor, fc, a);
				t.water[i] = true;
				return;
			}
			int c = this.palette.block(lvl, s, this.pos);
			if (c == 0) {
				continue;
			}
			if (this.blocks(s)) {
				t.color[i] = deco != 0 ? lerp(c, deco, 0.5f) : c;
				t.height[i] = (short) y;
				return;
			}
			if (deco == 0) {
				deco = c;
			}
		}
	}

	static int lerp(int a, int b, float t) {
		int r = (int) (((a >> 16) & 0xFF) + ((((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t));
		int g = (int) (((a >> 8) & 0xFF) + ((((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t));
		int bl = (int) ((a & 0xFF) + (((b & 0xFF) - (a & 0xFF)) * t));
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}
}
