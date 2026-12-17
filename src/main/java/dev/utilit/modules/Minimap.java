package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.map.Canvas;
import dev.utilit.map.MapTexture;
import dev.utilit.map.MapTiles;
import dev.utilit.map.MapView;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.NumberSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

/**
 * Terrain map in the top-left, coloured from the real block textures with slope shading and
 * see-through shallow water. Drawn on the CPU at screen resolution into one texture, so edges,
 * rotation and markers stay crisp. Cave layer when underground and in the Nether.
 */
public final class Minimap extends Module {
	private static final int PLAYER = 0xFFFF4D5E, HOSTILE = 0xFFFFA23D, PASSIVE = 0xFF4DFF88, ITEM = 0xFF4DC3FF;
	private static final int RIM = 0xB0000000;

	private final NumberSetting size = this.add(new NumberSetting("Size", 112, 64, 200, 4));
	private final NumberSetting range = this.add(new NumberSetting("Range", 48, 16, 128, 8));
	private final HudElement element = this.element(HudElement.LEFT_COLUMN, () -> new float[] {this.size.floatValue(), this.size.floatValue()});
	private final BoolSetting rotate;
	private final BoolSetting shading;
	private final BoolSetting square;
	private final BoolSetting caves;
	private final BoolSetting players = this.chip("Players", true);
	private final BoolSetting hostile = this.chip("Hostile", true);
	private final BoolSetting passive = this.chip("Passive", false);
	private final BoolSetting items = this.chip("Items", false);
	private final BoolSetting waypoints = this.chip("Waypoints", true);

	private final MapTiles tiles = new MapTiles();
	private final MapView view = new MapView();
	private final Canvas frame = new Canvas();
	private final MapTexture texture = new MapTexture("minimap");

	private record Head(AbstractClientPlayer player, float x, float y, float alpha) {}

