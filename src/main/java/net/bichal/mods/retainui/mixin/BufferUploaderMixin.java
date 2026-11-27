package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
import net.bichal.mods.retainui.cache.CaptureTarget;
import net.bichal.mods.retainui.cache.FrameProbe;
import net.bichal.mods.retainui.cache.HudPicker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every batch the GUI draws passes here: {@link FrameProbe} fingerprints it, and drops it during a
 * probe; {@link CaptureTarget} measures where it lands in the image being drawn, and
 * {@link HudPicker} where HUD layers draw while one is being picked.
 */
@Mixin(BufferUploader.class)
public abstract class BufferUploaderMixin {

    @Inject(method = "_drawWithShader", at = @At("HEAD"), cancellable = true)
    private static void retainui$probeWithShader(MeshData meshData, CallbackInfo ci) {
        HudPicker.onBatch(meshData);
        if (FrameProbe.onBatch(meshData)) {
            ci.cancel();
        } else {
            CaptureTarget.onBatch(meshData);
        }
    }

    @Inject(method = "_drawWithShader", at = @At("RETURN"))
    private static void retainui$drawnWithShader(MeshData meshData, CallbackInfo ci) {
        FrameProbe.afterBatch();
        CaptureTarget.afterBatch();
    }

    @Inject(method = "draw(Lcom/mojang/blaze3d/vertex/MeshData;)V", at = @At("HEAD"), cancellable = true)
    private static void retainui$probe(MeshData meshData, CallbackInfo ci) {
        HudPicker.onBatch(meshData);
        if (FrameProbe.onBatch(meshData)) {
            ci.cancel();
        } else {
            CaptureTarget.onBatch(meshData);
        }
    }

    @Inject(method = "draw(Lcom/mojang/blaze3d/vertex/MeshData;)V", at = @At("RETURN"))
    private static void retainui$drawn(MeshData meshData, CallbackInfo ci) {
        FrameProbe.afterBatch();
        CaptureTarget.afterBatch();
    }
}
