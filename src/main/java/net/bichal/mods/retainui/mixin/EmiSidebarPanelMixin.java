package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.compat.EmiOverlayCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips an EMI sidebar while its cached image is reused (see {@link EmiOverlayCache}). */
@Pseudo
@Mixin(targets = "dev.emi.emi.screen.EmiScreenManager$SidebarPanel", remap = false)
public abstract class EmiSidebarPanelMixin {

    @Inject(method = "render(Ldev/emi/emi/runtime/EmiDrawContext;IIF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void retainui$cachedSidebar(@Coerce Object context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (EmiOverlayCache.beforePanel(context, mouseX, mouseY)) {
            ci.cancel();
        }
    }
}
