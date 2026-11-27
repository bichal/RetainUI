package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.config.RetainUIConfig.LayerRule;
import net.bichal.mods.retainui.config.RetainUIConfig.Limit;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Splits the HUD into groups of GUI layers, each cached in its own offscreen
 * image with its own refresh limiter, so an expensive or fast-changing element
 * (a minimap, the F3 screen) is redrawn on its own schedule without dragging
 * the rest of the HUD with it, and a static one is not redrawn at all until it
 * changes.
 *
 * <p>Groups: vanilla layers, the F3 screen, every other mod's layer, and one
 * per layer rule (see {@link RetainUIConfig}), for a layer or a whole mod. On
 * a frame where a group is due, its layers draw into its image; on the frames
 * in between they are skipped.
 * Every image is composited at the end of the GUI pass, in the order its first
 * layer comes in, so the screen looks the same on both kinds of frame. Live
 * layers draw straight to the screen, beneath the cached images.
 *
 * <p>Each group's limit is stretched while something covers the HUD (see
 * {@link ScreenScope}), and each image can be smaller than the window (see
 * {@link Resolution}).
 *
 * <p>A group that is due is first checked for changes ({@link FrameProbe}): its
 * layers draw without being drawn, and the group is redrawn on the next frame
 * only if what they drew differs from what its image holds (see {@link ChangeCheck}).
 *
 * <p>Refreshes are spread over frames: once enough groups refreshed in a frame,
 * another group that is merely due (not invalidated by a state change) waits
 * for the next frame, so the minimap, the vanilla HUD and the rest don't all
 * redraw in the same frame and make it a slow one.
 *
 * <p>A skipped layer still claims the row height it claimed when last drawn
 * ({@code Gui.leftHeight}/{@code rightHeight}), so a layer stacked above it
 * lands where it would without the cache.
 */
public final class HudCache {

