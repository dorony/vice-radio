package com.viceradio;
import org.junit.Test;
import static org.junit.Assert.*;

public class BroadcastClockTest {
    @Test public void firstMsAndSegmentBoundary() {
        long e=BroadcastClock.EPOCH_MS;
        assertEquals(new BroadcastClock.Cue(0,0),BroadcastClock.at("",e,new long[]{20,30}));
        assertEquals(new BroadcastClock.Cue(1,0),BroadcastClock.at("",e+20,new long[]{20,30}));
        assertEquals(new BroadcastClock.Cue(0,0),BroadcastClock.at("",e+50,new long[]{20,30}));
    }
    @Test public void doesNotRestartWhenTunedOut() {
        long e=BroadcastClock.EPOCH_MS;
        long[] schedule={30_000,60_000};
        BroadcastClock.Cue first=BroadcastClock.at("",e+29_500,schedule);
        BroadcastClock.Cue second=BroadcastClock.at("",e+31_500,schedule);
        assertEquals(new BroadcastClock.Cue(0,29_500),first);
        assertEquals(new BroadcastClock.Cue(1,1_500),second);
        assertEquals(second,BroadcastClock.at("",e+31_500+90_000*1000L,schedule));
    }
    @Test public void stationsHaveIndependentRepeatablePhases() {
        long e=BroadcastClock.EPOCH_MS;
        assertNotEquals(BroadcastClock.at("flash-fm",e,new long[]{30000}),BroadcastClock.at("v-rock",e,new long[]{30000}));
        assertEquals(BroadcastClock.at("flash-fm",e,new long[]{30000}),BroadcastClock.at("flash-fm",e-30000,new long[]{30000}));
    }
    @Test public void wrapAndEmptyDial() {
        assertEquals(-1,BroadcastClock.step(0,-1,1));
        assertEquals(0,BroadcastClock.step(3,2,1));
        assertEquals(2,BroadcastClock.step(3,0,-1));
        assertEquals(0,BroadcastClock.step(3,-1,1));
        assertEquals(2,BroadcastClock.step(3,-1,-1));
        assertEquals(0,BroadcastClock.step(1,0,1));
    }
    @Test(expected=IllegalArgumentException.class) public void zeroDurationIsRejected() {
        BroadcastClock.at("broken",0,new long[]{0});
    }
    @Test(expected=IllegalArgumentException.class) public void emptyProgramIsRejected() {
        BroadcastClock.at("empty",0,new long[]{});
    }
}
