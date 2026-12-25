package net.bichal.mods.retainui.selftest;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.bichal.mods.stasis.text.StasisText;
import net.bichal.mods.stasis.tree.StasisGroup;
import net.bichal.mods.stasis.tree.StasisLayer;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Consumer;

/** What the HUD does not do: a tree of Stasis widgets, next to the same things drawn directly. */
final class Sample {

    private static final Component TEXT = Component.literal("Stasis ").append(Component.literal("text").withStyle(ChatFormatting.AQUA, ChatFormatting.UNDERLINE));
    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");

    /** Inside a retained layer, which has to notice that this one repeats itself. */
    private static final LayeredDraw.Layer LAYER = new RetainedLayer(
            ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "sample"), new StasisLayer(Tree::new));

    /** Items, one of them glinting and see-through, with something over it. */
    private static final LayeredDraw.Layer TINTED = new RetainedLayer(
            ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "tinted"), (graphics, delta) -> tinted(graphics));

    private Sample() {
    }

    static void draw(GuiGraphics graphics, boolean retained) {
        // Other mods may leave it off.
        RenderSystem.enableDepthTest();
        var pose = graphics.pose();
        pose.pushPose();
        // Neither the place nor the size it was baked at.
        pose.translate(20.5f, 8, 10);
        pose.scale(1.25f, 1.25f, 1);
        graphics.setColor(1, 0.8f, 1, 0.9f);
        if (retained) {
            LAYER.render(graphics, DeltaTracker.ZERO);
        } else {
            shapes(graphics);
            graphics.drawString(font(), TEXT, 10, 60, 0xFFFFCC00);
            item(graphics);
        }
        graphics.setColor(1, 1, 1, 1);
        pose.popPose();
        if (retained) {
            TINTED.render(graphics, DeltaTracker.ZERO);
        } else {
            tinted(graphics);
        }
    }

    private static void tinted(GuiGraphics graphics) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        graphics.renderItem(new ItemStack(Items.APPLE), 200, 20);
        graphics.setColor(1, 0.5f, 1, 0.4f);
        graphics.renderItem(sword, 216, 20);
        graphics.renderItem(new ItemStack(Items.BREAD), 232, 20);
        graphics.setColor(1, 1, 1, 1);
        graphics.fill(210, 30, 240, 34, 0x8000FF00);
    }

    private static void shapes(GuiGraphics graphics) {
        graphics.blitSprite(BUTTON, 0, 0, 90, 20);
        graphics.fillGradient(5, 25, 60, 45, 0xC0FF0000, 0x400000FF);
        graphics.fill(40, 30, 80, 50, 0x8000FF00);
        graphics.hLine(0, 90, 52, 0xFFFFFFFF);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(100, 30, 5);
        pose.mulPose(Axis.ZP.rotationDegrees(30));
        pose.scale(2, 2, 1);
        graphics.blitSprite(HEART, 0, 0, 9, 9);
        graphics.drawString(font(), "x3", 3, 3, 0x80FFFFFF, false);
        pose.popPose();
    }

    private static void item(GuiGraphics graphics) {
        graphics.renderItem(new ItemStack(Items.DIAMOND), 100, 60);
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static final class Tree extends StasisGroup {
        private final StasisText text = new StasisText(() -> TEXT).color(0xFFFFCC00);

        Tree() {
            addChild(new Widget(Sample::shapes));
            addChild(text);
            addChild(new Widget(Sample::item));
        }

        @Override
        protected void layoutChildren() {
            text.setBounds(10, 60, 80, 9);
        }
    }

    private static final class Widget extends StasisWidget {
        private final Consumer<GuiGraphics> drawing;

        Widget(Consumer<GuiGraphics> drawing) {
            this.drawing = drawing;
        }

        @Override
        protected void bake(GuiGraphics graphics) {
            drawing.accept(graphics);
        }
    }
}
