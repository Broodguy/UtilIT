# UtilIT

Fabric utility client for Minecraft (currently 26.4 only; more versions later). See README.md for layout.

- No cheat modules: no ESP, x-ray, combat/aim, or anything an anticheat would flag. The user plays on survival servers with it.
- Public text (Modrinth, README, GitHub, fabric.mod.json): very basic, one line per module, and never mention cheats or that it is not one.
- Keep one visual style everywhere, built from `gui/Draw` (the original ESP look: coloured stroke over dark shadow stroke, faint tinted fills, dark pills with white text + grey value, framed bars).
- UI: no explanatory text, headers or hints; settings go in cards and chips, dependent settings hidden with `visibleWhen`.
- Build: `./gradlew build`, then copy `build/libs/utilit-*.jar` into `~/.local/share/ModrinthApp/profiles/client/mods/` (remove the old jar). The user starts the game from the Modrinth App.
- 26.4 API notes: `~/.claude/notes/minecraft-modding.md`.

## Modrinth

- Project `utilit` (id `XgwCmhET`), unlisted, All Rights Reserved, client-only Fabric, depends on Fabric API (`P7dR8mSH`).
- Token: `MODRINTH_TOKEN` from `api-keys cat` (never print it).
- Release: bump `mod_version` in gradle.properties, commit, then `git tag v<mod_version> && git push --tags`. `.github/workflows/release.yml` builds, uploads to Modrinth (secret `MODRINTH_TOKEN`), sets the version environment to client_only through the v3 API, and makes a GitHub release with a changelog of commit subjects since the previous tag. The tag must equal `v` + mod_version or the run fails.
