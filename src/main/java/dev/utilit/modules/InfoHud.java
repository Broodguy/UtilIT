package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudLayer;
import dev.utilit.setting.BoolSetting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Position, facing, biome, performance and nearest waypoint, as a column of pills. */
public final class InfoHud extends Module {
	private static final String[] FACING = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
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
		float x = HudLayer.MARGIN;
		float y = ctx.leftColumnY + ctx.font.lineHeight + 2;
		float step = ctx.font.lineHeight + 5;
		BlockPos pos = p.blockPosition();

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
			Draw.pillLeft(ctx.g, ctx.font, x, y, main, alt, 1f);
			y += step;
		}
		if (this.facing.on() || this.biome.on()) {
			String dir = this.facing.on() ? FACING[Math.floorMod(Math.round(Mth.wrapDegrees(p.getYRot()) / 45f), 8)] : "";
			String b = this.biome.on() ? biomeName(p) : "";
			Draw.pillLeft(ctx.g, ctx.font, x, y, dir, b, 1f);
			y += step;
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
				Draw.pillLeft(ctx.g, ctx.font, x, y, f, l, 1f);
				y += step;
			}
		}
		if (this.waypoint.on() && Modules.WAYPOINTS.enabled()) {
			Waypoints.Shown near = Modules.WAYPOINTS.nearest(p);
			if (near != null) {
				float w = Draw.pillLeft(ctx.g, ctx.font, x + 9, y, near.point().name, Math.round(near.distance()) + "m", 1f);
				Draw.dot(ctx.g, x + 3, y - ctx.font.lineHeight / 2f, 2.2f, near.point().color);
				y += step;
			}
		}
		ctx.leftColumnY = y - ctx.font.lineHeight + 4;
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
