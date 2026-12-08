package com.example.fbradioprobe.spike;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Facebook foreground state machine used by the S3/S6 spikes (and the model for US1). */
public class FbForegroundStateTest {

    private static final String PORTRAIT = "com.facebook.katana.immersiveactivity.ImmersivePortraitActivity";
    private static final String IMMERSIVE = "com.facebook.katana.immersiveactivity.ImmersiveActivity";

    @Test
    public void unknownUntilFirstEvent() {
        assertEquals("unknown", new FbForegroundTracker.State().value());
    }

    @Test
    public void resumeThenOtherAppResumes() {
        FbForegroundTracker.State s = new FbForegroundTracker.State();
        s.apply(true, IMMERSIVE, "RESUMED");
        assertEquals("1", s.value());
        s.apply(false, "launcher", "RESUMED");
        assertEquals("0", s.value());
    }

    @Test
    public void pauseOfCurrentActivityMeansNotInFront() {
        FbForegroundTracker.State s = new FbForegroundTracker.State();
        s.apply(true, IMMERSIVE, "RESUMED");
        s.apply(true, IMMERSIVE, "PAUSED");
        assertEquals("0", s.value());
    }

    /** S6 2026-12-08 18:14:31: the old screen's STOPPED came after the new screen's RESUMED. */
    @Test
    public void moveBetweenFacebookScreensStaysInFront() {
        FbForegroundTracker.State s = new FbForegroundTracker.State();
        s.apply(true, PORTRAIT, "RESUMED");
        s.apply(true, PORTRAIT, "PAUSED");
        s.apply(true, IMMERSIVE, "RESUMED");
        s.apply(true, PORTRAIT, "STOPPED");
        assertEquals("1", s.value());
        s.apply(true, IMMERSIVE, "PAUSED");
        assertEquals("0", s.value());
    }

    @Test
    public void firstEventIsAPause() {
        FbForegroundTracker.State s = new FbForegroundTracker.State();
        s.apply(true, IMMERSIVE, "STOPPED");
        assertEquals("0", s.value());
    }
}
