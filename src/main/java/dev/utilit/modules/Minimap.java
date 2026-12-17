package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudLayer;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

/**
 * Round terrain map in the top-left, coloured like vanilla maps with height shading. Rotates with
 * the view by default. Shows waypoints and, per type, nearby entities.
 */
public final class Minimap extends Module {
	private static final int PLAYER = 0xFFFF4D5E, HOSTILE = 0xFFFFA23D, PASSIVE = 0xFF4DFF88, ITEM = 0xFF4DC3FF;

	private final NumberSetting size = this.add(new NumberSetting("Size", 96, 60, 160, 2));
	private final NumberSetting range = this.add(new NumberSetting("Range", 40, 16, 64, 4));
	private final BoolSetting rotate;
	private final BoolSetting shading;
	private final BoolSetting players = this.chip("Players", true);
	private final BoolSetting hostile = this.chip("Hostile", true);
	private final BoolSetting passive = this.chip("Passive", false);
	private final BoolSetting items = this.chip("Items", false);
	private final BoolSetting waypoints = this.chip("Waypoints", true);

	private final MapCache cache = new MapCache();
	private int ticks;

	public Minimap() {
		super("Minimap", true);
		this.card();
		this.rotate = this.chip("Rotate", true);
		this.shading = this.chip("Shading", true);
		this.chips(new Chip(this.rotate, 0), new Chip(this.shading, 0));
		this.card();
		this.chips(new Chip(this.players, PLAYER), new Chip(this.hostile, HOSTILE), new Chip(this.passive, PASSIVE),
			new Chip(this.items, ITEM), new Chip(this.waypoints, 0));
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		BlockPos b = mc.player.blockPosition();
		int r = this.range.intValue() + 2;
		boolean moved = b.getX() != this.cache.centerX || b.getZ() != this.cache.centerZ || r != this.cache.radius
			|| mc.level != this.cache.level || this.shading.on() != this.cache.shaded;
		if (moved || ++this.ticks >= 20) {
			this.ticks = 0;
			this.cache.build(mc.level, mc.player, r, this.shading.on());
		}
	}

	@Override
	public void hud(HudContext ctx) {
		LocalPlayer p = ctx.mc.player;
		if (this.cache.colors == null) {
			return;
		}
		float r = this.size.floatValue() / 2f;
		float cx = HudLayer.MARGIN + r + 1.5f;
		float cy = ctx.leftColumnY + r + 1.5f;
		ctx.leftColumnY = cy + r + 1.5f + 5;
		float blocks = this.range.floatValue();
		float cell = r / blocks;
		Vec3 me = p.getPosition(ctx.partialTick);
		float yaw = p.getViewYRot(ctx.partialTick);
		float rot = this.rotate.on() ? -(yaw + 180f) * Mth.DEG_TO_RAD : 0f;
		float sin = Mth.sin(rot), cos = Mth.cos(rot);
		int accent = Modules.THEME.accent();

		Draw.circle(ctx.g, cx, cy, r, Draw.PANEL);
		this.terrain(ctx, cx, cy, rot, cell, blocks, me);

		// north
		float nx = -(-1) * sin, ny = -1 * cos;
		Draw.dot(ctx.g, cx + nx * (r - 5), cy + ny * (r - 5), 1.8f, accent);

		// entities
		for (Entity e : ctx.mc.level.entitiesForRendering()) {
			int color = this.entityColor(e, p);
			if (color == 0) {
				continue;
			}
			Vec3 ep = e.getPosition(ctx.partialTick);
			float a = Math.abs(ep.y - me.y) > 12 ? 0.45f : 1f;
			this.mark(ctx, cx, cy, r, cell, sin, cos, ep.x - me.x, ep.z - me.z, false, e instanceof Player ? 2.2f : 1.5f, Draw.alpha(color, a));
		}

		if (this.waypoints.on() && Modules.WAYPOINTS.enabled()) {
			for (Waypoints.Shown s : Modules.WAYPOINTS.shown(p, ctx.partialTick)) {
				this.mark(ctx, cx, cy, r, cell, sin, cos, s.pos().x - me.x, s.pos().z - me.z, true, 3.5f,
					Draw.alpha(s.point().color, s.linked() ? 0.6f : 1f));
			}
		}

		Draw.strokeRing(ctx.g, cx, cy, r, accent);

		// you
		float ar = this.rotate.on() ? 0f : (yaw + 180f) * Mth.DEG_TO_RAD;
		float as = Mth.sin(ar), ac = Mth.cos(ar);
		float[][] arrow = {{0, -4.5f}, {3.2f, 3.5f}, {-3.2f, 3.5f}};
		for (float[] v : arrow) {
			float x = v[0] * ac - v[1] * as, y = v[0] * as + v[1] * ac;
			v[0] = cx + x;
			v[1] = cy + y;
		}
		Draw.fillPolygon(ctx.g, arrow, 0xFFFFFFFF);
		for (int i = 0; i < 3; i++) {
			float[] a = arrow[i], b = arrow[(i + 1) % 3];
			Draw.line(ctx.g, a[0], a[1], b[0], b[1], 1f, Draw.SHADOW);
		}
	}

	private int entityColor(Entity e, LocalPlayer self) {
		if (e == self || !e.isAlive() || e.isInvisible()) {
			return 0;
		}
		if (e instanceof Player) {
			return this.players.on() ? PLAYER : 0;
		}
		if (e instanceof Enemy) {
			return this.hostile.on() ? HOSTILE : 0;
		}
		if (e instanceof LivingEntity) {
			return this.passive.on() ? PASSIVE : 0;
		}
		if (e instanceof ItemEntity) {
			return this.items.on() ? ITEM : 0;
		}
		return 0;
	}

