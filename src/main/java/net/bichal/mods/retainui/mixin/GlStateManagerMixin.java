package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.retainui.experimental.Snapshot;
import net.neoforged.neoforge.client.GlStateBackup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All that vanilla and most mods do to OpenGL's state goes through it. See {@link Snapshot}. */
@Mixin(value = GlStateManager.class, remap = false)
abstract class GlStateManagerMixin {

    @Inject(method = "_enableBlend", at = @At("TAIL"))
    private static void retainui$enableBlend(CallbackInfo callback) {
        Snapshot.onBlend(true);
    }

    @Inject(method = "_disableBlend", at = @At("TAIL"))
    private static void retainui$disableBlend(CallbackInfo callback) {
        Snapshot.onBlend(false);
    }

    @Inject(method = "_blendFunc", at = @At("TAIL"))
    private static void retainui$blend(int source, int destination, CallbackInfo callback) {
        Snapshot.onBlend(source, destination, source, destination);
    }

    @Inject(method = "_blendFuncSeparate", at = @At("TAIL"))
    private static void retainui$blendSeparate(int source, int destination, int sourceAlpha, int destinationAlpha, CallbackInfo callback) {
        Snapshot.onBlend(source, destination, sourceAlpha, destinationAlpha);
    }

    @Inject(method = "_restoreGlState", at = @At("TAIL"))
    private static void retainui$restore(GlStateBackup state, CallbackInfo callback) {
        Snapshot.onBlend(state.blendEnabled);
    }

    @Inject(method = "_enableColorLogicOp", at = @At("TAIL"))
    private static void retainui$logicOp(CallbackInfo callback) {
        Snapshot.onLogicOp();
    }

    @ModifyVariable(method = "_glBindFramebuffer", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static int retainui$redirect(int framebuffer, int target) {
        return Snapshot.framebuffer(target, framebuffer);
    }

    @Inject(method = "_glBindFramebuffer", at = @At("TAIL"))
    private static void retainui$framebuffer(int target, int framebuffer, CallbackInfo callback) {
        Snapshot.onFramebuffer(target, framebuffer);
    }

    @Inject(method = "_bindTexture", at = @At("HEAD"))
    private static void retainui$texture(int texture, CallbackInfo callback) {
        Snapshot.onBindTexture(texture);
    }
}
