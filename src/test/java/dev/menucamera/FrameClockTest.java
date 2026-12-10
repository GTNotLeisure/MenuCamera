package dev.menucamera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class FrameClockTest {

    @Test
    public void longLoadBetweenRenderedFramesDoesNotSkipCinematic() {
        FrameClock clock = new FrameClock();
        assertEquals(0, clock.advance(0, true));
        assertEquals(50_000_000L, clock.advance(1_285_000_000L, true));
        assertEquals(83_000_000L, clock.advance(1_318_000_000L, true));
        assertEquals(83_000_000L, clock.advance(1_318_000_000L, true));
        assertEquals(1_083_000_000L, clock.advance(2_318_000_000L, false));
    }
}
