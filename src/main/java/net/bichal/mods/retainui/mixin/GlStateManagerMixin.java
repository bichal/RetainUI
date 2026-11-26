package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.retainui.cache.CaptureTarget;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_ZERO;
import static org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER;

/**
 * Keeps GUI drawing correct while it goes into a {@link CaptureTarget}:
 * <ul>
 *   <li>alpha is blended "over" ({@code ONE, ONE_MINUS_SRC_ALPHA}) instead of
 *       being overwritten, so a translucent element drawn on top of an opaque one
 *       keeps the pixel opaque; color blending is left exactly as asked;</li>
 *   <li>a draw that masks out alpha writes (meant to leave the screen's alpha alone) writes
 *       alpha anyway, since in the image alpha is what makes the pixels show up at all;</li>
 *   <li>binding the main framebuffer binds the image instead: an element that drew
 *       into a framebuffer of its own (a minimap) and switches back stays captured;</li>
 *   <li>viewports and scissor boxes, which GUI code gives in window pixels, are
 *       scaled to a smaller-than-window image while it is the one drawn to.</li>
 * </ul>
 */
@Mixin(GlStateManager.class)
public abstract class GlStateManagerMixin {

    @Unique
    private static boolean retainui$scaling;

    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOver(int srcFactor, int dstFactor, CallbackInfo ci) {
        if (CaptureTarget.writesImage()) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }

    @Inject(method = "_blendFuncSeparate", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOverSeparate(int srcFactor, int dstFactor, int srcFactorAlpha, int dstFactorAlpha, CallbackInfo ci) {
        if (CaptureTarget.writesImage() && srcFactorAlpha == GL_ONE && dstFactorAlpha == GL_ZERO) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }

    @Inject(method = "_colorMask", at = @At("HEAD"), cancellable = true)
    private static void retainui$keepAlphaWrites(boolean red, boolean green, boolean blue, boolean alpha, CallbackInfo ci) {
        if (CaptureTarget.writesImage() && !alpha && (red || green || blue)) {
            GlStateManager._colorMask(red, green, blue, true);
            ci.cancel();
        }
    }

    @Inject(method = "_glBindFramebuffer", at = @At("HEAD"), cancellable = true)
    private static void retainui$keepCapturing(int target, int framebuffer, CallbackInfo ci) {
        if (target != GL_FRAMEBUFFER && target != GL_DRAW_FRAMEBUFFER) {
            return;
        }
        int actual = CaptureTarget.redirectFramebuffer(framebuffer);
        if (actual != framebuffer) {
            GL30.glBindFramebuffer(target, actual);
            ci.cancel();
        }
    }

    @Inject(method = "_viewport", at = @At("HEAD"), cancellable = true)
    private static void retainui$scaleViewport(int x, int y, int width, int height, CallbackInfo ci) {
        if (!retainui$scaling && CaptureTarget.isScaling()) {
            retainui$scaling = true;
            try {
                GlStateManager._viewport(CaptureTarget.scaleX(x), CaptureTarget.scaleY(y),
                        CaptureTarget.scaleX(x + width) - CaptureTarget.scaleX(x),
                        CaptureTarget.scaleY(y + height) - CaptureTarget.scaleY(y));
            } finally {
                retainui$scaling = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "_scissorBox", at = @At("HEAD"), cancellable = true)
    private static void retainui$scaleScissor(int x, int y, int width, int height, CallbackInfo ci) {
        if (!retainui$scaling) {
            CaptureTarget.recordScissorBox(x, y, width, height);
        }
        if (!retainui$scaling && CaptureTarget.isScaling()) {
            retainui$scaling = true;
            try {
                GlStateManager._scissorBox(CaptureTarget.scaleX(x), CaptureTarget.scaleY(y),
                        CaptureTarget.scaleX(x + width) - CaptureTarget.scaleX(x),
                        CaptureTarget.scaleY(y + height) - CaptureTarget.scaleY(y));
            } finally {
                retainui$scaling = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "_enableScissorTest", at = @At("HEAD"))
    private static void retainui$scissorOn(CallbackInfo ci) {
        CaptureTarget.recordScissorTest(true);
    }

    @Inject(method = "_disableScissorTest", at = @At("HEAD"))
    private static void retainui$scissorOff(CallbackInfo ci) {
        CaptureTarget.recordScissorTest(false);
    }
}
