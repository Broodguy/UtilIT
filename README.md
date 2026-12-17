# UtilIT

Minimap, waypoints, HUD, pickups, zoom, auto tool and auto sprint for Fabric.

- **Minimap**: round or square terrain map with cave view, players, mobs, items and waypoints
- **Waypoints**: `B` to add one, `U` to manage them, `H` to show or hide them; death point saved automatically
- **General**: coordinates, facing, biome, FPS, ping, each placed on its own
- **Armor HUD**: armour and tool durability
- **Pickups**: shows items you pick up
- **Zoom**: hold `C`, scroll to adjust
- **Auto Tool**: picks the best tool when mining
- **Auto Sprint**: sprints when walking forward
- **HUD editor**: drag HUD elements into place, click one for its settings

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
  gui/                  ClickGui (menu), SettingsPanel (settings cards, shared), HudEditor, WaypointScreen, Draw (all drawing and the shared visual style), Icons, Toast
  map/                  minimap engine: chunk tiles, block colours, software raster, map texture
  render/               HudLayer (one HUD element that calls the modules), HudElement (movable HUD block), Projection (world to screen)
  config/               ConfigStore (config/utilit.json)
  mixin/                the few game hooks (zoom FOV and mouse, auto tool, item pickups)
```

Adding a module: subclass `Module`, declare settings with `add(...)`, `chip(...)` + `chips(...)` and `card()`, override `tick` and/or `hud`, and list it in `Modules`. A module that draws a block on the HUD registers it with `element(...)` and draws where `place(ctx, w, h)` says, so it can be moved in the HUD editor.

Game-version-specific code is kept to `mixin/`, `render/` and the module bodies; settings, config and menu logic do not touch Minecraft classes beyond drawing.
