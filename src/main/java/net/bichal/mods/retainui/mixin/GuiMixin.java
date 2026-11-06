package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Total pipeline cancellation for vanilla's HUD: injects at the absolute
 * {@code HEAD} of {@code Gui.render}, before vanilla pushes any pose matrix or
 * touches blend/scissor state, so cancelling here never leaves a dangling
 * {@code RenderSystem}/{@code GuiGraphics} push without its matching pop —
 * the "earliest possible interception point" the spec calls for. A
 * NeoForge {@code RenderGuiEvent.Pre} listener fires slightly later, after
 * {@code Gui.render} has already begun; HEAD-Mixin avoids that gap entirely.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void retainui$replaceVanillaHud(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        RetainUIRenderer.get().renderHud();
        ci.cancel();
    }
}
