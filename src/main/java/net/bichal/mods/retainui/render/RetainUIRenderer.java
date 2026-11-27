package net.bichal.mods.retainui.render;

import net.bichal.mods.retainui.hud.ArmorWidget;
import net.bichal.mods.retainui.hud.ExperienceWidget;
import net.bichal.mods.retainui.hud.FoodWidget;
import net.bichal.mods.retainui.hud.HealthWidget;
import net.bichal.mods.retainui.hud.HudGates;
import net.bichal.mods.stasis.api.SimpleQuadAllocator;
import net.bichal.mods.stasis.api.StasisApi;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.render.StasisRenderer;
import net.bichal.mods.stasis.tree.StasisGroup;
import net.bichal.mods.stasis.tree.StasisNode;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Owns the HUD-wide {@link StasisRenderer}: one mesh on the GUI sprite atlas
 * ({@link #MESH_HUD_ICONS}: health, armor, food and the XP bar), one draw call
 * once clean, plus whatever meshes third-party extensions bring.
 *
 * <p>The tree is built on the first client tick and rebuilt on every resource
 * reload (sprite UVs move, and extensions registered since then are picked up).
 * A window resize only re-lays it out.
 */
public final class RetainUIRenderer {

    public static final String MESH_HUD_ICONS = "hud_icons";

    private static RetainUIRenderer instance;

    private final Map<String, QuadMesh> meshes = new LinkedHashMap<>();
    private final StasisRenderer renderer;
    private StasisGroup hudRoot;
    private int lastWidth = -1;
    private int lastHeight = -1;

    private RetainUIRenderer() {
        meshes.put(MESH_HUD_ICONS, new QuadMesh(QuadMesh.DYNAMIC, IconAtlas::bindAtlasTexture));
        renderer = new StasisRenderer(meshes);
    }

    /** The client's renderer, created on first use (on the render thread: it allocates GL objects). */
    public static RetainUIRenderer get() {
        if (instance == null) {
            instance = new RetainUIRenderer();
        }
        return instance;
    }

    /** Builds (or rebuilds) the HUD tree: vanilla rows first, then every registered extension. */
    public void buildHudRoot() {
        if (hudRoot != null) {
            renderer.removeRoot(hudRoot);
        }
        SimpleQuadAllocator icons = new SimpleQuadAllocator(renderer.mesh(MESH_HUD_ICONS));
        HudRoot root = new HudRoot(
                new HealthWidget(icons.mesh(), icons.reserve(HealthWidget.QUADS)),
                new ArmorWidget(icons.mesh(), icons.reserve(ArmorWidget.QUADS)),
                new FoodWidget(icons.mesh(), icons.reserve(FoodWidget.QUADS)),
                new ExperienceWidget(icons.mesh(), icons.reserve(ExperienceWidget.QUADS)));

        // Extensions bake into their own QuadMesh(es) (see StasisExtensionPoint):
        // RetainUI only gives them a place in the tree, never a range of its mesh.
        StasisApi.forEach((id, extension) -> {
            StasisNode node = extension.create(root);
            if (node != null) {
                root.addChild(node);
            }
        });

        hudRoot = root;
        renderer.addRoot(root);
    }

    /** Client tick: refreshes which rows RetainUI draws, then polls every trigger in the tree. */
    public void tick() {
        HudGates.update();
        if (hudRoot == null) {
            buildHudRoot();
        }
        var window = Minecraft.getInstance().getWindow();
        int width = window.getGuiScaledWidth();
        int height = window.getGuiScaledHeight();
        if (width != lastWidth || height != lastHeight) {
            lastWidth = width;
            lastHeight = height;
            renderer.invalidateAll();
        }
        renderer.tick();
    }

    /** Draws the HUD tree; called from RetainUI's GUI layer, right above the food row. */
    public void renderHud() {
        var window = Minecraft.getInstance().getWindow();
        renderer.renderFrame(window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    /**
     * Where the HUD tree has content, in GUI pixels (x1, y1, x2, y2 into {@code out}), as
     * of the last {@link #renderHud}; false if it draws nothing.
     */
    public boolean drawnBounds(float[] out) {
        return renderer.drawnBounds(out);
    }

    /** Resource reload: sprites may have moved on the atlas, so the tree is rebuilt and re-baked. */
    public void onResourcesReloaded() {
        if (hudRoot != null) {
            buildHudRoot();
        }
    }

    /**
     * Vanilla's bottom-HUD layout (Gui#renderPlayerHealth, #renderExperienceBar):
     * the 182px hotbar centered at the bottom, the XP bar 29px from the bottom,
     * hearts 39px from the bottom on the left with armor one row above, and
     * food mirrored on the right.
     */
    private static final class HudRoot extends StasisGroup {
        private final HealthWidget health;
        private final ArmorWidget armor;
        private final FoodWidget food;
        private final ExperienceWidget xp;

        HudRoot(HealthWidget health, ArmorWidget armor, FoodWidget food, ExperienceWidget xp) {
            this.health = health;
            this.armor = armor;
            this.food = food;
            this.xp = xp;
            addChild(health);
            addChild(armor);
            addChild(food);
            addChild(xp);
        }

        @Override
        protected void layoutChildren() {
            var window = Minecraft.getInstance().getWindow();
            int guiWidth = window.getGuiScaledWidth();
            int guiHeight = window.getGuiScaledHeight();
            setBounds(0, 0, guiWidth, guiHeight);

            int left = guiWidth / 2 - 91;
            int right = guiWidth / 2 + 91;
            xp.setBounds(left, guiHeight - 29, 182, 5);
            health.setBounds(left, guiHeight - 39, 80, 9);
            armor.setBounds(left, guiHeight - 49, 80, 9);
            // Food fills right to left: x() is the rightmost icon.
            food.setBounds(right - 9, guiHeight - 39, 80, 9);
        }
    }
}
