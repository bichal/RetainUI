package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.vertex.VertexBuffer;
import net.bichal.mods.retainui.cache.FrameProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A vertex buffer drawn outside {@code BufferUploader}: {@link FrameProbe} can't see what it holds. */
@Mixin(VertexBuffer.class)
public abstract class VertexBufferMixin {

    @Inject(method = "draw()V", at = @At("HEAD"), cancellable = true)
    private void retainui$unseenDraw(CallbackInfo ci) {
        if (FrameProbe.onBufferDraw()) {
            ci.cancel();
        }
    }
}
