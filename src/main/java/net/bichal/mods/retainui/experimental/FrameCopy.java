package net.bichal.mods.retainui.experimental;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** A copy of what is in the game's render target, which stays bound. */
final class FrameCopy {

    private RenderTarget copy;

    void save() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (!fits()) {
            close();
            copy = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        }
        transfer(main, copy);
    }

    void restore() {
        transfer(copy, Minecraft.getInstance().getMainRenderTarget());
    }

    boolean fits() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        return copy != null && copy.width == main.width && copy.height == main.height;
    }

    void close() {
        if (copy != null) {
            copy.destroyBuffers();
            copy = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }

    private static void transfer(RenderTarget from, RenderTarget to) {
        GlStateManager._disableScissorTest();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }
}
