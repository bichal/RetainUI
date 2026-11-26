package net.bichal.mods.retainui.compat;

import com.mojang.logging.LogUtils;
import net.bichal.mods.retainui.cache.ChangeTracker;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where RetainUI steps aside:
 * <ul>
 *   <li><b>the whole game</b>, when a mod replaces OpenGL with another graphics API (VulkanMod)
 *       or draws the GUI somewhere else (Vivecraft): every cache works on OpenGL framebuffers
 *       and would not work there; RetainUI's own HUD rows are still drawn;</li>
 *   <li><b>the HUD and screen caches</b>, when a mod already caches the GUI (Exordium): two
 *       caches stacked would only add a copy;</li>
 *   <li><b>one mod</b>, listed in the config, or caught at runtime drawing around a cache (binding
 *       a framebuffer straight through OpenGL instead of {@code GlStateManager}, so what it drew
 *       missed the image): its HUD layers, screens, overlays and items are drawn as usual.</li>
 * </ul>
 * A mod is known by the jar its classes come from (screens) or by its namespace (HUD layers, items).
 */
public final class ModCompat {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Mods that replace or move the GUI's rendering: no cache can work. */
    private static final Map<String, String> RENDERERS = Map.of(
            "vulkanmod", "renders with Vulkan instead of OpenGL",
            "blaze4d", "renders with Vulkan instead of OpenGL",
            "vivecraft", "draws the GUI into its own framebuffers for VR");
    /** Mods that cache the GUI themselves. */
    private static final Map<String, String> GUI_CACHES = Map.of(
            "exordium", "already caches the HUD and screens");

    @Nullable
    private static final String renderer = findLoaded(RetainUIMixinPlugin.RENDERERS);
    @Nullable
    private static final String guiCache = findLoaded(GUI_CACHES.keySet());
    private static boolean announced;
    private static boolean framebuffersBroken;

    private static final Set<String> BASE = Set.of("minecraft", "neoforge");
    private static final Set<String> caught = ConcurrentHashMap.newKeySet();
    private static List<? extends String> listSource = List.of();
    private static Set<String> listed = Set.of();
    @Nullable
    private static Map<String, String> modOfModule;
    private static final ClassValue<String> MOD_OF_CLASS = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            String module = type.getModule().getName();
            String mod = module == null ? null : modules().get(module);
            return mod == null ? "" : mod;
        }
    };

    private ModCompat() {
    }

    /** True if the caches may run at all this frame. */
    public static boolean cachesEnabled() {
        announce();
        return renderer == null && !framebuffersBroken;
    }

    /** True if the HUD and screen caches may run: no other GUI cache is installed. */
    public static boolean guiCachesEnabled() {
        return cachesEnabled() && guiCache == null;
    }

    /** True if RetainUI may cache what the mod {@code namespace} draws. */
    public static boolean allowed(String namespace) {
        if (namespace.isEmpty()) {
            return true;
        }
        List<? extends String> source = RetainUIConfig.DISABLED_MODS.get();
        if (source != listSource) {
            listSource = source;
            listed = Set.copyOf(source);
        }
        return !listed.contains(namespace) && !caught.contains(namespace);
    }

    /** As {@link #allowed(String)}, and {@code part} (a HUD layer, a screen class) was not caught on its own. */
    public static boolean allowed(String namespace, String part) {
        return allowed(namespace) && !caught.contains(part);
    }

    /** True if RetainUI may cache {@code screen}'s parts: it comes from a mod that is allowed. */
    public static boolean allowed(Screen screen) {
        return guiCachesEnabled() && allowed(modOf(screen.getClass()), screen.getClass().getName());
    }

    /** True if the screen on display may be cached (no screen: true). */
    public static boolean screenAllowed() {
        Screen screen = Minecraft.getInstance().screen;
        return screen == null ? guiCachesEnabled() : allowed(screen);
    }

    /** The mod a class comes from, or "" if unknown (a library). */
    public static String modOf(Class<?> type) {
        return MOD_OF_CLASS.get(type);
    }

    /**
     * Something drew around a cache: its drawing went to the screen behind the image, so it
     * would flicker or vanish on frames the image is reused. The mod it comes from is left
     * alone for the session; if that is Minecraft or NeoForge itself (another mod changed how a
     * vanilla part draws, and it can't be told which), only that {@code part} is.
     */
    public static void caught(String namespace, String part, String what) {
        if (!RetainUIConfig.AUTO_DISABLE.get()) {
            return;
        }
        boolean base = namespace.isEmpty() || BASE.contains(namespace);
        String key = base ? part : namespace;
        if (!caught.add(key)) {
            return;
        }
        LOGGER.warn("RetainUI: {} drew around the {} cache (it bound a framebuffer directly), so it would not show "
                + "while the cached image is reused. RetainUI leaves {} alone for this session{}.", base ? part : namespace,
                what, key, base ? "" : "; add it to disabledMods to make it permanent");
        ChangeTracker.invalidateAll();
    }

    /** Offscreen framebuffers can't be created on this driver: every cache stays off. */
    public static void framebuffersUnavailable(Throwable cause) {
        if (!framebuffersBroken) {
            framebuffersBroken = true;
            LOGGER.error("RetainUI: could not create an offscreen image on this graphics driver; the caches are off.", cause);
        }
    }

    private static void announce() {
        if (announced) {
            return;
        }
        announced = true;
        if (renderer != null) {
            LOGGER.warn("RetainUI: {} {}; the caches are off, only RetainUI's HUD rows are drawn.",
                    renderer, RENDERERS.get(renderer));
        } else if (guiCache != null) {
            LOGGER.warn("RetainUI: {} {}; RetainUI's HUD and screen caches are off.", guiCache, GUI_CACHES.get(guiCache));
        }
    }

    @Nullable
    private static String findLoaded(Set<String> ids) {
        for (String id : ids) {
            if (RetainUIMixinPlugin.loaded(id)) {
                return id;
            }
        }
        return null;
    }

    private static Map<String, String> modules() {
        Map<String, String> map = modOfModule;
        if (map == null) {
            map = new HashMap<>();
            for (IModFileInfo file : ModList.get().getModFiles()) {
                if (!file.getMods().isEmpty()) {
                    map.putIfAbsent(file.getFile().getSecureJar().name(), file.getMods().get(0).getModId());
                }
            }
            modOfModule = map;
        }
        return map;
    }
}
