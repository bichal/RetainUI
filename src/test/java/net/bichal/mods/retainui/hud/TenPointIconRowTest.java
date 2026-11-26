package net.bichal.mods.retainui.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TenPointIconRowTest {

    private static int[] row(int units) {
        int[] states = new int[TenPointIconRow.ICONS];
        for (int i = 0; i < states.length; i++) {
            states[i] = TenPointIconRow.iconState(units, i);
        }
        return states;
    }

    @Test
    void fullRowAtTwentyPoints() {
        for (int state : row(20)) {
            assertEquals(TenPointIconRow.FULL, state);
        }
    }

    @Test
    void tenPointsFillHalfTheRow() {
        int[] states = row(10);
        for (int i = 0; i < 5; i++) {
            assertEquals(TenPointIconRow.FULL, states[i], "icon " + i);
        }
        for (int i = 5; i < 10; i++) {
            assertEquals(TenPointIconRow.EMPTY, states[i], "icon " + i);
        }
    }

    @Test
    void oddPointsEndInAHalfIcon() {
        int[] states = row(7);
        assertEquals(TenPointIconRow.FULL, states[2]);
        assertEquals(TenPointIconRow.HALF, states[3]);
        assertEquals(TenPointIconRow.EMPTY, states[4]);
    }

    @Test
    void zeroPointsAreAllEmpty() {
        for (int state : row(0)) {
            assertEquals(TenPointIconRow.EMPTY, state);
        }
    }

    @Test
    void layeredRowsReserveABackgroundPerIcon() {
        assertEquals(20, TenPointIconRow.quadCount(true));
        assertEquals(10, TenPointIconRow.quadCount(false));
    }
}
