package net.bichal.mods.retainui.render;

import net.bichal.mods.retainui.hud.ArmorWidget;
import net.bichal.mods.retainui.hud.ChatOverlayWidget;
import net.bichal.mods.retainui.hud.ExperienceWidget;
import net.bichal.mods.retainui.hud.FoodWidget;
import net.bichal.mods.retainui.hud.HealthWidget;
import net.bichal.mods.retainui.hud.HotbarWidget;
import net.bichal.mods.retainui.text.MinecraftGlyphBaker;
import net.bichal.mods.stasis.api.StasisApi;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.bichal.mods.stasis.render.StasisRenderer;
import net.bichal.mods.stasis.tree.StasisGroup;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Owns the single HUD-wide {@link StasisRenderer} RetainUI replaces vanilla's
 * {@code Gui} with. Two meshes — {@link #MESH_VANILLA_ICONS} (the GUI sprite
 * atlas: health/armor/food/xp/hotbar) and {@link #MESH_TEXT} (the font
 * texture: the chat overlay) — each bound to its own texture, each one draw
 * call once clean.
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
    public static final String MESH_TEXT = "text";
    private static final int CHAT_MAX_CHARS_PER_LINE = 80;

    private static RetainUIRenderer instance;

    private final Map<String, QuadMesh> meshes = new LinkedHashMap<>();
    private final StasisRenderer renderer;
    private StasisGroup hudRoot;
    private ChatOverlayWidget chatOverlay;

    private RetainUIRenderer() {
        createMeshes(meshes);
        renderer = new StasisRenderer(meshes);
    }

    public static RetainUIRenderer get() {
        if (instance == null) {
            instance = new RetainUIRenderer();
        }
        return instance;
    }

    private static void createMeshes(Map<String, QuadMesh> target) {
        target.put(MESH_VANILLA_ICONS, new QuadMesh(QuadMesh.DYNAMIC, IconAtlas::bindAtlasTexture));
        target.put(MESH_TEXT, new QuadMesh(QuadMesh.DYNAMIC, RetainUIRenderer::bindFontTexture));
    }

    private static void bindFontTexture() {
        Minecraft.getInstance().getTextureManager().getTexture(MinecraftGlyphBaker.fontTexture()).bind();
    }

    /** Builds (or rebuilds) the HUD tree: vanilla widgets first, then every registered extension. */
    public void buildHudRoot() {
        if (hudRoot != null) {
            renderer.removeRoot(hudRoot);
        }
        QuadMesh icons = renderer.mesh(MESH_VANILLA_ICONS);
        QuadMesh text = renderer.mesh(MESH_TEXT);
        int vpq = VertexFormat.VERTICES_PER_QUAD;
        int totalIconQuads = HealthWidget.MAX_QUADS + ArmorWidget.MAX_QUADS + FoodWidget.MAX_QUADS
                + ExperienceWidget.MAX_QUADS + HotbarWidget.MAX_QUADS;
        // Reserve capacity for every known widget's vertex range up front: each
        // widget's firstVertex below must already fall inside live GPU storage
        // the first time it rebakes, so this has to run before any widget is
        // constructed, not after.
        icons.ensureQuadCapacity(totalIconQuads);
        text.ensureQuadCapacity(ChatOverlayWidget.MAX_VISIBLE_LINES * CHAT_MAX_CHARS_PER_LINE);

        HudRootImpl root = new HudRootImpl();
        int[] cursor = {0}; // next free vertex offset into `icons`

        HealthWidget health = new HealthWidget(icons, advance(cursor, HealthWidget.MAX_QUADS, vpq));
        ArmorWidget armor = new ArmorWidget(icons, advance(cursor, ArmorWidget.MAX_QUADS, vpq));
        FoodWidget food = new FoodWidget(icons, advance(cursor, FoodWidget.MAX_QUADS, vpq));
        ExperienceWidget xp = new ExperienceWidget(icons, advance(cursor, ExperienceWidget.MAX_QUADS, vpq), ExperienceWidget.MAX_QUADS);
        HotbarWidget hotbar = new HotbarWidget(icons, advance(cursor, HotbarWidget.MAX_QUADS, vpq), HotbarWidget.MAX_QUADS);
        chatOverlay = new ChatOverlayWidget(text, 0, CHAT_MAX_CHARS_PER_LINE, MinecraftGlyphBaker.INSTANCE);

        root.addChild(health);
        root.addChild(armor);
        root.addChild(food);
        root.addChild(xp);
        root.addChild(hotbar);
        root.addChild(chatOverlay);
        root.health = health;
        root.armor = armor;
        root.food = food;
        root.xp = xp;
        root.hotbar = hotbar;
        root.chat = chatOverlay;

        // Third-party extensions own their own QuadMesh(es) for whatever they
        // bake (see StasisExtensionPoint's Javadoc) — RetainUI only owns the
        // tree position, never a shared byte range, so an extension mod can
        // never corrupt RetainUI's own meshes and vice versa.
        StasisApi.forEach((id, extension) -> {
            var node = extension.create(root);
            if (node != null) {
                root.addChild(node);
            }
        });

        hudRoot = root;
        renderer.addRoot(hudRoot);
    }

    /** Client tick: polls every bound Invalidator in the HUD tree, and refreshes the chat overlay's lines. Never allocates. */
    public void tick() {
        renderer.tick();
        if (chatOverlay != null) {
            chatOverlay.refreshLines();
        }
    }

    /** Called from {@code ClientEvents#onDrawReplacementLayers} ({@code RenderGuiEvent.Post}), after every vanilla layer (replaced or not) has rendered. */
    public void renderHud() {
        var window = Minecraft.getInstance().getWindow();
        renderer.renderFrame(window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    /** GL context loss / resize / resource reload: RetainUI's client event handlers call this. */
    public void reload() {
        renderer.reload(RetainUIRenderer::createMeshes);
        buildHudRoot();
    }

    /** Returns the current cursor value (a vertex offset) and advances it past {@code quads} more quads. */
    private static int advance(int[] cursor, int quads, int verticesPerQuad) {
        int firstVertex = cursor[0];
        cursor[0] += quads * verticesPerQuad;
        return firstVertex;
    }

    /**
     * Standard vanilla bottom-HUD layout, stable across Minecraft versions:
     * a 182px-wide hotbar centered on screen, the XP bar directly above it,
     * and the health/armor/food icon rows above that — health+armor on the
     * left (armor one row above health), food mirrored on the right. These
     * offsets are well-known vanilla convention, not pixel-verified in this
     * session (that needs an actual client window to compare against) --
     * see the open item about visual verification.
     */
    private static final class HudRootImpl extends StasisGroup {
        private HealthWidget health;
        private ArmorWidget armor;
        private FoodWidget food;
        private ExperienceWidget xp;
        private HotbarWidget hotbar;
        private ChatOverlayWidget chat;

        @Override
        protected void layoutChildren() {
            var window = Minecraft.getInstance().getWindow();
            int guiWidth = window.getGuiScaledWidth();
            int guiHeight = window.getGuiScaledHeight();
            setBounds(0, 0, guiWidth, guiHeight);

            int centerX = guiWidth / 2;
            int hotbarLeft = centerX - 91; // hotbar is 182px wide
            int hotbarRight = centerX + 91;

            hotbar.setBounds(hotbarLeft, guiHeight - 22, 182, 22);
            xp.setBounds(hotbarLeft, guiHeight - 29, 182, 5);
            health.setBounds(hotbarLeft, guiHeight - 39, 80, 9);
            armor.setBounds(hotbarLeft, guiHeight - 49, 80, 9);
            // FoodWidget draws right-to-left from its own x() (see its class
            // doc) -- its x() is the RIGHTMOST icon's position, mirroring
            // health's row on the other side of the hotbar.
            food.setBounds(hotbarRight - 9, guiHeight - 39, 80, 9);
            // Chat sits above the health/armor cluster, vanilla's left margin,
            // growing upward from its own baseline (see ChatOverlayWidget).
            int chatLineHeight = 9;
            int chatBlockHeight = ChatOverlayWidget.MAX_VISIBLE_LINES * chatLineHeight;
            chat.setBounds(4, guiHeight - 49 - 10 - chatBlockHeight, 320, chatBlockHeight);
        }
    }
}
