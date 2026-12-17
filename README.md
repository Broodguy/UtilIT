# UtilIT

A small Fabric utility client for Minecraft. No combat, ESP or x-ray modules: it is meant to be usable on normal survival servers.

| Module | What it does |
| --- | --- |
| Minimap | Rotating terrain map with height shading; optional players, hostile and passive mobs, items, waypoints |
| Waypoints | `B` adds one where you stand; automatic death point; markers in the world; nether/overworld link |
| Info | Coordinates (plus nether/overworld equivalent), facing, biome, FPS, ping, nearest waypoint |
| Armor | Armour and held tool durability; pulses when low |
| Zoom | Hold `C`; scroll to adjust |
| Auto Tool | Picks the fastest hotbar tool when you start mining, switches back after, spares nearly broken tools |
| Auto Sprint | Sprints whenever you walk forward |

Open the menu with `]`. Keys can be changed in Controls under "UtilIT".

## Building

Needs JDK 25.

```sh
./gradlew build
```

Releasing: bump `mod_version` in `gradle.properties`, commit, then tag and push `v<mod_version>`; GitHub Actions publishes it to Modrinth and GitHub Releases.

The jar is written to `build/libs/utilit-<version>+<minecraft version>.jar`.

## Layout

```
src/main/java/dev/utilit/
  ClientMod.java        entry point: loads config, registers keys and the HUD, ticks modules
  Keys.java             key bindings
  module/               Module base class and the Modules registry (menu and draw order)
  modules/              one class per module
  setting/              setting types; the menu and config file are built from these
  gui/                  ClickGui (menu), Draw (all drawing and the shared visual style), Toast
  render/               HudLayer (one HUD element that calls the modules), Projection (world to screen)
  config/               ConfigStore (config/utilit.json)
  mixin/                the few game hooks (zoom FOV and mouse, auto tool)
```

Adding a module: subclass `Module`, declare settings with `add(...)`, `chip(...)` + `chips(...)` and `card()`, override `tick` and/or `hud`, and list it in `Modules`.

Game-version-specific code is kept to `mixin/`, `render/` and the module bodies; settings, config and menu logic do not touch Minecraft classes beyond drawing.
