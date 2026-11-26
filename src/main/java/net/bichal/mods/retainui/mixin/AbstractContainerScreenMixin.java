package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces a container screen's background panel ({@code renderBg}) only for
 * screen classes registered with {@link ContainerScreenBridge}; every other
 * screen keeps vanilla's. {@code renderBg} is abstract, so the hook sits on its
 * one call site, at the end of {@code renderBackground}, after the dimmed
 * world backdrop has been drawn.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Inject(method = "renderBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"),
            cancellable = true)
    private void retainui$replaceBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (ContainerScreenBridge.renderStasisBackground((AbstractContainerScreen<?>) (Object) this)) {
            ci.cancel();
        }
    }
}
