package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.cache.MenuBackdrop;
import net.bichal.mods.retainui.cache.ScreenCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Any screen: its widgets are cached by {@link ScreenCache}, and the blurred
 * backdrop of a menu over the paused game by {@link MenuBackdrop}. Container
 * screens draw their widgets in their own {@code render} (see
 * {@code AbstractContainerScreenMixin}).
 */
@Mixin(Screen.class)
public abstract class ScreenMixin {

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/Renderable;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void retainui$cacheWidget(Renderable renderable, GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                      Operation<Void> original) {
        if (!ScreenCache.widget((Screen) (Object) this, graphics, mouseX, mouseY)) {
            original.call(renderable, graphics, mouseX, mouseY, partialTick);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void retainui$endWidgets(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ScreenCache.endWidgets((Screen) (Object) this, graphics);
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void retainui$keptBackdrop(float partialTick, CallbackInfo ci) {
        if (MenuBackdrop.reuse()) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            ci.cancel();
        }
    }

    @Inject(method = "renderBlurredBackground", at = @At("RETURN"))
    private void retainui$keepBackdrop(float partialTick, CallbackInfo ci) {
        MenuBackdrop.blurred();
    }
}
