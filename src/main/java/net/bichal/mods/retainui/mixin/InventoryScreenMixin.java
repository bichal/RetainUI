package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.cache.EntityPreviewCache;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Caches the entity previews of inventory screens (see {@link EntityPreviewCache}). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    @Inject(method = "renderEntityInInventoryFollowsAngle", at = @At("HEAD"), cancellable = true)
    private static void retainui$cachedPreview(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset,
                                               float angleX, float angleY, LivingEntity entity, CallbackInfo ci) {
        if (EntityPreviewCache.begin(graphics, x1, y1, x2, y2, angleX, angleY, entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderEntityInInventoryFollowsAngle", at = @At("RETURN"))
    private static void retainui$capturedPreview(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset,
                                                 float angleX, float angleY, LivingEntity entity, CallbackInfo ci) {
        EntityPreviewCache.end(graphics);
    }
}
