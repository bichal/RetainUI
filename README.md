![RetainUI](./docs/media/banner.png)

<p align="center">
<img src="https://img.shields.io/badge/Minecraft-1.21.1-3c8527?style=for-the-badge" alt="Minecraft 1.21.1">
<img src="https://img.shields.io/badge/NeoForge-Client_only-e8710a?style=for-the-badge" alt="NeoForge, client only">
<img src="https://img.shields.io/badge/Type-Optimization-7c3aed?style=for-the-badge" alt="Optimization">
</p>

> **RetainUI makes the interface cheaper to draw.** Minecraft draws every heart, item and line of text again in every
> frame, even if nothing changed. RetainUI has it draw them once per tick, 20 times a second, and repeats the result in
> the frames between. It looks the same, because it is still the game that draws it.

## 📦 Requirements

- 🟩 **Minecraft:** 1.21.1
- 🔶 **Loader:** NeoForge 21.1
- 📚 **Needs:** [Stasis API](https://github.com/bichal/StasisAPI)
- ☕ **Java:** 21, which the official launcher already brings
- 🖥️ **Where:** only on your client. You can join any server with it.

## ⚡ What gets cheaper

- ❤️ **The HUD.** Hotbar, health, armor, food, air, mount health, experience, held item name, effects, scoreboard, chat
  and player list.
- 🎒 **Inventories.** The items in chests, machines and any other container.
- 🔍 **F3.** The text of the debug screen, except while it shows charts.

There is nothing to set up. The crosshair, boss bars and titles stay as they are, because they move in every frame.

## 👀 It looks the same

- ✅ Clicks, keys, the mouse wheel and opened screens show at once. Everything else shows on the next tick, at most a
  twentieth of a second later.
- ✅ Enchanted items still glint, and items on cooldown still move smoothly.
- ✅ Resource packs work: the game's own code draws everything, with whatever they change in it.
- ✅ A part that cannot be repeated, because another mod draws it in a way of its own, is drawn in every frame, as
  without RetainUI.

## 🏁 How fast

Processor time to draw one frame of the interface, in milliseconds, when it is repeated:

| | Vanilla | RetainUI | Experimental mode |
|---|---|---|---|
| HUD | 1.16 | **0.34** | **0.15** |
| Full inventory | 2.81 | **1.23** | **0.35** |
| F3 | 1.20 | **0.51** | **0.19** |

The frames that do draw the interface anew cost more than that. How many FPS you gain depends on your computer: the
more frames it draws and the more the processor holds it back, the more it helps. If the world is what slows your game
down, you will notice little.

Minecraft 1.21.1 without other mods, December 2026, on a shared 4-core cloud machine without a graphics card.

## 🧪 Experimental mode

Off by default, for those who want to go much further. It takes pictures of the whole HUD and of whole screens, **those of
other mods too**, a few times per second, and shows them in the frames between.

- **What you gain:** in a pack full of mods, their bars and screens get cheaper too.
- **What you lose:** what moves in the interface moves in steps, like glint or your character in the inventory.
  Health, food, clicks and keys still show at once.
- **What may go wrong:** what does not work from a picture is usually noticed and drawn as always, but some mod may
  look wrong. If it does, turn the mode off.

Turn it on in *Mods → RetainUI → Config → Experimental*, or with `snapshots` in `config/retainui-client.toml`. How many
pictures it takes per second is set there too:

| Setting | Default | For |
|---|---|---|
| `hudPerSecond` | 10 | the HUD |
| `screensPerSecond` | 15 | an open screen that nobody touches |
| `screensPerSecondWithMouse` | 60 | an open screen while the mouse moves |
| `pausedPerSecond` | 15 | everything, while the game is paused |

## 🤝 With other mods

Tested with more than a hundred mods that add or change interfaces, and with performance mods such as Sodium, Iris and
ImmediatelyFast. Something looks wrong? [Tell me](https://github.com/bichal/RetainUI/issues), with the list of your mods.

With Sodium, some blocks with slanted faces are shaded in slots as vanilla does it, not as Sodium does.

<!-- publish:off -->

## For other mods

Nothing to do: layers keep their names, order and events. From the constructor of your mod, `RetainUIHooks.retain(id)`
has a layer of yours repeated too, and `RetainUIHooks.leave(id)` has one of vanilla's left alone, if you animate it or need
its events in every frame. `RetainUIHooks.leave(YourScreen.class)` does the same for the slots of a container screen.

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to RetainUI as `bichal-build-logic`:

```bash
git clone https://github.com/bichal/BichalBuildLogic.git bichal-build-logic
(cd StasisAPI && ./gradlew publishToMavenLocal)   # until Stasis is released
cd RetainUI && ./gradlew buildAndCollect
```

`xvfb-run ./gradlew :1.21.1:runSelftest` opens a game, compares it with and without the mod pixel by pixel in some thirty
situations, and times both. The report and the pictures go to `versions/1.21.1/run-selftest`. `-PselftestMods=<directory>`
loads the jars in it, `-PselftestSurvey=items,screens` also goes through every item and the screen of every block, and
`-PselftestExperimental=true` tests the experimental mode. `-PselftestSkip=` takes the starts of the ids of blocks not to open.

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
