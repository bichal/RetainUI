package net.bichal.mods.retainui.tuning;

import net.bichal.mods.retainui.cache.HudPicker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

/**
 * Picks a HUD element on screen: the layer under the mouse is outlined in white,
 * and clicking it opens its rule ({@link LayerRuleScreen}). Esc goes back to the game.
 */
public final class HudPickerScreen extends Screen implements TuningScreen {

    private static final int FILL = 0x40FFFFFF;
    private static final int BORDER = 0xFFFFFFFF;

    public HudPickerScreen() {
        super(Component.translatable("retainui.tuning.pick"));
    }

    @Override
    protected void init() {
        HudPicker.setPicking(true);
    }

    @Override
    public void removed() {
        HudPicker.setPicking(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // the HUD under it is what is being picked from
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        HudPicker.Pick pick = HudPicker.pick(mouseX, mouseY);
        if (pick != null) {
            outline(graphics, pick, FILL);
            Component name = Component.literal(pick.layer().toString());
            int w = font.width(name) + 6;
            int x = Math.min(Math.max(pick.x1(), 2), width - w - 2);
            int y = pick.y2() + 3 + 12 <= height ? pick.y2() + 3 : pick.y1() - 15;
            graphics.fill(x, y, x + w, y + 12, 0xD0000000);
            graphics.drawString(font, name, x + 3, y + 2, BORDER, false);
        }
        Component hint = Component.translatable("retainui.tuning.pick.hint");
        int w = font.width(hint) + 8;
        graphics.fill(width / 2 - w / 2, height - 54, width / 2 + w / 2, height - 40, 0xD0000000);
        graphics.drawCenteredString(font, hint, width / 2, height - 51, 0xFFFFFFFF);
    }

    /** A layer's box, filled with {@code fill} and outlined in white. */
    static void outline(GuiGraphics graphics, @Nullable HudPicker.Pick pick, int fill) {
        if (pick == null) {
            return;
        }
        int x1 = pick.x1() - 1;
        int y1 = pick.y1() - 1;
        int x2 = pick.x2() + 1;
        int y2 = pick.y2() + 1;
        graphics.fill(x1, y1, x2, y2, fill);
        graphics.renderOutline(x1 - 1, y1 - 1, x2 - x1 + 2, y2 - y1 + 2, BORDER);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        HudPicker.Pick pick = HudPicker.pick(mouseX, mouseY);
        if (pick != null && button == 0 && minecraft != null) {
            minecraft.setScreen(new LayerRuleScreen(pick.layer()));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
