# RetainUI

Draws the HUD once per tick and repeats it from video memory in the frames between. It looks the same, because it is
the game that draws it; only less often. Built on [Stasis API](https://github.com/bichal/StasisAPI).

---

## ✨ Features

| Feature | What it does |
|---|---|
| **Twelve layers** | Health, armor, food, air, mount health, experience bar and level, held item name, effects, scoreboard, chat and player list |
| **Nothing reimplemented** | Vanilla's own code draws each layer, with whatever resource packs and other mods change in it: absorption, poison, hardcore hearts, chat colors, fonts |
| **One draw call per layer** | Vanilla makes one for every heart, drumstick and piece of text, in every frame |
| **No delay you can see** | A change shows on the next tick, at most a twentieth of a second later. The window size, F1, the player list key and opened screens count at once |
| **Steps aside** | A layer that cannot be repeated, because a mod draws in it some other way or a resource pack has its own text shaders, is left as it was |

The hotbar, crosshair, boss bars, titles and F3 are vanilla's as ever: they move with every frame, or draw items.

## 📋 Requirements

| | |
|---|---|
| **Minecraft** | 1.21.1 |
| **Loader** | NeoForge 21.1.x |
| **Java** | 21+ |
| **Needs** | [Stasis API](https://github.com/bichal/StasisAPI) |
| **Side** | Client only |

<!-- publish:off -->

## For other mods

Nothing to do: layers keep their names, order and events. From the constructor of your mod, `RetainUIHooks.retain(id)`
has a layer of yours repeated too, and `RetainUIHooks.leave(id)` has one of vanilla's left alone, if you animate it or need
its events in every frame.

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to RetainUI as `bichal-build-logic`:

```bash
git clone https://github.com/bichal/BichalBuildLogic.git bichal-build-logic
(cd StasisAPI && ./gradlew publishToMavenLocal)   # until Stasis is released
cd RetainUI && ./gradlew buildAndCollect
```

`xvfb-run ./gradlew :1.21.1:runSelftest` opens a game, compares the HUD with and without the mod pixel by pixel in some
twenty situations, and times both. The report and the pictures go to `versions/1.21.1/run-selftest`.

## Releasing

This README is also the description on Modrinth and CurseForge (everything outside `publish:off` blocks). Add
`docs/changelogs/<version>.md`, set `version` under `[mod]`, then `bichal release retainui --push`.

<!-- bichal:license -->
## License

| Content | License |
|---|---|
| Source code | [AGPL-3.0](https://www.gnu.org/licenses/agpl-3.0.html), see [`LICENSE-AGPL`](./LICENSE-AGPL) |
| Artwork, branding and documentation | [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), see [`LICENSE-CC`](./LICENSE-CC) |

**Source code:** you may study, modify and redistribute it under the AGPL; if you run a modified version as a network service, its source must be available to that service's users.

**Artwork:** credit Bichal, no commercial use without permission, and share derivatives under the same license.

See [`LICENSE`](./LICENSE) for the full summary.
<!-- /bichal:license -->

<!-- publish:on -->

---

<!-- bichal:footer -->
Code: **AGPL-3.0** · Art: **CC BY-NC-SA 4.0** · Made by **Bichal**
<!-- /bichal:footer -->
