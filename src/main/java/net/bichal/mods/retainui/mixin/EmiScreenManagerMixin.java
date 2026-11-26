package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.compat.EmiOverlayCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ends EMI's sidebar caching (see {@link EmiOverlayCache}) once the loop that
 * draws every sidebar in {@code EmiScreenManager#render} is done. Optional:
 * applies only when EMI is installed.
 */
@Pseudo
@Mixin(targets = "dev.emi.emi.screen.EmiScreenManager", remap = false)
public abstract class EmiScreenManagerMixin {

    @Inject(method = "render",
            at = @At(value = "INVOKE",
                    target = "Ldev/emi/emi/screen/EmiScreenManager;renderLastHoveredCraftable(Ldev/emi/emi/runtime/EmiDrawContext;IIFLdev/emi/emi/screen/EmiScreenBase;)V"),
            require = 0)
    private static void retainui$afterSidebars(@Coerce Object context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        EmiOverlayCache.afterPanels(context);
    }
}
