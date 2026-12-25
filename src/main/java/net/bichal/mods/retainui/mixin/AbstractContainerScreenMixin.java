package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.bichal.mods.retainui.experimental.MouseFollower;
import net.bichal.mods.retainui.render.SlotGrid;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin implements MouseFollower {

    @Shadow
    @Final
    protected AbstractContainerMenu menu;
    @Shadow
    protected Slot hoveredSlot;
    @Unique
    private Slot retainui$hovered;

    @Shadow
    private boolean isHovering(Slot slot, double mouseX, double mouseY) {
        throw new AssertionError();
    }

    /** Skips {@code renderBg} where it is called: it is abstract, so there is nothing to inject into. */
    @WrapWithCondition(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private boolean retainui$ownBackground(AbstractContainerScreen<?> screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        return !ContainerScreenBridge.render(screen, graphics, partialTick, mouseX, mouseY);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void retainui$beginFrame(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo callback) {
        SlotGrid.beginFrame();
        retainui$hovered = retainui$slotAt(mouseX, mouseY);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V"))
    private void retainui$slot(AbstractContainerScreen<?> screen, GuiGraphics graphics, Slot slot, Operation<Void> original) {
        SlotGrid.draw(screen, graphics, slot, retainui$hovered, (to, each) -> original.call(screen, to, each));
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void retainui$removed(CallbackInfo callback) {
        SlotGrid.close();
    }

    @Override
    public void retainui$follow(int mouseX, int mouseY) {
        hoveredSlot = retainui$slotAt(mouseX, mouseY);
    }

    /** The last one, as vanilla. */
    @Unique
    private Slot retainui$slotAt(int mouseX, int mouseY) {
        Slot found = null;
        for (Slot slot : menu.slots) {
            if (slot.isActive() && isHovering(slot, mouseX, mouseY)) {
                found = slot;
            }
        }
        return found;
    }
}
