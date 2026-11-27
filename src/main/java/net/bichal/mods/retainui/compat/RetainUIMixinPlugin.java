package net.bichal.mods.retainui.compat;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Leaves out the mixins that touch OpenGL state or the frame when a mod renders the game
 * some other way (see {@link ModCompat}), and the JEI and EMI mixins when those mods
 * are not installed.
 */
public final class RetainUIMixinPlugin implements IMixinConfigPlugin {

    /** Mods that replace or move the GUI's rendering. */
    static final Set<String> RENDERERS = Set.of("vulkanmod", "blaze4d", "vivecraft");

    private static final String PACKAGE = "net.bichal.mods.retainui.mixin.";
    private static final Set<String> RENDERING = Set.of(
            "GlStateManagerMixin", "GameRendererMixin", "GuiGraphicsMixin", "ScreenMixin",
            "BufferUploaderMixin", "VertexBufferMixin");

    private boolean otherRenderer;
    private boolean jei;
    private boolean emi;
    private boolean journeymap;

    @Override
    public void onLoad(String mixinPackage) {
        otherRenderer = RENDERERS.stream().anyMatch(RetainUIMixinPlugin::loaded);
        jei = loaded("jei");
        emi = loaded("emi");
        journeymap = loaded("journeymap");
    }

    static boolean loaded(String modId) {
        LoadingModList list = LoadingModList.get();
        return list != null && list.getModFileById(modId) != null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.startsWith(PACKAGE) ? mixinClassName.substring(PACKAGE.length()) : mixinClassName;
        if (otherRenderer && RENDERING.contains(name)) {
            return false;
        }
        if (name.startsWith("Jei")) {
            return jei;
        }
        if (name.startsWith("Emi")) {
            return emi;
        }
        if (name.startsWith("Journeymap")) {
            return journeymap;
        }
        return true;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
