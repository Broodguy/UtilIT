package dev.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.client.ClientMod;
import dev.client.module.Module;
import dev.client.module.Modules;
import dev.client.setting.Setting;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Saves module switches and settings to config/client.json:
 * {"modules": {"Minimap": {"enabled": true, "settings": {"Size": 96}}}}
 */
public final class ConfigStore {
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("client.json");

	private ConfigStore() {}

	public static Path dir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			return;
		}
		try {
			JsonElement root = JsonParser.parseString(Files.readString(FILE));
			JsonObject modules = root.isJsonObject() && root.getAsJsonObject().has("modules")
				? root.getAsJsonObject().getAsJsonObject("modules") : new JsonObject();
			for (Module m : Modules.ALL) {
				if (!modules.has(m.name())) {
					continue;
				}
				JsonObject o = modules.getAsJsonObject(m.name());
				if (o.has("enabled")) {
					m.setEnabled(o.get("enabled").getAsBoolean());
				}
				JsonObject s = o.has("settings") ? o.getAsJsonObject("settings") : new JsonObject();
				for (Setting<?> setting : m.settings()) {
					if (s.has(setting.name())) {
						setting.load(s.get(setting.name()));
					}
				}
			}
		} catch (Exception e) {
			ClientMod.LOG.warn("Could not read {}, using defaults", FILE, e);
		}
	}

	public static void save() {
		JsonObject modules = new JsonObject();
		for (Module m : Modules.ALL) {
			JsonObject o = new JsonObject();
			if (m.toggleable()) {
				o.addProperty("enabled", m.enabled());
			}
			JsonObject s = new JsonObject();
			for (Setting<?> setting : m.settings()) {
				JsonElement v = setting.save();
				if (v != null) {
					s.add(setting.name(), v);
				}
			}
			o.add("settings", s);
			modules.add(m.name(), o);
		}
		JsonObject root = new JsonObject();
		root.add("modules", modules);
		write(FILE, GSON.toJson(root));
	}

	/** Writes through a temp file so a crash mid-write never leaves a broken config. */
	public static void write(Path file, String text) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, text);
			Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			ClientMod.LOG.warn("Could not write {}", file, e);
		}
	}
}
