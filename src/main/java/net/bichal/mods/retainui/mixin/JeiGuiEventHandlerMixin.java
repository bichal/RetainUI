package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.compat.JeiOverlayCache;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wraps JEI's grid drawing ({@code GuiEventHandler#drawOverlayContents}: the
 * ingredient list and bookmarks) in {@link JeiOverlayCache}. Optional: applies
 * only when JEI is installed, and does nothing if JEI renames the method.
 */
@Pseudo
@Mixin(targets = "mezz.jei.gui.events.GuiEventHandler", remap = false)
public abstract class JeiGuiEventHandlerMixin {

    @Inject(method = "drawOverlayContents", at = @At("HEAD"), cancellable = true, require = 0)
    private void retainui$drawCachedGrids(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (JeiOverlayCache.get().begin(guiGraphics, mouseX, mouseY)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawOverlayContents", at = @At("RETURN"), require = 0)
    private void retainui$captureGrids(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci) {
        JeiOverlayCache.get().end(guiGraphics);
    }
}
