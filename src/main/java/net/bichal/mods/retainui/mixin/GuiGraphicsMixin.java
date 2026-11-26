package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.atlas.ItemIconAtlas;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws GUI item icons from {@link ItemIconAtlas} when it can. */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {

    @Inject(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
            at = @At("HEAD"), cancellable = true)
    private void retainui$drawFromAtlas(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int guiOffset,
                                        CallbackInfo ci) {
        if (ItemIconAtlas.draw((GuiGraphics) (Object) this, entity, level, stack, x, y, seed, guiOffset)) {
            ci.cancel();
        }
    }
}