	public Minimap() {
		super("Minimap", true);
		this.card();
		this.rotate = this.chip("Rotate", true);
		this.shading = this.chip("Shading", true);
		this.square = this.chip("Square", false);
		this.caves = this.chip("Caves", true);
		this.chips(new Chip(this.rotate, 0), new Chip(this.shading, 0), new Chip(this.square, 0), new Chip(this.caves, 0));
		this.card();
		this.chips(new Chip(this.players, PLAYER), new Chip(this.hostile, HOSTILE), new Chip(this.passive, PASSIVE),
			new Chip(this.items, ITEM), new Chip(this.waypoints, 0));
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player != null && mc.level != null) {
			this.tiles.tick(mc, this.range.intValue(), this.caves.on());
		}
	}

	@Override
	protected void onDisable() {
		this.texture.close();
	}

	@Override
	public void hud(HudContext ctx) {
		LocalPlayer p = ctx.mc.player;
		int gs = Math.max(1, ctx.mc.getWindow().getGuiScale());
		float d = this.size.floatValue();
		float[] at = this.element.place(ctx, d, d);
		float x0 = Math.round(at[0] * gs) / (float) gs;
		float y0 = Math.round(at[1] * gs) / (float) gs;

		int px = Math.round(d * gs);
		float s = px / d;
		float shadow = Draw.SHADOW_STROKE * s, stroke = Draw.STROKE * s;
		float blocks = this.range.floatValue();
		float bpp = blocks / (px / 2f - shadow / 2f);
		Vec3 me = p.getPosition(ctx.partialTick);
		float yaw = p.getViewYRot(ctx.partialTick);
		float rot = this.rotate.on() ? -(yaw + 180f) * Mth.DEG_TO_RAD : 0f;
		float sin = Mth.sin(rot), cos = Mth.cos(rot);
		int accent = Modules.THEME.accent();

		this.view.prepare(this.tiles, me.x, me.z, rot, px, bpp, this.range.intValue(), this.shading.on(), this.square.on(), stroke,
			shadow, accent, Draw.PANEL, Draw.SHADOW);
		Canvas f = this.frame;
		f.resize(px, px);
		f.copyFrom(this.view.base.px);
		float c = px / 2f;
		float inner = -shadow / 2f;

		// entities
		List<Head> heads = new ArrayList<>();
		for (Entity e : ctx.mc.level.entitiesForRendering()) {
			int color = this.entityColor(e, p);
			if (color == 0) {
				continue;
			}
			Vec3 ep = e.getPosition(ctx.partialTick);
			double dx = (ep.x - me.x) / bpp, dz = (ep.z - me.z) / bpp;
			float sx = (float) (dx * cos - dz * sin), sy = (float) (dx * sin + dz * cos);
			float r = (e instanceof ItemEntity ? 0.9f : 1.2f) * s;
			if (this.view.sdf(sx, sy) > inner - r - s) {
				continue;
			}
			float a = Math.abs(ep.y - me.y) > 12 ? 0.45f : 1f;
			if (e instanceof AbstractClientPlayer pl) {
				heads.add(new Head(pl, x0 + (c + sx) / s, y0 + (c + sy) / s, a));
				continue;
			}
			f.disc(c + sx, c + sy, r + 0.6f * s, Draw.alpha(RIM, a));
			f.disc(c + sx, c + sy, r, Draw.alpha(color, a));
		}

		// waypoints, pinned to the rim when out of range
		if (this.waypoints.on() && Modules.WAYPOINTS.enabled()) {
			for (Waypoints.Shown w : Modules.WAYPOINTS.onMap(p, ctx.partialTick)) {
				double dx = (w.pos().x - me.x) / bpp, dz = (w.pos().z - me.z) / bpp;
				float sx = (float) (dx * cos - dz * sin), sy = (float) (dx * sin + dz * cos);
				float r = 3.4f * s;
				float alpha = w.linked() ? 0.6f : 1f;
				float limit = inner - r * 0.6f;
				if (this.view.sdf(sx, sy) > limit) {
					float t = this.toRim(sx, sy, limit);
					sx *= t;
					sy *= t;
					alpha *= 0.75f;
				}
				float[] dia = {c + sx, c + sy - r, c + sx + r * 0.8f, c + sy, c + sx, c + sy + r, c + sx - r * 0.8f, c + sy};
				f.convex(dia, 0.9f * s, Draw.alpha(RIM, alpha));
				f.convex(dia, 0f, Draw.alpha(w.point().color, alpha));
			}
		}

		// north
		float nr = 4.6f * s;
		float t = this.toRim(sin * 1000f, -cos * 1000f, shadow / 2f - nr - 0.9f * s);
		float nx = sin * 1000f * t, ny = -cos * 1000f * t;
		f.disc(c + nx, c + ny, nr + 0.8f * s, RIM);
		f.disc(c + nx, c + ny, nr, 0xF0141419);
		f.ring(c + nx, c + ny, nr - 0.2f * s, stroke * 0.8f, accent);
		float lx = c + nx, ly = c + ny, lw = 1.7f * s, lh = 2.2f * s, st = 0.95f * s;
		f.convex(new float[] {lx - lw, ly - lh, lx - lw + st, ly - lh, lx - lw + st, ly + lh, lx - lw, ly + lh}, 0f, 0xFFFFFFFF);
		f.convex(new float[] {lx + lw - st, ly - lh, lx + lw, ly - lh, lx + lw, ly + lh, lx + lw - st, ly + lh}, 0f, 0xFFFFFFFF);
		f.convex(new float[] {lx - lw, ly - lh, lx - lw + st * 1.2f, ly - lh, lx + lw, ly + lh, lx + lw - st * 1.2f, ly + lh}, 0f, 0xFFFFFFFF);

		// you
		float ar = this.rotate.on() ? 0f : (yaw + 180f) * Mth.DEG_TO_RAD;
		float as = Mth.sin(ar), ac = Mth.cos(ar);
		float[] arrow = {0, -5.2f, 3.8f, 4f, 0, 1.7f, -3.8f, 4f};
		for (int i = 0; i < 4; i++) {
			float vx = arrow[2 * i] * s, vy = arrow[2 * i + 1] * s;
			arrow[2 * i] = c + vx * ac - vy * as;
			arrow[2 * i + 1] = c + vx * as + vy * ac;
		}
		float[] right = {arrow[0], arrow[1], arrow[2], arrow[3], arrow[4], arrow[5]};
		float[] left = {arrow[0], arrow[1], arrow[4], arrow[5], arrow[6], arrow[7]};
		f.convex(right, 1f * s, 0xC0000000);
		f.convex(left, 1f * s, 0xC0000000);
		f.convex(right, 0f, 0xFFFFFFFF);
		f.convex(left, 0f, 0xFFFFFFFF);

		this.texture.upload(f);
		Matrix3x2fStack pose = ctx.g.pose();
		pose.pushMatrix();
		pose.translate(x0, y0);
		pose.scale(1f / s, 1f / s);
		ctx.g.blit(GuiPipeline.TEXTURED, this.texture.id, 0, 0, 0f, 0f, px, px, px, px);
		pose.popMatrix();

		for (Head h : heads) {
			pose.pushMatrix();
			pose.translate(h.x - 3.5f, h.y - 3.5f);
			Draw.rect(ctx.g, -0.8f, -0.8f, 7.8f, 7.8f, Draw.alpha(RIM, h.alpha));
			pose.scale(7f / 8f, 7f / 8f);
			PlayerFaceExtractor.extractRenderState(ctx.g, h.player.getSkin(), 0, 0, 8, Draw.alpha(0xFFFFFFFF, h.alpha));
			pose.popMatrix();
		}
	}

	/** Scale factor that moves a point along its direction from the centre onto sdf == target. */
	private float toRim(float x, float y, float target) {
		float lo = 0f, hi = 1f;
		if (this.view.sdf(x, y) <= target) {
			return 1f;
		}
		for (int i = 0; i < 16; i++) {
			float mid = (lo + hi) / 2f;
			if (this.view.sdf(x * mid, y * mid) > target) {
				hi = mid;
			} else {
				lo = mid;
			}
		}
		return lo;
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
}
