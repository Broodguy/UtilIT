# UtilIT

Fabric utility client for Minecraft (currently 26.4 only; more versions later). See README.md for layout.

- No cheat modules: no ESP, x-ray, combat/aim, or anything an anticheat would flag. The user plays on survival servers with it.
- Public text (Modrinth, README, GitHub, fabric.mod.json): very basic, one line per module, and never mention cheats or that it is not one.
- Modules are self-contained: the mod goes into other modpacks where other mods may already cover some features. Every module must work alone with any other module switched off (no hard dependency on another module being on; check `enabled()` and fall back cleanly), must cost nothing when off (no ticking, mixins that do nothing unless enabled), and keep its code, state and config in its own class/package. When modules are on together they should integrate well (e.g. info HUD shows nearest waypoint, minimap shows waypoints, shared HUD editor and style), through small explicit hooks, not tangled shared state.
- Keep one visual style everywhere, built from `gui/Draw` (the original ESP look: coloured stroke over dark shadow stroke, faint tinted fills, dark pills with white text + grey value, framed bars).
- UI: no explanatory text, headers or hints; settings go in cards and chips, dependent settings hidden with `visibleWhen`.
- Build: `./gradlew build`, then copy `build/libs/utilit-*.jar` into `~/.local/share/ModrinthApp/profiles/client/mods/` (remove the old jar). The user starts the game from the Modrinth App.
- Quick testing: `./gradlew runClient` starts a dev game with Hotwire on the JetBrains Runtime (both dev-only, never in the jar). While it runs, `./gradlew classes` swaps the new build in within ~2 s, no restart; `onInitialize` changes, new enum values and new superclasses still need one. F8 in game: builds, rollbacks, caught crashes. Hotwire log: `run/hotwire/logs/latest.log`. Hotwire version: `hotwire_version` in gradle.properties.
- 26.4 API notes: `~/.claude/notes/minecraft-modding.md`.

## Modrinth

- Project `utilit` (id `XgwCmhET`), unlisted, All Rights Reserved, client-only Fabric, depends on Fabric API (`P7dR8mSH`).
- Token: `MODRINTH_TOKEN` from `api-keys cat` (never print it).
- Release: bump `mod_version` in gradle.properties, commit, then `git tag v<mod_version> && git push --tags`. `.github/workflows/release.yml` builds, uploads to Modrinth (secret `MODRINTH_TOKEN`), sets the version environment to client_only through the v3 API, and makes a GitHub release with a changelog of commit subjects since the previous tag. The tag must equal `v` + mod_version or the run fails.