	/** Draws a dot (or waypoint diamond) at a world offset; clamps to the rim when outside. */
	private void mark(HudContext ctx, float cx, float cy, float r, float cell, float sin, float cos, double dx, double dz,
			boolean diamond, float size, int color) {
		float x = (float) (dx * cos - dz * sin) * cell;
		float y = (float) (dx * sin + dz * cos) * cell;
		float len = (float) Math.sqrt(x * x + y * y);
		float max = r - 4;
		if (len > max) {
			if (!diamond) {
				return;
			}
			x *= max / len;
			y *= max / len;
			color = Draw.alpha(color, 0.6f);
		}
		if (diamond) {
			Draw.diamond(ctx.g, cx + x, cy + y, size, color);
		} else {
			Draw.dot(ctx.g, cx + x, cy + y, size, color);
		}
	}

	/** Terrain cells, clipped to the disc, with same-colour runs merged into one quad. */
	private void terrain(HudContext ctx, float cx, float cy, float rot, float cell, float blocks, Vec3 me) {
		MapCache c = this.cache;
		Matrix3x2fStack pose = ctx.g.pose();
		pose.pushMatrix();
		pose.translate(cx, cy);
		pose.rotate(rot);
		pose.scale(cell, cell);
		float ox = (float) (me.x - c.centerX), oz = (float) (me.z - c.centerZ);
		pose.translate(-ox, -oz);
		int n = c.radius * 2 + 1;
		for (int j = (int) Math.floor(oz - blocks); j <= (int) Math.ceil(oz + blocks); j++) {
			float dy = j + 0.5f - oz;
			if (Math.abs(dy) >= blocks || j < -c.radius || j > c.radius) {
				continue;
			}
			float half = (float) Math.sqrt(blocks * blocks - dy * dy);
			float xl = Math.max(ox - half, -c.radius), xr = Math.min(ox + half, c.radius + 1);
			int i0 = (int) Math.ceil(xl), i1 = (int) Math.floor(xr);
			int row = (j + c.radius) * n + c.radius;
			if (i0 - 1 >= -c.radius) {
				Draw.rect(ctx.g, xl, j, i0, j + 1, c.colors[row + i0 - 1]);
			}
			if (i1 <= c.radius) {
				Draw.rect(ctx.g, i1, j, xr, j + 1, c.colors[row + i1]);
			}
			int runStart = i0;
			int runColor = i0 < i1 ? c.colors[row + i0] : 0;
			for (int i = i0 + 1; i <= i1; i++) {
				int col = i < i1 ? c.colors[row + i] : 1;
				if (col != runColor) {
					if ((runColor >>> 24) != 0) {
						ctx.g.fill(runStart, j, i, j + 1, runColor);
					}
					runStart = i;
					runColor = col;
				}
			}
		}
		pose.popMatrix();
	}

	/** Top-down block colours around a centre column, rebuilt from the tick thread. */
	static final class MapCache {
		int[] colors;
		int centerX;
		int centerZ;
		int radius;
		boolean shaded;
		ClientLevel level;

		void build(ClientLevel level, LocalPlayer p, int radius, boolean shade) {
			int cxz = p.getBlockX(), czz = p.getBlockZ();
			int n = radius * 2 + 1;
			int[] col = new int[n * n];
			int[] height = new int[n * n];
			boolean ceiling = level.dimensionType().hasCeiling();
			int startY = p.getBlockY() + 1;
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			for (int j = 0; j < n; j++) {
				int z = czz - radius + j;
				for (int i = 0; i < n; i++) {
					int x = cxz - radius + i;
					int idx = j * n + i;
					if (!level.hasChunk(x >> 4, z >> 4)) {
						height[idx] = Integer.MIN_VALUE;
						continue;
					}
					int y = ceiling ? floorBelow(level, pos, x, startY, z) : level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
					height[idx] = y;
					col[idx] = surface(level, pos, x, y, z, j > 0 ? height[idx - n] : y, shade);
				}
			}
			this.colors = col;
			this.centerX = cxz;
			this.centerZ = czz;
			this.radius = radius;
			this.shaded = shade;
			this.level = level;
		}

		private static int floorBelow(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int startY, int z) {
			int min = level.getMinY();
			for (int y = startY; y > startY - 48 && y > min; y--) {
				if (!level.getBlockState(pos.set(x, y, z)).isAir() && level.getBlockState(pos.set(x, y + 1, z)).isAir()) {
					return y;
				}
			}
			return Integer.MIN_VALUE;
		}

		private static int surface(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z, int northY, boolean shade) {
			if (y == Integer.MIN_VALUE || y < level.getMinY()) {
				return 0;
			}
			for (int k = 0; k < 6; k++, y--) {
				BlockState state = level.getBlockState(pos.set(x, y, z));
				FluidState fluid = state.getFluidState();
				if (!fluid.isEmpty()) {
					int depth = 1;
					while (depth < 12 && !level.getBlockState(pos.set(x, y - depth, z)).getFluidState().isEmpty()) {
						depth++;
					}
					MapColor mc = fluid.createLegacyBlock().getMapColor(level, pos.set(x, y, z));
					MapColor.Brightness b = depth < 3 ? MapColor.Brightness.HIGH : depth < 7 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
					return argb(mc, shade ? b : MapColor.Brightness.NORMAL);
				}
				MapColor mc = state.getMapColor(level, pos);
				if (mc != MapColor.NONE) {
					MapColor.Brightness b = !shade || northY == Integer.MIN_VALUE || northY == y ? MapColor.Brightness.NORMAL
						: y > northY ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
					return argb(mc, b);
				}
			}
			return 0;
		}

		private static int argb(MapColor mc, MapColor.Brightness b) {
			return 0xFF000000 | (mc.calculateARGBColor(b) & 0xFFFFFF);
		}
	}
}
