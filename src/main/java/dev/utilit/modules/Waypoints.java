package dev.utilit.modules;

import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.utilit.UtilIT;
import dev.utilit.Keys;
import dev.utilit.config.ConfigStore;
import dev.utilit.gui.Draw;
import dev.utilit.gui.Toast;
import dev.utilit.gui.WaypointScreen;
import dev.utilit.module.Module;
import dev.utilit.render.HudContext;
import dev.utilit.render.Projection;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.NumberSetting;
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
 * Waypoints per server/world: added with the waypoint key or in the waypoint screen, plus an
 * automatic death point. Each one can be shown in the world, on the minimap, both or neither; the
 * toggle key hides them all at once.
 */
public final class Waypoints extends Module {
	private static final Path FILE = ConfigStore.dir().resolve("utilit-waypoints.json");
	private static final Type TYPE = new TypeToken<Map<String, List<Waypoint>>>() {}.getType();
	public static final int DEATH_COLOR = 0xFFFF4D5E;
	public static final int[] PALETTE = {0xFF8B6CFF, 0xFF4DC3FF, 0xFF4DFF88, 0xFFFFD84D, 0xFFFF9F4D, 0xFFFF6BD5,
		0xFFFF4D5E, 0xFF3DE0D0, 0xFFB8F04D, 0xFFFFFFFF, 0xFFB08A60, 0xFF9AA0B4};
	private static final float[] P = new float[2];

	private final BoolSetting visible = this.chip("Visible", true);
	private final BoolSetting labels = this.chip("Labels", false);
	private final BoolSetting deathPoint = this.chip("Death point", true);
	private final BoolSetting clearOnArrival = this.chip("Clear on arrival", true);
	private final BoolSetting otherDimension = this.chip("Nether link", true);
	private final NumberSetting range = this.add(new NumberSetting("Range", 10000, 100, 10000, 100, "m"));

	private Map<String, List<Waypoint>> all = new HashMap<>();
	private String world = "";
	private @Nullable ClientLevel lastLevel;
	private boolean wasDead;

	/** A waypoint placed in the current dimension (scaled if it belongs to the linked one). */
	public record Shown(Waypoint point, Vec3 pos, double distance, boolean linked) {}

	public Waypoints() {
		super("Waypoints", true);
		this.chips(new Chip(this.visible, 0), new Chip(this.labels, 0), new Chip(this.deathPoint, DEATH_COLOR),
			new Chip(this.clearOnArrival, 0), new Chip(this.otherDimension, 0xFFFF6B4D));
		this.card();
		this.load();
	}

	public List<Waypoint> points() {
		return this.all.computeIfAbsent(this.world, k -> new ArrayList<>());
	}

	public boolean visible() {
		return this.visible.on();
	}

	public void toggleVisible() {
		this.visible.toggle();
		ConfigStore.save();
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
			Waypoint w = this.addHere(p);
			Toast.show(w.name, w.coords(), w.color);
		}
		while (Keys.waypointToggle.consumeClick()) {
			this.toggleVisible();
		}
		while (Keys.waypoints.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new WaypointScreen());
			}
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

	/** Adds a waypoint at the player's feet with the next free number as its name. */
	public Waypoint addHere(LocalPlayer p) {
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
		Waypoint w = new Waypoint(String.valueOf(n), b.getX(), b.getY(), b.getZ(), dim(p.level()), PALETTE[(n - 1) % 6], false);
		pts.add(w);
		this.save();
		return w;
	}

	/** Waypoints that can be placed in the player's dimension, nearest last. */
	private List<Shown> placed(LocalPlayer p, float partialTick, boolean map) {
		List<Shown> out = new ArrayList<>();
		if (!this.visible.on()) {
			return out;
		}
		String here = dim(p.level());
		Vec3 me = p.getPosition(partialTick);
		for (Waypoint w : this.points()) {
			if (map ? !w.map : !w.shown) {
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

	/** World markers, nearest last. */
	public List<Shown> shown(LocalPlayer p, float partialTick) {
		List<Shown> out = this.placed(p, partialTick, false);
		if (this.range.floatValue() < this.range.max()) {
			out.removeIf(s -> s.distance > this.range.floatValue());
		}
		return out;
	}

	/** Minimap markers. */
	public List<Shown> onMap(LocalPlayer p, float partialTick) {
		return this.placed(p, partialTick, true);
	}

	public @Nullable Shown nearest(LocalPlayer p) {
		List<Shown> s = this.shown(p, 1f);
		return s.isEmpty() ? null : s.getLast();
	}

	@Override
	public void hud(HudContext ctx) {
		float cx = ctx.width / 2f, cy = ctx.height / 2f;
		for (Shown s : this.shown(ctx.mc.player, ctx.partialTick)) {
			Vec3 at = s.pos.add(0, 1.2, 0);
			if (!Projection.project(at.x, at.y, at.z, P)) {
				continue;
			}
			float a = (s.linked ? 0.55f : 1f) * (float) Math.clamp((s.distance - 1.5) / 3.0, 0.0, 1.0);
			if (a <= 0.02f) {
				continue;
			}
			Draw.badge(ctx.g, ctx.font, P[0], P[1], Draw.initial(s.point.name), s.point.color, a);
			float off = (float) Math.hypot(P[0] - cx, P[1] - cy);
			float label = this.labels.on() || s.distance < 12 ? 1f : Math.clamp((48f - off) / 16f, 0f, 1f);
			if (label > 0.02f) {
				Draw.pill(ctx.g, ctx.font, Math.round(P[0]), Math.round(P[1]) - 8, s.point.name, Math.round(s.distance) + "m", a * label);
			}
		}
	}

	public static String dimName(String id) {
		return switch (id) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> {
				String path = id.substring(id.indexOf(':') + 1).replace('_', ' ');
				yield path.isEmpty() ? id : Character.toUpperCase(path.charAt(0)) + path.substring(1);
			}
		};
	}

	public static String currentDim(LocalPlayer p) {
		return dim(p.level());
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
			UtilIT.LOG.warn("Could not read {}", FILE, e);
		}
	}

	public void save() {
		this.all.values().removeIf(List::isEmpty);
		ConfigStore.write(FILE, ConfigStore.GSON.toJson(this.all, TYPE));
	}
}
