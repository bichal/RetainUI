package net.bichal.mods.retainui.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The private method every GUI item drawing goes through, for {@code ItemIconAtlas} to draw into its atlas. */
@Mixin(GuiGraphics.class)
public interface GuiGraphicsInvoker {

    @Invoker("renderItem")
    void retainui$renderItem(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int guiOffset);
}
