package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.experimental.ScreenSnapshot;
import net.bichal.mods.retainui.experimental.Snapshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/ClientHooks;drawScreen(Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void retainui$screen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float delta, Operation<Void> original) {
        ScreenSnapshot.draw(screen, graphics, mouseX, mouseY, delta,
                (to, elapsed) -> original.call(screen, to, mouseX, mouseY, elapsed));
    }

    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true)
    private void retainui$blur(float partialTick, CallbackInfo callback) {
        if (Snapshot.isTaking()) {
            Snapshot.blur();
            callback.cancel();
        }
    }
}
