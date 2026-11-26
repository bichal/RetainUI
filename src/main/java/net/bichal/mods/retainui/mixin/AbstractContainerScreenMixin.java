package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.bichal.mods.retainui.cache.ScreenCache;
import net.bichal.mods.retainui.cache.SlotGridCache;
import net.bichal.mods.retainui.render.ContainerScreenBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Container screens:
 * <ul>
 *   <li>the background panel ({@code renderBg}) is replaced only for screen classes registered
 *       with {@link ContainerScreenBridge}; {@code renderBg} is abstract, so the hook sits on its
 *       one call site, at the end of {@code renderBackground};</li>
 *   <li>the slots' items are cached by {@link SlotGridCache}: each {@code renderSlot} call in
 *       {@code render} (which reaches a subclass's override too) is skipped while the cached
 *       image is reused; slots with an animated item, then the hovered slot's highlight, are
 *       drawn after the image;</li>
 *   <li>the panel ({@code renderBackground}), the widgets and the labels are each cached by
 *       {@link ScreenCache}.</li>
 * </ul>
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Shadow
    protected boolean isQuickCrafting;
    @Shadow
    private ItemStack draggingItem;

    @Unique
    private boolean retainui$slotsStarted;

    @Shadow
    protected abstract void renderSlot(GuiGraphics guiGraphics, Slot slot);

    @Shadow
    protected abstract void renderSlotHighlight(GuiGraphics guiGraphics, Slot slot, int mouseX, int mouseY, float partialTick);

    @Inject(method = "renderBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"),
            cancellable = true)
    private void retainui$replaceBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (ContainerScreenBridge.renderStasisBackground((AbstractContainerScreen<?>) (Object) this)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void retainui$cachePanel(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY,
                                     float partialTick, Operation<Void> original) {
        if (!ScreenCache.beginPanel(screen, graphics, mouseX, mouseY)) {
            original.call(screen, graphics, mouseX, mouseY, partialTick);
        }
        ScreenCache.endPanel(graphics, mouseX, mouseY);
    }

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/Renderable;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void retainui$cacheWidget(Renderable renderable, GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                      Operation<Void> original) {
        if (!ScreenCache.widget((AbstractContainerScreen<?>) (Object) this, graphics, mouseX, mouseY)) {
            original.call(renderable, graphics, mouseX, mouseY, partialTick);
        }
    }

    @Inject(method = "render",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableDepthTest()V", ordinal = 0))
    private void retainui$endWidgets(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ScreenCache.endWidgets((AbstractContainerScreen<?>) (Object) this, graphics);
    }

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void retainui$cacheLabels(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY,
                                      Operation<Void> original, @Local(argsOnly = true) float partialTick) {
        // the slots end here
        retainui$slotsStarted = false;
        SlotGridCache.afterSlots(graphics);
        for (Slot slot : SlotGridCache.liveSlots()) {
            renderSlot(graphics, slot);
        }
        for (Slot slot : SlotGridCache.highlights()) {
            renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
        }
        if (!ScreenCache.beginLabels(screen, graphics, mouseX, mouseY)) {
            original.call(screen, graphics, mouseX, mouseY);
            ScreenCache.endLabels(graphics);
        }
    }

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V"))
    private void retainui$cacheSlot(AbstractContainerScreen<?> screen, GuiGraphics graphics, Slot slot, Operation<Void> original) {
        retainui$startSlots(graphics);
        if (!SlotGridCache.skipSlot(slot)) {
            original.call(screen, graphics, slot);
        }
    }

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;IIF)V"))
    private void retainui$deferHighlight(AbstractContainerScreen<?> screen, GuiGraphics graphics, Slot slot,
                                         int mouseX, int mouseY, float partialTick, Operation<Void> original) {
        retainui$startSlots(graphics);
        if (!SlotGridCache.deferHighlight(slot)) {
            original.call(screen, graphics, slot, mouseX, mouseY, partialTick);
        }
    }

    @Unique
    private void retainui$startSlots(GuiGraphics graphics) {
        if (!retainui$slotsStarted) {
            retainui$slotsStarted = true;
            SlotGridCache.beforeSlots(graphics, (AbstractContainerScreen<?>) (Object) this,
                    isQuickCrafting || !draggingItem.isEmpty());
        }
    }
}
