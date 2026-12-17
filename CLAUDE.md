# client

Fabric utility client for Minecraft (currently 26.4 only; more versions later). See README.md for layout.

- No cheat modules: no ESP, x-ray, combat/aim, or anything an anticheat would flag. The user plays on survival servers with it.
- Keep one visual style everywhere, built from `gui/Draw` (the original ESP look: coloured stroke over dark shadow stroke, faint tinted fills, dark pills with white text + grey value, framed bars).
- UI: no explanatory text, headers or hints; settings go in cards and chips, dependent settings hidden with `visibleWhen`.
- Build: `./gradlew build`, then copy `build/libs/client-*.jar` into `~/.local/share/ModrinthApp/profiles/client/mods/` (remove the old jar). The user starts the game from the Modrinth App.
- 26.4 API notes: `~/.claude/notes/minecraft-modding.md`.
