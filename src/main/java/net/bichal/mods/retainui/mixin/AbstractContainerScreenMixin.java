package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Skips {@code renderBg} where it is called: it is abstract, so there is nothing to inject into. */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {

    @WrapWithCondition(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private boolean retainui$ownBackground(AbstractContainerScreen<?> screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        return !ContainerScreenBridge.render(screen, graphics, partialTick, mouseX, mouseY);
    }
}
