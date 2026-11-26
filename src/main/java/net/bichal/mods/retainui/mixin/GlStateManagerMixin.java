package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.retainui.cache.CaptureTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_ZERO;

/**
 * While the HUD is drawn into its cache, alpha is blended "over"
 * ({@code ONE, ONE_MINUS_SRC_ALPHA}) instead of being overwritten, so a
 * translucent element drawn on top of an opaque one keeps the pixel opaque.
 * Color blending is left exactly as each layer asks.
 */
@Mixin(GlStateManager.class)
public abstract class GlStateManagerMixin {

    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOver(int srcFactor, int dstFactor, CallbackInfo ci) {
        if (CaptureTarget.isCapturing()) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }

    @Inject(method = "_blendFuncSeparate", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOverSeparate(int srcFactor, int dstFactor, int srcFactorAlpha, int dstFactorAlpha, CallbackInfo ci) {
        if (CaptureTarget.isCapturing() && srcFactorAlpha == GL_ONE && dstFactorAlpha == GL_ZERO) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }
}