    private static final HudCache INSTANCE = new HudCache();
    private static final int MAX_DEFERRED_FRAMES = 3;
    /** JourneyMap's minimap, drawn from HUD events rather than a layer: cached as this layer. */
    public static final ResourceLocation JOURNEYMAP_MINIMAP = ResourceLocation.fromNamespaceAndPath("journeymap", "minimap");
    private static final ResourceLocation OWN_ROWS = ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "hud_rows");

    private static final class Group {
        final Refresher refresher = new Refresher();
        final ChangeCheck changes = new ChangeCheck();
        final CaptureTarget target;
        final Resolution resolution;
        boolean seen;
        boolean refreshing;
        boolean checking;
        int deferred;

        Group(String name, Limit limit) {
            this(name, limit.mode().get(), limit.maxFps().get(), limit.resolution().get(), 0, true);
        }

        Group(String name, RefreshMode mode, int maxFps, Resolution resolution, int minFps, boolean checks) {
            target = new CaptureTarget(name);
            refresher.configure(mode, maxFps, minFps);
            changes.enable(checks);
            this.resolution = resolution;
        }

        boolean live() {
            return refresher.mode() == RefreshMode.LIVE;
        }

        void release() {
            target.release();
            changes.reset();
        }
    }

    private boolean active;
    private List<Object> configSnapshot = List.of();

    private final List<Group> groups = new ArrayList<>();
    private Group vanilla;
    private Group debug;
    private Group mods;
    private Group live;
    private final Map<ResourceLocation, Group> ruled = new HashMap<>();
    private final Map<String, Group> ruledMods = new HashMap<>();
    private final Map<ResourceLocation, Group> groupOfLayer = new HashMap<>();

    private final List<Group> drawOrder = new ArrayList<>();
    private final Map<ResourceLocation, int[]> heightDeltas = new HashMap<>();
    private int slowdown = 1;
    private int refreshesThisFrame;
    private int leftBefore;
    private int rightBefore;
    /** The group whose layer is being fingerprinted (checked or drawn into its image). */
    private Group watched;

    private HudCache() {
    }

    /** True if any HUD image was drawn again this frame (or the HUD was drawn uncached). */
    public boolean refreshedThisFrame() {
        return !active || refreshesThisFrame > 0;
    }

    public static HudCache get() {
        return INSTANCE;
    }

    /** Start of the GUI pass. */
    public void beginFrame() {
        HudPicker.beginFrame();
        active = RetainUIConfig.HUD_CACHE.get() && ModCompat.guiCachesEnabled();
        if (!active) {
            releaseAll();
            configSnapshot = List.of();
            return;
        }
        reloadConfigIfChanged();
        slowdown = ScreenScope.slowdown();
        drawOrder.clear();
        refreshesThisFrame = 0;
        for (Group group : groups) {
            group.seen = false;
        }
    }

    /**
     * Before a layer draws. Returns true if the layer must be skipped because
     * its group's image is reused this frame.
     */
    public boolean beforeLayer(ResourceLocation layer, GuiGraphics graphics, Gui gui) {
        if (HudPicker.picking()) {
            // picking a layer on screen: every layer is drawn as is, and measured
            CaptureTarget.unbind(graphics);
            graphics.flush();
            HudPicker.beginLayer(layer);
            return false;
        }
        if (!active) {
            return false;
        }
        Group group = groupOf(layer);
        if (group.live()) {
            CaptureTarget.unbind(graphics);
            return false;
        }
        if (group == debug && !Minecraft.getInstance().getDebugOverlay().showDebugScreen()) {
            CaptureTarget.unbind(graphics);
            if (!group.seen) {
                group.release(); // nothing to draw: don't keep a window-sized image around
            }
            return false;
        }
        if (!group.seen) {
            group.seen = true;
            drawOrder.add(group);
            long now = Util.getNanos();
            boolean valid = group.target.isValid(group.resolution);
            group.refreshing = false;
            group.checking = false;
            if (group.refresher.due(now, slowdown) || !valid) {
                if (group.changes.check(valid, group.refresher)) {
                    group.checking = true;
                    group.refresher.refreshed(now);
                } else if (valid && !group.refresher.urgent() && overBudget(group)) {
                    group.changes.redraw(); // another group took this frame: next frame
                } else {
                    group.refreshing = true;
                }
            }
            if (group.refreshing) {
                group.deferred = 0;
                refreshesThisFrame++;
                group.target.clear(graphics, group.resolution);
                group.refresher.refreshed(now);
            }
        }
        if (group.checking) {
            CaptureTarget.unbind(graphics);
            graphics.flush();
            FrameProbe.start(true);
            watched = group;
            heightDeltas.remove(layer);
            leftBefore = gui.leftHeight;
            rightBefore = gui.rightHeight;
            return false;
        }
        if (!group.refreshing) {
            int[] delta = heightDeltas.get(layer);
            if (delta != null) {
                gui.leftHeight += delta[0];
                gui.rightHeight += delta[1];
            }
            return true;
        }
        heightDeltas.remove(layer);
        group.target.bind(graphics);
        FrameProbe.start(false);
        watched = group;
        leftBefore = gui.leftHeight;
        rightBefore = gui.rightHeight;
        return false;
    }

    /**
     * True if {@code group} should wait for a later frame because enough groups
     * refreshed this one. A group waits at most {@link #MAX_DEFERRED_FRAMES}
     * frames, so a busy frame never starves it.
     */
    private boolean overBudget(Group group) {
        int budget = RetainUIConfig.REFRESHES_PER_FRAME.get();
        if (budget <= 0 || refreshesThisFrame < budget || group.deferred >= MAX_DEFERRED_FRAMES) {
            return false;
        }
        group.deferred++;
        return true;
    }

    /** After a layer drew: if it drew into an image, records the row height it claimed. */
    public void afterLayer(ResourceLocation layer, GuiGraphics graphics, Gui gui) {
        if (HudPicker.picking()) {
            graphics.flush();
            HudPicker.endLayer();
            return;
        }
        boolean wasCapturing = CaptureTarget.isCapturing();
        stopWatching(graphics);
        if (CaptureTarget.checkBypassed()) {
            // what it drew went to the screen behind the image: from now on it is drawn live
            ModCompat.caught(layer.getNamespace(), layer.toString(), "HUD");
            groupOfLayer.clear();
        }
        if (wasCapturing) {
            int left = gui.leftHeight - leftBefore;
            int right = gui.rightHeight - rightBefore;
            if (left != 0 || right != 0) {
                heightDeltas.put(layer, new int[]{left, right});
            }
        }
        // back to the screen: what other mods draw between layers (JourneyMap's minimap,
        // waypoint labels) must not land in this layer's image
        CaptureTarget.unbind(graphics);
    }

    /** End of the GUI pass: back to the screen, then every image in layer order. */
    public void endFrame(GuiGraphics graphics) {
        if (!active) {
            return;
        }
        stopWatching(graphics);
        CaptureTarget.unbind(graphics);
        for (Group group : drawOrder) {
            if (group.checking && group.changes.changed()) {
                group.refresher.force();
            } else if (group.refreshing) {
                group.changes.captured();
            }
            group.target.composite(graphics);
        }
    }

    private void stopWatching(GuiGraphics graphics) {
        if (watched != null) {
            graphics.flush();
            watched.changes.add(FrameProbe.stop());
            watched = null;
        }
    }

    private Group groupOf(ResourceLocation layer) {
        Group group = groupOfLayer.get(layer);
        if (group == null) {
            if (!ModCompat.allowed(layer.getNamespace(), layer.toString())) {
                group = live;
            } else {
                group = ruled.get(layer);
            }
            if (group == null) {
                group = ruledMods.get(layer.getNamespace());
            }
            if (group == null) {
                if (layer.equals(VanillaGuiLayers.DEBUG_OVERLAY)) {
                    group = debug;
                } else if (layer.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || layer.equals(OWN_ROWS)) {
                    group = vanilla;
                } else {
                    group = mods;
                }
            }
            groupOfLayer.put(layer, group);
        }
        return group;
    }

    private void reloadConfigIfChanged() {
        List<Object> snapshot = List.of(
                limitValues(RetainUIConfig.VANILLA), limitValues(RetainUIConfig.DEBUG), limitValues(RetainUIConfig.MODS),
                RetainUIConfig.LAYER_RULES.get(), RetainUIConfig.DISABLED_MODS.get());
        if (snapshot.equals(configSnapshot)) {
            return;
        }
        configSnapshot = snapshot;
        releaseAll();
        groups.clear();
        ruled.clear();
        ruledMods.clear();
        groupOfLayer.clear();
        heightDeltas.clear();
        vanilla = add(new Group("HUD/vanilla", RetainUIConfig.VANILLA));
        debug = add(new Group("HUD/F3", RetainUIConfig.DEBUG));
        mods = add(new Group("HUD/mods", RetainUIConfig.MODS));
        live = add(new Group("HUD/live", RefreshMode.LIVE, 1, Resolution.FULL, 0, true));
        for (String entry : RetainUIConfig.LAYER_RULES.get()) {
            LayerRule rule = LayerRule.parse(entry);
            if (rule != null) {
                Group group = add(new Group("HUD/" + (rule.layer() != null ? rule.layer() : rule.namespace() + ":*"),
                        rule.mode(), rule.maxFps(), rule.resolution(), rule.minFps(), rule.checks()));
                if (rule.layer() != null) {
                    ruled.put(rule.layer(), group);
                } else {
                    ruledMods.put(rule.namespace(), group);
                }
            }
        }
        ChangeTracker.invalidateAll();
    }

    private static List<Object> limitValues(Limit limit) {
        return List.of(limit.mode().get(), limit.maxFps().get(), limit.resolution().get());
    }

    private Group add(Group group) {
        groups.add(group);
        return group;
    }

    private void releaseAll() {
        for (Group group : groups) {
            group.release();
        }
    }
}
