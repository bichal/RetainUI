package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.text.GlyphBaker;
import net.bichal.mods.stasis.text.StasisText;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisGroup;
import net.minecraft.client.Minecraft;

/**
 * Last-N chat lines as persistent {@link StasisText} rows, re-baked only when
 * the backing {@code ChatComponent}'s visible line count changes (a new
 * message arrived or one expired) rather than once per frame.
 *
 * <p>Scope note: fade-out alpha timing, chat history scroll-back, and
 * click/hover link handling are intentionally not reimplemented here — those
 * are interaction/animation concerns layered on top of the baked text rows,
 * not geometry-rebuild cost, and are left as follow-up work on top of this
 * group rather than guessed at without being able to compile/verify against
 * {@code ChatComponent}'s exact 1.21.1 API surface in this environment.
 */
public final class ChatOverlayWidget extends StasisGroup {

    private static final int MAX_VISIBLE_LINES = 10;
    private final StasisText[] lines = new StasisText[MAX_VISIBLE_LINES];

    public ChatOverlayWidget(QuadMesh textMesh, int firstVertex, int maxCharsPerLine, GlyphBaker baker) {
        int stride = maxCharsPerLine * net.bichal.mods.stasis.gpu.VertexFormat.VERTICES_PER_QUAD;
        for (int i = 0; i < MAX_VISIBLE_LINES; i++) {
            final int lineIndex = i;
            StasisText line = new StasisText(textMesh, firstVertex + i * stride, maxCharsPerLine, baker,
                    () -> lineText(lineIndex));
            lines[i] = line;
            addChild(line);
        }
        bindTrigger(Invalidator.ofInt(this::visibleLineCount, DirtyFlag.CONTENT));
    }

    // Each access goes through `var` rather than a named return type: this
    // version's ChatComponent#getRecentChat() returns ArrayListDeque<String>
    // (plain strings, not GuiMessage records -- confirmed via a real compile
    // error, not guessed), an internal Mojang collection type not worth
    // depending on by name here.
    private int visibleLineCount() {
        var recent = Minecraft.getInstance().gui.getChat().getRecentChat();
        return recent.size();
    }

    private String lineText(int index) {
        var recent = Minecraft.getInstance().gui.getChat().getRecentChat();
        if (index >= recent.size()) {
            return "";
        }
        return recent.get(recent.size() - 1 - index);
    }

    @Override
    protected void layoutChildren() {
        float lineHeight = 9f;
        for (int i = 0; i < lines.length; i++) {
            lines[i].setBounds(x(), y() + (lines.length - 1 - i) * lineHeight, width(), lineHeight);
        }
    }

    /** Called once per client tick so each line's content Invalidator sees fresh chat state. */
    public void refreshLines() {
        for (StasisText line : lines) {
            line.refreshFromSource();
        }
    }
}
