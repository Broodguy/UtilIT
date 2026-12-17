package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.setting.BoolSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Position, facing, biome, performance and nearest waypoint, as a column of pills. */
public final class InfoHud extends Module {
	private static final String[] FACING = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
	private static final int GAP = 3, DOT = 9;
	private final HudElement element = this.element(HudElement.LEFT_COLUMN, () -> new float[] {64, 3 * 13 - 3});
	private final BoolSetting coords = this.chip("Coordinates", true);
	private final BoolSetting other = this.chip("Nether", true);
	private final BoolSetting facing = this.chip("Facing", true);
	private final BoolSetting biome = this.chip("Biome", true);
	private final BoolSetting fps = this.chip("FPS", true);
	private final BoolSetting ping = this.chip("Ping", false);
	private final BoolSetting waypoint = this.chip("Waypoint", true);

	public InfoHud() {
		super("Info", true);
		this.chips(new Chip(this.coords, 0), new Chip(this.other, 0xFFFF6B4D), new Chip(this.facing, 0), new Chip(this.biome, 0),
			new Chip(this.fps, 0), new Chip(this.ping, 0), new Chip(this.waypoint, 0));
	}

	@Override
	public void hud(HudContext ctx) {
		LocalPlayer p = ctx.mc.player;
		BlockPos pos = p.blockPosition();
		List<Row> rows = new ArrayList<>();

		if (this.coords.on()) {
			String main = pos.getX() + " " + pos.getY() + " " + pos.getZ();
			String alt = "";
			if (this.other.on()) {
				if (p.level().dimension() == Level.OVERWORLD) {
					alt = (pos.getX() >> 3) + " " + (pos.getZ() >> 3);
				} else if (p.level().dimension() == Level.NETHER) {
					alt = (pos.getX() * 8) + " " + (pos.getZ() * 8);
				}
			}
			rows.add(new Row(main, alt, 0));
		}
		if (this.facing.on() || this.biome.on()) {
			String dir = this.facing.on() ? FACING[Math.floorMod(Math.round(Mth.wrapDegrees(p.getYRot()) / 45f), 8)] : "";
			String b = this.biome.on() ? biomeName(p) : "";
			rows.add(new Row(dir, b, 0));
		}
		if (this.fps.on() || this.ping.on()) {
			String f = this.fps.on() ? ctx.mc.getFps() + " fps" : "";
			String l = "";
			if (this.ping.on() && ctx.mc.getConnection() != null) {
				PlayerInfo info = ctx.mc.getConnection().getPlayerInfo(p.getUUID());
				if (info != null) {
					l = info.getLatency() + " ms";
				}
			}
			if (!f.isEmpty() || !l.isEmpty()) {
				rows.add(new Row(f, l, 0));
			}
		}
		if (this.waypoint.on() && Modules.WAYPOINTS.enabled()) {
			Waypoints.Shown near = Modules.WAYPOINTS.nearest(p);
			if (near != null) {
				rows.add(new Row(near.point().name, Math.round(near.distance()) + "m", near.point().color));
			}
		}
		if (rows.isEmpty()) {
			return;
		}

		float pillH = ctx.font.lineHeight + 2;
		float w = 0;
		for (Row r : rows) {
			w = Math.max(w, r.width(ctx));
		}
		float h = (rows.size() - 1) * (pillH + GAP) + pillH;
		float[] at = this.element.place(ctx, w, h);
		boolean right = this.element.alignRight();
		float y = at[1];
		for (Row r : rows) {
			float x = right ? at[0] + w - r.width(ctx) : at[0];
			float bottom = y + pillH;
			if (r.dot != 0) {
				Draw.dot(ctx.g, x + 3, bottom - ctx.font.lineHeight / 2f, 2.2f, r.dot);
				x += DOT;
			}
			Draw.pillLeft(ctx.g, ctx.font, x, bottom, r.label, r.value, 1f);
			y += pillH + GAP;
		}
	}

	/** One pill; a non-zero dot colour puts a marker in front of it. */
	private record Row(String label, String value, int dot) {
		float width(HudContext ctx) {
			return Draw.pillWidth(ctx.font, this.label, this.value) + (this.dot != 0 ? DOT : 0);
		}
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
