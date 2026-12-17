# UtilIT

Fabric utility client for Minecraft (currently 26.4 only; more versions later). See README.md for layout.

- No cheat modules: no ESP, x-ray, combat/aim, or anything an anticheat would flag. The user plays on survival servers with it.
- Keep one visual style everywhere, built from `gui/Draw` (the original ESP look: coloured stroke over dark shadow stroke, faint tinted fills, dark pills with white text + grey value, framed bars).
- UI: no explanatory text, headers or hints; settings go in cards and chips, dependent settings hidden with `visibleWhen`.
- Build: `./gradlew build`, then copy `build/libs/utilit-*.jar` into `~/.local/share/ModrinthApp/profiles/client/mods/` (remove the old jar). The user starts the game from the Modrinth App.
- 26.4 API notes: `~/.claude/notes/minecraft-modding.md`.

## Modrinth

- Project `utilit` (id `XgwCmhET`), unlisted, All Rights Reserved, client-only Fabric, depends on Fabric API (`P7dR8mSH`).
- Token: `MODRINTH_TOKEN` from `api-keys cat` (never print it).
- Release: bump `mod_version` in gradle.properties, build, then `POST https://api.modrinth.com/v2/version` (multipart: `data` JSON with project_id, version_number `<mod_version>+<mc>`, game_versions, loaders ["fabric"], the Fabric API dependency, file_parts; plus the jar). Set the environment with `PATCH /v3/version/<id>` `{"environment":"client_only"}` (v2 client_side/server_side alone is not enough).
