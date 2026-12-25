package net.bichal.mods.retainui.experimental;

/** A screen that notes, as it is drawn, what is under the mouse, and acts on that when a key is pressed. */
public interface MouseFollower {

    /** In place of drawing the screen. */
    void retainui$follow(int mouseX, int mouseY);
}
