package net.bichal.mods.retainui.render;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.retainui.hud.ArmorWidget;
import net.bichal.mods.retainui.hud.ExperienceWidget;
import net.bichal.mods.retainui.hud.FoodWidget;
import net.bichal.mods.retainui.hud.HealthWidget;
import net.bichal.mods.retainui.hud.HotbarWidget;
import net.bichal.mods.stasis.api.StasisApi;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.render.StasisRenderer;
import net.bichal.mods.stasis.tree.StasisGroup;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Owns the single HUD-wide {@link StasisRenderer} RetainUI replaces vanilla's
 * {@code Gui} with. One mesh per logical HUD "layer" (vanilla icons share one
 * atlas, so in practice this is close to one draw call for the whole HUD once
 * everything is clean) — see {@link #MESH_VANILLA_ICONS}.
 *
 * <p>Built once at client setup, rebuilt on {@link #reload()} (resize / resource
 * reload / GL context loss). Third-party extensions registered via
 * {@link StasisApi#register} are folded into {@link #hudRoot} every rebuild, so
 * a mod loaded after RetainUI's own init still gets picked up on the next
 * reload — RetainUI's own resource-reload listener covers that case on first
 * join, not just alt-F3+T.
 */
public final class RetainUIRenderer {

    public static final String MESH_VANILLA_ICONS = "vanilla_icons";

    private static RetainUIRenderer instance;

    private final Map<String, QuadMesh> meshes = new LinkedHashMap<>();
    private final StasisRenderer renderer;
    private StasisGroup hudRoot;

    private RetainUIRenderer() {
        createMeshes();
        renderer = new StasisRenderer(meshes);
    }

    public static RetainUIRenderer get() {
        if (instance == null) {
            instance = new RetainUIRenderer();
        }
        return instance;
    }

    private void createMeshes() {
        meshes.put(MESH_VANILLA_ICONS, new QuadMesh(QuadMesh.DYNAMIC));
    }

    /** Builds (or rebuilds) the HUD tree: vanilla widgets first, then every registered extension. */
    public void buildHudRoot() {
        if (hudRoot != null) {
            renderer.removeRoot(hudRoot);
        }
        QuadMesh icons = renderer.mesh(MESH_VANILLA_ICONS);
        int vpq = net.bichal.mods.stasis.gpu.VertexFormat.VERTICES_PER_QUAD;
        int totalQuads = HealthWidget.MAX_QUADS + ArmorWidget.MAX_QUADS + FoodWidget.MAX_QUADS
                + ExperienceWidget.MAX_QUADS + HotbarWidget.MAX_QUADS;
        // Reserve capacity for every known vanilla-icon widget's vertex range up
        // front: each widget's firstVertex below must already fall inside live
        // GPU storage the first time it rebakes, so this has to run before any
        // widget is constructed, not after.
        icons.ensureQuadCapacity(totalQuads);

        HudRootImpl root = new HudRootImpl();
        int[] cursor = {0}; // next free vertex offset into `icons`

        root.addChild(new HealthWidget(icons, advance(cursor, HealthWidget.MAX_QUADS, vpq)));
        root.addChild(new ArmorWidget(icons, advance(cursor, ArmorWidget.MAX_QUADS, vpq)));
        root.addChild(new FoodWidget(icons, advance(cursor, FoodWidget.MAX_QUADS, vpq)));
        root.addChild(new ExperienceWidget(icons, advance(cursor, ExperienceWidget.MAX_QUADS, vpq), ExperienceWidget.MAX_QUADS));
        root.addChild(new HotbarWidget(icons, advance(cursor, HotbarWidget.MAX_QUADS, vpq), HotbarWidget.MAX_QUADS));

        // Third-party extensions own their own QuadMesh(es) for whatever they
        // bake (see StasisExtensionPoint's Javadoc) — RetainUI only owns the
        // tree position, never a shared byte range, so an extension mod can
        // never corrupt RetainUI's own vanilla-icon mesh and vice versa.
        StasisApi.forEach((id, extension) -> {
            var node = extension.create(root);
            if (node != null) {
                root.addChild(node);
            }
        });

        hudRoot = root;
        renderer.addRoot(hudRoot);
    }

    /** Client tick: polls every bound Invalidator in the HUD tree. Never allocates. */
    public void tick() {
        renderer.tick();
    }

    /** Render tick, after vanilla's HUD render has been cancelled (see {@code GuiMixin}). */
    public void renderHud() {
        renderer.renderFrame();
    }

    /** GL context loss / resize / resource reload: RetainUI's client event handlers call this. */
    public void reload() {
        renderer.reload(this::recreateMeshes);
        buildHudRoot();
    }

    /** Returns the current cursor value (a vertex offset) and advances it past {@code quads} more quads. */
    private static int advance(int[] cursor, int quads, int verticesPerQuad) {
        int firstVertex = cursor[0];
        cursor[0] += quads * verticesPerQuad;
        return firstVertex;
    }

    private void recreateMeshes(Map<String, QuadMesh> target) {
        target.clear();
        target.put(MESH_VANILLA_ICONS, new QuadMesh(QuadMesh.DYNAMIC));
    }

    private static final class HudRootImpl extends StasisGroup {
        @Override
        protected void layoutChildren() {
            // Vanilla HUD anchoring (bottom-left health/armor/food/xp, centered
            // hotbar) is screen-size dependent; recomputed only on LAYOUT dirty
            // (resize), never per frame for an unchanged window size.
            var window = Minecraft.getInstance().getWindow();
            int guiWidth = window.getGuiScaledWidth();
            int guiHeight = window.getGuiScaledHeight();
            setBounds(0, 0, guiWidth, guiHeight);
        }
    }
}
