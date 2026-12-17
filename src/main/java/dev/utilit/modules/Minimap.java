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
 * Square terrain map in the top-left, coloured from the real block textures with slope shading and
 * see-through shallow water. Drawn on the CPU at screen resolution into one texture, so edges,
 * rotation and markers stay crisp. Cave layer when underground and in the Nether.
 */
public final class Minimap extends Module {
	private static final int PLAYER = 0xFFFF4D5E, HOSTILE = 0xFFFFA23D, PASSIVE = 0xFF4DFF88, ITEM = 0xFF4DC3FF;
	private static final int OUTLINE = 0xD0000000, FRAME = 0xF20C0C10;
	/** Frame width and corner radius, in GUI units. */
	private static final float BORDER = 1.25f, CORNER = 2.5f;

	private final NumberSetting size = this.add(new NumberSetting("Size", 112, 64, 200, 4));
	private final NumberSetting range = this.add(new NumberSetting("Range", 48, 16, 128, 8));
	private final HudElement element = this.element(HudElement.LEFT_COLUMN, () -> new float[] {this.size.floatValue(), this.size.floatValue()});
	private final BoolSetting rotate;
	private final BoolSetting shading;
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

	private record Label(String text, float x, float y, int color) {}

	public Minimap() {
		super("Minimap", true);
		this.card();
		this.rotate = this.chip("Rotate", true);
		this.shading = this.chip("Shading", true);
		this.caves = this.chip("Caves", true);
		this.chips(new Chip(this.rotate, 0), new Chip(this.shading, 0), new Chip(this.caves, 0));
		this.card();
		this.chips(new Chip(this.players, PLAYER), new Chip(this.hostile, HOSTILE), new Chip(this.passive, PASSIVE),
			new Chip(this.items, ITEM), new Chip(this.waypoints, 0));
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player != null && mc.level != null) {
			this.tiles.tick(mc, this.reach(), this.caves.on());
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
		float border = BORDER * s;
		float blocks = this.range.floatValue();
		float bpp = blocks / (px / 2f - border);
		Vec3 me = p.getPosition(ctx.partialTick);
		float yaw = p.getViewYRot(ctx.partialTick);
		float rot = this.rotate.on() ? -(yaw + 180f) * Mth.DEG_TO_RAD : 0f;
		float sin = Mth.sin(rot), cos = Mth.cos(rot);

		this.view.prepare(this.tiles, me.x, me.z, rot, px, bpp, this.reach(), this.shading.on(), border, CORNER * s, FRAME, Draw.PANEL);
		Canvas f = this.frame;
		f.resize(px, px);
		f.copyFrom(this.view.base.px);
		float c = px / 2f;
		float inner = -border;

		// glyph scale that keeps font pixels on whole screen pixels
		float ts = Math.max(1, Math.round(gs * 0.67f)) / (float) gs;
		float badge = (7f * ts + 2.6f) * s;
		List<Label> labels = new ArrayList<>();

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
			float r = (e instanceof ItemEntity ? 0.8f : 1.1f) * s;
			if (this.view.sdf(sx, sy) > inner - r - s) {
				continue;
			}
			float a = Math.abs(ep.y - me.y) > 12 ? 0.45f : 1f;
			if (e instanceof AbstractClientPlayer pl) {
				heads.add(new Head(pl, x0 + (c + sx) / s, y0 + (c + sy) / s, a));
				continue;
			}
			f.disc(c + sx, c + sy, r + 0.5f * s, Draw.alpha(OUTLINE, a));
			f.disc(c + sx, c + sy, r, Draw.alpha(color, a));
		}

