package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.bichal.mods.retainui.cache.CaptureTarget;
import net.bichal.mods.retainui.cache.FrameProbe;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A vertex buffer drawn outside {@code BufferUploader}. {@link CaptureTarget} can't measure
 * where it lands. Drawn with {@code drawWithShader}, {@link FrameProbe} fingerprints it by
 * which upload filled it and how it is drawn; drawn any other way, its contents are unseen.
 */
@Mixin(VertexBuffer.class)
public abstract class VertexBufferMixin {

    @Unique
    private long retainui$contents;
    @Unique
    private boolean retainui$known;
    /** True between drawWithShader's start and end if this buffer's drawing was fingerprinted here. */
    @Unique
    private static boolean retainui$seen;

    @Inject(method = "upload", at = @At("HEAD"))
    private void retainui$uploaded(MeshData mesh, CallbackInfo ci) {
        retainui$contents = FrameProbe.uploaded();
        retainui$known = true;
    }

    @Inject(method = "drawWithShader", at = @At("HEAD"), cancellable = true)
    private void retainui$drawKnown(Matrix4f modelView, Matrix4f projection, ShaderInstance shader, CallbackInfo ci) {
        retainui$seen = false;
        if (!retainui$known || !FrameProbe.watchesBuffer()) {
            return; // nothing to fingerprint, or a batch BufferUploader draws through its own buffer
        }
        if (FrameProbe.onBufferDraw(retainui$contents, modelView, projection, shader)) {
            CaptureTarget.unmeasuredDraw();
            ci.cancel();
        } else {
            retainui$seen = true;
        }
    }

    @Inject(method = "drawWithShader", at = @At("RETURN"))
    private void retainui$drawnKnown(Matrix4f modelView, Matrix4f projection, ShaderInstance shader, CallbackInfo ci) {
        if (retainui$seen) {
            retainui$seen = false;
            FrameProbe.afterBatch();
        }
    }

    @Inject(method = "draw()V", at = @At("HEAD"), cancellable = true)
    private void retainui$unseenDraw(CallbackInfo ci) {
        CaptureTarget.unmeasuredDraw();
        if (FrameProbe.onBufferDraw()) {
            ci.cancel();
        }
    }
}
