package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.setting.BoolSetting;
import java.util.List;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Basic HUD pills: position, facing, biome, FPS, ping and nearest waypoint, each switched and placed on its own. */
public final class GeneralHud extends Module {
	private static final String[] FACING = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
	private static final String[] AXIS = {"+Z", "-X +Z", "-X", "-X -Z", "-Z", "+X -Z", "+X", "+X +Z"};
	private static final int GAP = 3, DOT = 12, PILL_H = 11;
	private final BoolSetting coords = this.chip("Coordinates", true);
	private final BoolSetting other = this.chip("Nether", true);
	private final BoolSetting facing = this.chip("Facing", true);
	private final BoolSetting axis = this.chip("Axis", false);
	private final BoolSetting biome = this.chip("Biome", true);
	private final BoolSetting fps = this.chip("FPS", true);
	private final BoolSetting ping = this.chip("Ping", false);
	private final BoolSetting waypoint = this.chip("Waypoint", true);
	private final HudElement coordsEl, facingEl, biomeEl, fpsEl, pingEl, waypointEl;

	public GeneralHud() {
		super("General");
		this.chips(new Chip(this.coords, 0), new Chip(this.facing, 0), new Chip(this.biome, 0), new Chip(this.fps, 0),
			new Chip(this.ping, 0), new Chip(this.waypoint, 0));
		this.card();
		this.chips(new Chip(this.other, 0xFFFF6B4D), new Chip(this.axis, 0));

		HudElement.Auto column = HudElement.leftColumn(GAP);
		this.coordsEl = this.pill("Coordinates", this.coords, column, 70).card(row(new Chip(this.other, 0xFFFF6B4D)));
		this.facingEl = this.pill("Facing", this.facing, column, 30).card(row(new Chip(this.axis, 0)));
		this.biomeEl = this.pill("Biome", this.biome, column, 50);
		this.fpsEl = this.pill("FPS", this.fps, column, 40);
		this.pingEl = this.pill("Ping", this.ping, column, 36);
		this.waypointEl = this.pill("Waypoint", this.waypoint, column, 60);
	}

	private HudElement pill(String name, BoolSetting toggle, HudElement.Auto auto, float width) {
		return this.element(name, toggle, auto, () -> new float[] {width, PILL_H});
	}

	private static Chips row(Chip... chips) {
		return new Chips(List.of(chips));
	}

	@Override
	public void hud(HudContext ctx) {
		LocalPlayer p = ctx.mc.player;
		BlockPos pos = p.blockPosition();

		if (this.coords.on()) {
			String alt = "";
			if (this.other.on()) {
				if (p.level().dimension() == Level.OVERWORLD) {
					alt = (pos.getX() >> 3) + " " + (pos.getZ() >> 3);
				} else if (p.level().dimension() == Level.NETHER) {
					alt = (pos.getX() * 8) + " " + (pos.getZ() * 8);
				}
			}
			draw(ctx, this.coordsEl, pos.getX() + " " + pos.getY() + " " + pos.getZ(), alt, 0);
		}
		if (this.facing.on()) {
			int i = Math.floorMod(Math.round(Mth.wrapDegrees(p.getYRot()) / 45f), 8);
			draw(ctx, this.facingEl, FACING[i], this.axis.on() ? AXIS[i] : "", 0);
		}
		if (this.biome.on()) {
			draw(ctx, this.biomeEl, biomeName(p), "", 0);
		}
		if (this.fps.on()) {
			draw(ctx, this.fpsEl, String.valueOf(ctx.mc.getFps()), "fps", 0);
		}
		if (this.ping.on() && ctx.mc.getConnection() != null) {
			PlayerInfo info = ctx.mc.getConnection().getPlayerInfo(p.getUUID());
			if (info != null) {
				draw(ctx, this.pingEl, String.valueOf(info.getLatency()), "ms", 0);
			}
		}
		if (this.waypoint.on() && Modules.WAYPOINTS.enabled()) {
			Waypoints.Shown near = Modules.WAYPOINTS.nearest(p);
			if (near != null) {
				draw(ctx, this.waypointEl, near.point().name, Math.round(near.distance()) + "m", near.point().color);
			}
		}
	}

	/** One pill as its own element; a non-zero colour puts a waypoint badge in front of it. */
	private static void draw(HudContext ctx, HudElement el, String label, String value, int dot) {
		if (label.isEmpty() && value.isEmpty()) {
			return;
		}
		float h = ctx.font.lineHeight + 2;
		float w = Draw.pillWidth(ctx.font, label, value) + (dot != 0 ? DOT : 0);
		float[] at = el.place(ctx, w, h);
		float x = at[0], bottom = at[1] + h;
		if (dot != 0) {
			Draw.badge(ctx.g, ctx.font, x + 5, at[1] + h / 2f, Draw.initial(label), dot, 1f);
			x += DOT;
		}
		Draw.pillLeft(ctx.g, ctx.font, x, bottom, label, value, 1f);
	}

	private static String biomeName(LocalPlayer p) {
		return p.level().getBiome(p.blockPosition()).unwrapKey()
			.map(k -> {
				String path = k.identifier().getPath().replace('_', ' ');
				return Character.toUpperCase(path.charAt(0)) + path.substring(1);
			})
			.orElse("");
	}
}
