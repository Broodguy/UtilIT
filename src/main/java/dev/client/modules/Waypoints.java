package dev.client.modules;

import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.client.ClientMod;
import dev.client.Keys;
import dev.client.config.ConfigStore;
import dev.client.gui.Draw;
import dev.client.gui.Toast;
import dev.client.module.Module;
import dev.client.render.HudContext;
import dev.client.render.Projection;
import dev.client.setting.BoolSetting;
import dev.client.setting.ListSetting;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Waypoints per server/world: added with the waypoint key, plus an automatic death point.
 * Drawn as markers in the world, on the minimap and as "nearest" in the info panel.
 */
public final class Waypoints extends Module {
	private static final Path FILE = ConfigStore.dir().resolve("client-waypoints.json");
	private static final Type TYPE = new TypeToken<Map<String, List<Waypoint>>>() {}.getType();
	private static final int DEATH_COLOR = 0xFFFF4D5E;
	private static final int[] PALETTE = {0xFF8B6CFF, 0xFF4DC3FF, 0xFF4DFF88, 0xFFFFD84D, 0xFFFF9F4D, 0xFFFF6BD5};
	private static final float[] P = new float[2];

	private final BoolSetting markers = this.chip("Markers", true);
	private final BoolSetting deathPoint = this.chip("Death point", true);
	private final BoolSetting clearOnArrival = this.chip("Clear on arrival", true);
	private final BoolSetting otherDimension = this.chip("Nether link", true);

	private Map<String, List<Waypoint>> all = new HashMap<>();
	private String world = "";
	private @Nullable ClientLevel lastLevel;
	private boolean wasDead;

	/** A waypoint placed in the current dimension (scaled if it belongs to the linked one). */
	public record Shown(Waypoint point, Vec3 pos, double distance, boolean linked) {}

	public Waypoints() {
		super("Waypoints", true);
		this.chips(new Chip(this.markers, 0), new Chip(this.deathPoint, DEATH_COLOR), new Chip(this.clearOnArrival, 0), new Chip(this.otherDimension, 0xFFFF6B4D));
		this.card();
		this.add(new ListSetting("Points", this::points));
		this.load();
	}

	public List<Waypoint> points() {
		return this.all.computeIfAbsent(this.world, k -> new ArrayList<>());
	}

	public void remove(Waypoint w) {
		this.points().remove(w);
		this.save();
	}

	@Override
	public void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (mc.level != this.lastLevel) {
			this.lastLevel = mc.level;
			this.world = worldKey(mc);
		}
		if (p == null || mc.level == null) {
			return;
		}
		while (Keys.waypoint.consumeClick()) {
			this.addHere(p);
		}
		boolean dead = p.isDeadOrDying();
		if (dead && !this.wasDead && this.deathPoint.on()) {
			this.points().removeIf(w -> w.death);
			BlockPos b = p.blockPosition();
			this.points().add(new Waypoint("Death", b.getX(), b.getY(), b.getZ(), dim(p.level()), DEATH_COLOR, true));
			this.save();
		}
		this.wasDead = dead;
		if (this.clearOnArrival.on() && !dead) {
			String d = dim(p.level());
			boolean removed = this.points().removeIf(w -> w.death && w.dimension.equals(d)
				&& p.distanceToSqr(w.x + 0.5, w.y, w.z + 0.5) < 9);
			if (removed) {
				this.save();
			}
		}
	}

	private void addHere(LocalPlayer p) {
		List<Waypoint> pts = this.points();
		int n = 1;
		while (true) {
			String candidate = String.valueOf(n);
			if (pts.stream().noneMatch(w -> w.name.equals(candidate))) {
				break;
			}
			n++;
		}
		BlockPos b = p.blockPosition();
		Waypoint w = new Waypoint(String.valueOf(n), b.getX(), b.getY(), b.getZ(), dim(p.level()), PALETTE[(n - 1) % PALETTE.length], false);
		pts.add(w);
		this.save();
		Toast.show(w.name, w.detail(), w.color);
	}

	/** Waypoints to show in the player's dimension, nearest last. */
	public List<Shown> shown(LocalPlayer p, float partialTick) {
		List<Shown> out = new ArrayList<>();
		String here = dim(p.level());
		Vec3 me = p.getPosition(partialTick);
		for (Waypoint w : this.points()) {
			if (!w.shown) {
				continue;
			}
			double scale;
			if (w.dimension.equals(here)) {
				scale = 1;
			} else if (this.otherDimension.on() && isLinked(w.dimension, here)) {
				scale = here.equals(dim(Level.NETHER)) ? 1 / 8.0 : 8.0;
			} else {
				continue;
			}
			Vec3 pos = new Vec3((w.x + 0.5) * scale, w.y, (w.z + 0.5) * scale);
			out.add(new Shown(w, pos, pos.distanceTo(me), scale != 1));
		}
		out.sort(Comparator.comparingDouble(Shown::distance).reversed());
		return out;
	}

	public @Nullable Shown nearest(LocalPlayer p) {
		List<Shown> s = this.shown(p, 1f);
		return s.isEmpty() ? null : s.getLast();
	}

	@Override
	public void hud(HudContext ctx) {
		if (!this.markers.on()) {
			return;
		}
		for (Shown s : this.shown(ctx.mc.player, ctx.partialTick)) {
			Vec3 at = s.pos.add(0, 1.2, 0);
			if (!Projection.project(at.x, at.y, at.z, P)) {
				continue;
			}
			float a = (s.linked ? 0.55f : 1f) * (float) Math.clamp((s.distance - 1.5) / 3.0, 0.0, 1.0);
			if (a <= 0.02f) {
				continue;
			}
			int col = Draw.alpha(s.point.color, a);
			Draw.diamond(ctx.g, P[0], P[1], 5f, col);
			Draw.pill(ctx.g, ctx.font, P[0], P[1] - 8, s.point.name, Math.round(s.distance) + "m", a);
		}
	}

	private static boolean isLinked(String a, String b) {
		String ow = dim(Level.OVERWORLD), ne = dim(Level.NETHER);
		return (a.equals(ow) && b.equals(ne)) || (a.equals(ne) && b.equals(ow));
	}

	private static String dim(Level level) {
		return dim(level.dimension());
	}

	private static String dim(net.minecraft.resources.ResourceKey<Level> key) {
		return key.identifier().toString();
	}

	/** Waypoints are kept per server address, or per save name in singleplayer. */
	private static String worldKey(Minecraft mc) {
		if (mc.getSingleplayerServer() != null) {
			return "local:" + mc.getSingleplayerServer().getWorldData().getLevelName();
		}
		ServerData server = mc.getCurrentServer();
		return server != null ? "server:" + server.ip.trim().toLowerCase(java.util.Locale.ROOT) : "";
	}

	private void load() {
		try {
			if (Files.exists(FILE)) {
				Map<String, List<Waypoint>> m = ConfigStore.GSON.fromJson(JsonParser.parseString(Files.readString(FILE)), TYPE);
				if (m != null) {
					this.all = new HashMap<>(m);
					this.all.replaceAll((k, v) -> new ArrayList<>(v));
				}
			}
		} catch (Exception e) {
			ClientMod.LOG.warn("Could not read {}", FILE, e);
		}
	}

	public void save() {
		this.all.values().removeIf(List::isEmpty);
		ConfigStore.write(FILE, ConfigStore.GSON.toJson(this.all, TYPE));
	}
}
