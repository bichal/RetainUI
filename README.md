# RetainUI

Replaces vanilla's immediate-mode HUD and container-screen rendering with persistent [Stasis API](https://github.com/bichal/StasisAPI) widgets — health, armor, food, XP, hotbar and chat redraw only when their underlying state actually changes.

---

## ✨ Features

| Feature | What it does |
|---|---|
| **Per-layer HUD replacement** | Only the 6 vanilla layers RetainUI reimplements (health, armor, food, xp, hotbar, chat) are cancelled via NeoForge's `RenderGuiLayerEvent.Pre`; every other vanilla layer (boss bar, scoreboard, action bar, title, sleep overlay, ...) renders untouched |
| **Vanilla HUD widgets** | Health, armor, food, XP bar and hotbar re-implemented as persistent `Stasis` widgets, each bound to its own cheap per-tick trigger |
| **Chat overlay** | Recent chat lines as baked text rows, re-baked only when the visible line count changes |
| **Opt-in container backgrounds** | `AbstractContainerScreenMixin` only replaces a screen's background once it is registered via `ContainerScreenBridge` — every other screen keeps vanilla rendering, by design |
| **Third-party hook** | `RetainUIHooks` lets other mods (minimaps, status bars) register their own Stasis widget into the HUD tree |

## 📋 Requirements

| | |
|---|---|
| **Minecraft** | 1.21.1 |
| **Loader** | NeoForge 21.1.x |
| **Java** | 21+ |

<!-- publish:off -->

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to Retainui as `bichal-build-logic`:

```bash
git clone https://github.com/bichal/BichalBuildLogic.git bichal-build-logic
cd RetainUI && ./gradlew buildAndCollect
```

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
