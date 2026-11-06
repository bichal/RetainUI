package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels vanilla's {@code renderBg} only for screen classes that have
 * registered a Stasis background via {@link ContainerScreenBridge} — every
 * other container screen (nothing registered yet; see that class's Javadoc)
 * falls through to vanilla's own {@code renderBg} unchanged. Conditional,
 * opt-in cancellation rather than a blanket one: a blanket cancel would leave
 * every container screen RetainUI has not reimplemented with no background
 * panel at all, which the spec's "graceful fallback" resilience requirement
 * rules out.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void retainui$maybeReplaceBackground(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (ContainerScreenBridge.hasStasisBackground(self)) {
            ContainerScreenBridge.renderStasisBackground(self);
            ci.cancel();
        }
    }
}
