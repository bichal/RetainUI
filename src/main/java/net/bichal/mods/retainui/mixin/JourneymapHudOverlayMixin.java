package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.cache.HudCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * JourneyMap draws its minimap from HUD events instead of a layer of its own, so
 * it is cached as if it were one: {@code journeymap:minimap}, which a layer rule
 * can name. Optional: applies only when JourneyMap is installed, and does nothing
 * if it renames the method.
 */
@Pseudo
@Mixin(targets = "journeymap.client.event.handlers.HudOverlayHandler", remap = false)
public abstract class JourneymapHudOverlayMixin {

    @Inject(method = "onRenderOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void retainui$cacheMinimap(GuiGraphics graphics, CallbackInfo ci) {
        if (HudCache.get().beforeLayer(HudCache.JOURNEYMAP_MINIMAP, graphics, Minecraft.getInstance().gui)) {
            ci.cancel();
        }
    }

    @Inject(method = "onRenderOverlay", at = @At("RETURN"), require = 0)
    private void retainui$minimapDrawn(GuiGraphics graphics, CallbackInfo ci) {
        HudCache.get().afterLayer(HudCache.JOURNEYMAP_MINIMAP, graphics, Minecraft.getInstance().gui);
    }
}
