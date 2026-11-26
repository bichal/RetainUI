package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.cache.PausedWorld;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Reuses the last world frame while the game is paused behind a menu (see {@link PausedWorld}). */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @WrapOperation(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
    private void retainui$reusePausedWorld(GameRenderer renderer, DeltaTracker deltaTracker, Operation<Void> original) {
        if (PausedWorld.reuse()) {
            return;
        }
        original.call(renderer, deltaTracker);
        PausedWorld.rendered();
    }
}
