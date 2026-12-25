package net.bichal.mods.retainui.experimental;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.HudState;
import net.bichal.mods.stasis.Stasis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** Pictures of all layers of the HUD, and what other mods draw around them. */
public final class HudSnapshot {

    /** How many layers one picture may turn out not to take before it is left for the next frame. */
    private static final int ATTEMPTS = 4;

    private enum Pass { ALL, LIVE, PICTURE }

    private static final Snapshot SNAPSHOT = new Snapshot(false);
    /** They change the colors below. Drawn in every frame, between the pictures. Others join them when found out. */
    private static final Map<ResourceLocation, Live> LIVE = new HashMap<>();

    /** Layers tell those after them how high they reach on each side of the hotbar, through two fields of {@link Gui}. */
    private static final class Live {
        /** How many pictures belong below it. */
        private int below;
        private int left, right, addedLeft, addedRight;
    }
    private static Pass pass = Pass.ALL;
    private static ResourceLocation layer;
    /** What the layers of the pass draw with. */
    private static GuiGraphics drawing;
    /** Whether anything may be in the last picture so far. */
    private static boolean begun;
    private static int shown;
    /** The live layer being drawn. */
    private static Live current;
    private static int reload = -1;
    /** Something around the layers cannot be in a picture. */
    private static boolean refused;
    /** Another mod had vanilla draw no layers. */
    private static boolean hidden;
    private static long at;
    private static int moment, vitals;

    private HudSnapshot() {
    }

    /**
     * In place of drawing the HUD.
     *
     * @param all    draws it with its events
     * @param layers draws just the layers
     * @return false if it is for the caller to draw
     */
    public static boolean draw(GuiGraphics graphics, Consumer<GuiGraphics> all, Consumer<GuiGraphics> layers) {
        if (!Experimental.on()) {
            SNAPSHOT.close();
            return false;
        }
        if (reload != Stasis.reloads()) {
            reload = Stasis.reloads();
            refused = false;
            LIVE.clear();
            LIVE.put(VanillaGuiLayers.CAMERA_OVERLAYS, new Live());
            LIVE.put(VanillaGuiLayers.CROSSHAIR, new Live());
        }
        if (refused) {
            return false;
        }
        long now = System.nanoTime();
        int nowMoment = HudState.moment(graphics), nowVitals = vitals();
        if (moment != nowMoment || vitals != nowVitals || !SNAPSHOT.lasts(now - at, Experimental.hudNanos())) {
            if (!Snapshot.possible()) {
                return false;
            }
            graphics.flush();
            at = now;
            moment = nowMoment;
            vitals = nowVitals;
            if (!take(all)) {
                return false;
            }
        }
        shown = 0;
        if (!hidden) {
            during(Pass.LIVE, graphics, layers);
            endLive();
        }
        SNAPSHOT.show(graphics, shown, SNAPSHOT.parts());
        return true;
    }

    /** Whether to draw a layer now. Asked right before each. */
    public static boolean wants(ResourceLocation next) {
        if (pass == Pass.ALL) {
            return true;
        }
        if (pass == Pass.LIVE) {
            endLive();
            current = LIVE.get(next);
            if (current == null) {
                return false;
            }
            int below = Math.max(shown, current.below);
            SNAPSHOT.show(drawing, shown, below);
            shown = below;
            Gui gui = Minecraft.getInstance().gui;
            gui.leftHeight = current.left;
            gui.rightHeight = current.right;
            return true;
        }
        hidden = false;
        // The one before it is complete. If there was trouble, the rest is of no use.
        if (SNAPSHOT.trouble() != null) {
            return false;
        }
        layer = next;
        Live live = LIVE.get(next);
        if (live == null) {
            begun = true;
            return true;
        }
        live.below = begun ? SNAPSHOT.cut(drawing) : SNAPSHOT.parts() - 1;
        begun = false;
        Gui gui = Minecraft.getInstance().gui;
        live.left = gui.leftHeight;
        live.right = gui.rightHeight;
        gui.leftHeight += live.addedLeft;
        gui.rightHeight += live.addedRight;
        return false;
    }

    /** If it reaches elsewhere than before, what is in the pictures has to make room for it. */
    private static void endLive() {
        if (current != null) {
            Gui gui = Minecraft.getInstance().gui;
            int left = gui.leftHeight - current.left, right = gui.rightHeight - current.right;
            if (left != current.addedLeft || right != current.addedRight) {
                current.addedLeft = left;
                current.addedRight = right;
                moment--;
            }
            current = null;
        }
    }

    private static boolean take(Consumer<GuiGraphics> all) {
        Gui gui = Minecraft.getInstance().gui;
        int left = gui.leftHeight, right = gui.rightHeight;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            layer = null;
            hidden = true;
            // Mods may draw before the first layer.
            begun = true;
            String result = SNAPSHOT.take(graphics -> during(Pass.PICTURE, graphics, all));
            if (result == null) {
                return true;
            }
            gui.leftHeight = left;
            gui.rightHeight = right;
            if (!Experimental.on()) {
                return false;
            }
            if (layer == null || LIVE.putIfAbsent(layer, new Live()) != null) {
                refused = true;
                RetainUI.LOGGER.info("The HUD is not shown from pictures: {}", result);
                return false;
            }
            RetainUI.LOGGER.info("The HUD layer {} is drawn in every frame: {}", layer, result);
        }
        return false;
    }

    private static void during(Pass now, GuiGraphics graphics, Consumer<GuiGraphics> what) {
        pass = now;
        drawing = graphics;
        try {
            what.accept(graphics);
        } finally {
            pass = Pass.ALL;
            drawing = null;
        }
    }

    /** What nobody wants to see late. */
    private static int vitals() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0 : Objects.hash(player.getHealth(), player.getAbsorptionAmount(), player.getFoodData().getFoodLevel(),
                player.getArmorValue(), player.experienceLevel, player.getInventory().getTimesChanged(), player.getVehicle());
    }
}
