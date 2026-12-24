package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.bichal.mods.retainui.render.SlotGrid;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {

    /** Skips {@code renderBg} where it is called: it is abstract, so there is nothing to inject into. */
    @WrapWithCondition(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private boolean retainui$ownBackground(AbstractContainerScreen<?> screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        return !ContainerScreenBridge.render(screen, graphics, partialTick, mouseX, mouseY);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void retainui$beginFrame(CallbackInfo callback) {
        SlotGrid.beginFrame();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V"))
    private void retainui$slot(AbstractContainerScreen<?> screen, GuiGraphics graphics, Slot slot, Operation<Void> original) {
        SlotGrid.draw(screen, graphics, slot, (to, each) -> original.call(screen, to, each));
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void retainui$removed(CallbackInfo callback) {
        SlotGrid.close();
    }
}