		// waypoints: a badge with the first letter, pinned inside the edge with a pointer when out of range
		if (this.waypoints.on() && Modules.WAYPOINTS.enabled()) {
			float hb = badge / 2f;
			for (Waypoints.Shown w : Modules.WAYPOINTS.onMap(p, ctx.partialTick)) {
				double dx = (w.pos().x - me.x) / bpp, dz = (w.pos().z - me.z) / bpp;
				float sx = (float) (dx * cos - dz * sin), sy = (float) (dx * sin + dz * cos);
				float alpha = w.linked() ? 0.6f : 1f;
				float limit = inner - hb - 2.8f * s;
				boolean pinned = this.view.sdf(sx, sy) > inner - hb - 0.5f * s;
				if (pinned) {
					float len = (float) Math.sqrt(sx * sx + sy * sy);
					float ux = sx / len, uy = sy / len;
					float t = this.toRim(sx, sy, limit);
					sx *= t;
					sy *= t;
					alpha *= 0.85f;
					float bx = c + sx, by = c + sy;
					float tip = hb + 2.4f * s, base = hb + 0.2f * s, wide = 1.9f * s;
					float[] tri = {bx + ux * tip, by + uy * tip, bx + ux * base - uy * wide, by + uy * base + ux * wide,
						bx + ux * base + uy * wide, by + uy * base - ux * wide};
					f.convex(tri, 0.5f * s, Draw.alpha(OUTLINE, alpha));
					f.convex(tri, 0f, Draw.alpha(w.point().color, alpha));
				}
				float bx = c + sx, by = c + sy;
				f.roundRect(bx, by, hb, hb, 1.6f * s, 0.6f * s, Draw.alpha(OUTLINE, alpha));
				f.roundRect(bx, by, hb, hb, 1.6f * s, 0f, Draw.alpha(w.point().color, alpha));
				labels.add(new Label(Draw.initial(w.point().name), x0 + bx / s, y0 + by / s, Draw.alpha(Draw.readableOn(w.point().color), alpha)));
			}
		}

		// north
		float nt = this.toRim(sin * 1000f, -cos * 1000f, inner - badge / 2f - 0.8f * s);
		float nx = c + sin * 1000f * nt, ny = c - cos * 1000f * nt;
		f.roundRect(nx, ny, badge / 2f, badge / 2f, 1.6f * s, 0.6f * s, OUTLINE);
		f.roundRect(nx, ny, badge / 2f, badge / 2f, 1.6f * s, 0f, FRAME);
		labels.add(new Label("N", x0 + nx / s, y0 + ny / s, 0xFFFFFFFF));

		// you
		float ar = this.rotate.on() ? 0f : (yaw + 180f) * Mth.DEG_TO_RAD;
		float as = Mth.sin(ar), ac = Mth.cos(ar);
		float[] arrow = {0, -4.4f, 3.2f, 3.4f, 0, 1.4f, -3.2f, 3.4f};
		for (int i = 0; i < 4; i++) {
			float vx = arrow[2 * i] * s, vy = arrow[2 * i + 1] * s;
			arrow[2 * i] = c + vx * ac - vy * as;
			arrow[2 * i + 1] = c + vx * as + vy * ac;
		}
		float[] right = {arrow[0], arrow[1], arrow[2], arrow[3], arrow[4], arrow[5]};
		float[] left = {arrow[0], arrow[1], arrow[4], arrow[5], arrow[6], arrow[7]};
		f.convex(right, 0.8f * s, OUTLINE);
		f.convex(left, 0.8f * s, OUTLINE);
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
			pose.translate(Math.round((h.x - 3f) * gs) / (float) gs, Math.round((h.y - 3f) * gs) / (float) gs);
			Draw.rect(ctx.g, -0.6f, -0.6f, 6.6f, 6.6f, Draw.alpha(OUTLINE, h.alpha));
			pose.scale(6f / 8f, 6f / 8f);
			PlayerFaceExtractor.extractRenderState(ctx.g, h.player.getSkin(), 0, 0, 8, Draw.alpha(0xFFFFFFFF, h.alpha));
			pose.popMatrix();
		}

		for (Label l : labels) {
			int w = ctx.font.width(l.text) - 1;
			float lx = Math.round((l.x - w * ts / 2f) * gs) / (float) gs;
			float ly = Math.round((l.y - 3.5f * ts) * gs) / (float) gs;
			pose.pushMatrix();
			pose.translate(lx, ly);
			pose.scale(ts, ts);
			ctx.g.text(ctx.font, l.text, 0, 0, l.color, false);
			pose.popMatrix();
		}
	}

	/** Blocks from the centre to the far corner of the square, so rotated corners still have terrain. */
	private int reach() {
		return (int) Math.ceil(this.range.floatValue() * 1.42f);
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
