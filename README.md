# RetainUI

Draws less of the GUI every frame. The HUD, inventory screens (panel, slots, labels, widgets and the player preview), JEI and EMI, and the menus over a paused game are kept in offscreen images and redrawn only when what they show changes; GUI item icons come from an atlas; and the health, armor, food and XP rows are persistent [Stasis API](https://github.com/bichal/StasisAPI) widgets, baked once into a GPU buffer and re-baked only when their value changes.

> **Beta.** Every cache can be turned off or tuned on its own from the config, and RetainUI steps aside by itself for mods and renderers it can't work with. Please report anything that flickers, freezes or looks different from vanilla.

---

## ✨ Features

| Feature | What it does |
|---|---|
| **Retained HUD rows** | Health, armor, food and the XP bar are Stasis widgets bound to per-tick triggers; together they draw in one call |
| **Vanilla look, vanilla fallback** | RetainUI only takes over a row in the plain case it reproduces exactly. Creative mode, absorption or extra hearts, poison/wither/frozen/hardcore hearts, the damage blink, regeneration, hunger, mounts and the jump bar are all left to vanilla |
| **Cached HUD, split and rate-limited** | The rest of the HUD is split into groups (vanilla layers, the F3 screen, other mods' layers, plus any layer you give a rule of its own), each kept in its own offscreen image with its own refresh limit. A group is redrawn only when what it shows can have changed: on state or input changes (static elements), when what it shows changes (vanilla HUD, InventoryHUD+, AppleSkin; running animations capped at 20 redraws per second), or when the camera moves (minimaps), and never more often than its limit. Groups take turns: when several are due in the same frame, the extra ones wait a frame or two, so their redraws don't pile up into one slow frame. Translucency, item glints and row stacking stay as in vanilla |
| **Paced with the display** | With vsync on, limits count whole frames (a redraw every N frames), so redraws are evenly spaced and follow the frame rate when the game slows down; without vsync, or with a variable-refresh display, they count real time |
| **Slower or frozen when covered** | While the chat, an inventory or a menu is open the HUD refreshes that many times slower (4x in inventories by default) or is frozen (menus, pause, F1), and is redrawn only when the screen opens or closes |
| **Smaller images** | Each group's image can be full size, half size or one texel per GUI pixel (9x less video memory at GUI scale 3); sprites and text look the same, 3D items and minimaps lose detail, so it is off by default |
| **Container slots** | The items in every container screen (inventories, chests, machines, storage terminals), normally drawn one by one, each its own draw call, on every frame the screen is open, are kept in an image and redrawn only when a slot changes or on input. Enchanted, cooling-down and animated items, and the hovered slot's highlight, stay live. The 3D player preview has an image of its own, redrawn when it turns to follow the mouse and once per game tick |
| **Screen panels and widgets** | The rest of a screen gets the same treatment: a container's panel (its texture, the dimmed world behind it, furnace and machine gauges) and its labels, and any screen's buttons and other widgets, kept in an image while the mouse is not over one of them so hover effects and tooltips stay live |
| **Change checks** | Before redrawing a HUD group or a screen's panel, widgets, labels, player preview or JEI/EMI overlay, its drawing is run without being drawn and fingerprinted (vertices, textures and what was uploaded into them, color, scissor, matrices), then compared with what went into the image: an idle inventory goes from about 20 redraws per second per part to none, and a furnace panel is redrawn only on the ticks its flame or arrow moves. Drawing that can't be fingerprinted (a mod's own framebuffer, like a minimap) is redrawn as before, and the F3 screen, whose numbers change every frame, keeps redrawing at its own limit, and an image whose checks keep finding changes skips them for a while. `checkChanges = false` turns them off |
| **Item icon atlas** | GUI item icons (inventories, JEI, EMI, the hotbar) are drawn the way the game itself does from 1.21.6 on: each item is drawn once into an atlas at the GUI's pixel size, then reused as a single quad batched with the rest of the GUI, instead of its full model, a lighting switch and a flush per item. Glinting, animated and code-drawn items are drawn as usual |
| **Paused world** | While the game is paused behind a menu, the world is rendered once and that frame is reused, rendered again only on input or once a second; screens over the paused game are no longer redrawn on every game tick. The menu's blur is kept as well, so it is not computed again every frame |
| **JEI and EMI** | JEI's ingredient list and bookmark grids, normally redrawn item by item on every frame an inventory is open, are cached the same way and redrawn only when you scroll, type, click or move the mouse, up to their own limit. Tooltips and dragging stay live. EMI's sidebars are cached the same way |
| **Nothing else replaced** | Only the four rows are redrawn by RetainUI, through NeoForge's `RenderGuiLayerEvent.Pre`; every other layer is still drawn by its owner, and rows stacked above (air bubbles, other mods' bars) keep their place |
| **Configurable** | From the mod list or `config/retainui-client.toml`: refresh mode, limit and resolution per group and for JEI, pacing, slowdowns, and per-layer or per-mod rules such as `xaerohud:hud VIEW 30 HALF`, `inventoryhud:* CHANGES` or `minecraft:crosshair LIVE`. Changes apply without restarting |
| **Steps aside** | A mod that misbehaves with the caches can be listed in `disabledMods`, and one caught drawing around a cache (binding a framebuffer straight through OpenGL) is left alone for the session on its own, with a warning in the log. Under VulkanMod or Vivecraft the caches stay off, and with Exordium RetainUI leaves the HUD and screens to it. If the graphics driver can't create offscreen images, the caches turn off instead of crashing |
| **Minimaps** | Xaero's Minimap and JourneyMap get a rule of their own by default, redrawn up to 60 times a second. JourneyMap draws its minimap from HUD events instead of a layer, so RetainUI caches it as the layer `journeymap:minimap` |
| **HUD element tuning** | With the debug overlay on, the config screen has a *Pick HUD element* button: it closes the menu, the HUD element under the mouse is outlined in white, and clicking it opens a form for its rule (this element or its whole mod, mode, most and fewest redraws per second, image size, change checks), applied live while the form is open and saved with *Done* |
| **Debug overlay** | `debugOverlay = true` shows what the caches redraw: each cached image flashes in its own shape when it is redrawn (white, yellow when it is redrawn 8+ times a second, red from 20), and a list in the bottom-right corner gives each cache's redraws per second, in the same colors, grouped under HUD, Screen and Paused, plus new atlas icons; once it outgrows half the screen it scrolls with the arrow keys or, with the chat or a menu open, the mouse wheel (Shift for sideways) |
| **Tested with** | Sodium, Iris, Reese's Sodium Options, JEI, Mekanism, Applied Energistics 2, Create, Xaero's Minimap, InventoryHUD+, EMI, ImmediatelyFast, Jade and AppleSkin |
| **Opt-in container backgrounds** | `ContainerScreenBridge` lets a mod replace a container screen's background panel with its own baked one; unregistered screens are untouched |
| **Third-party HUD widgets** | `RetainUIHooks` lets other mods (minimaps, status bars) add their own Stasis widget to the HUD tree |
| **Redraw requests** | `RetainUIHooks.requestRedraw()` lets a mod whose drawing changes in a way that can't be seen from it (a framebuffer or texture of its own, data RetainUI doesn't follow) redraw every cached image on the next frame |

## 📋 Requirements

| | |
|---|---|
| **Minecraft** | 1.21.1 |
| **Loader** | NeoForge 21.1.x |
| **Java** | 21+ |
| **Requires** | [Stasis API](https://github.com/bichal/StasisAPI) 0.1.0 or newer |
| **Side** | Client only: joins any server, with or without it |

Inspired by the HUD caching of [Gnetum](https://modrinth.com/mod/gnetum) and HUDCaching; RetainUI shares no code with them.

<!-- publish:off -->

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to RetainUI as `bichal-build-logic`:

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
