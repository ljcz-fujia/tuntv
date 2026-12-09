package com.fongmi.android.tv.line;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.media3.common.Player;

/**
 * Watches one line's playback: counts network stall cycles in a 2-minute window,
 * handles the startup timeout, seek resets and manual-selection protection.
 * All callbacks are on the main thread.
 */
public final class StallMonitor {

    public interface Host {
        String siteKey();

        String flag();

        long positionMs();

        long bufferedMs();

        boolean playing();

        void onSwitchLine();
    }

    private static final long TICK_MS = 1000L;
    private static final long WINDOW_CHECK_MS = 1000L;
    private static final long STARTUP_MS = 15_000L;
    private static final long GUARD_MS = 10_000L;
    private static final long SEEK_GUARD_MS = 5_000L;
    private static final long MANUAL_MS = 2L * 60L * 1000L;
    private static final long FLUSH_MS = 10_000L;
    private static final long MIN_STALL_MS = 1_000L;
    private static final long LOW_BUFFER_MS = 2_000L;
    private static final int POSITION_STALL_TICKS = 5;
    private static final long SEEK_JUMP_MS = 5_000L;

    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StallWindow window = new StallWindow();

    private long startAt;
    private long lastTickAt;
    private long lastFlushAt;
    private long lastPosition = -1;
    private long bufferStartAt = -1;
    private long bufferBefore;
    private long guardUntil;
    private long manualAt;
    private int stillTicks;
    private int switches;
    private boolean firstFrame;
    private boolean buffering;
    private boolean paused;
    private boolean started;

    public StallMonitor(Host host) {
        this.host = host;
    }

    public void start() {
        if (started) return;
        started = true;
        switches = 0;
        startAt = 0;
        lastFlushAt = SystemClock.elapsedRealtime();
        handler.postDelayed(this::onTick, TICK_MS);
    }

    public void stop() {
        started = false;
        handler.removeCallbacksAndMessages(null);
        LineStats.flush();
    }

    public void onState(int state) {
        if (!started) return;
        long now = SystemClock.elapsedRealtime();
        if (state == Player.STATE_BUFFERING) {
            if (!buffering) {
                buffering = true;
                bufferStartAt = now;
                bufferBefore = host.bufferedMs();
            }
        } else if (state == Player.STATE_READY) {
            if (buffering) finishBuffer(now);
        }
    }

    public void onPlayingChanged(boolean playing) {
        if (!started) return;
        if (!playing) return;
        if (startAt == 0) startAt = SystemClock.elapsedRealtime();
        if (host.positionMs() > 0) firstFrame = true;
    }

    public void onSeek() {
        if (!started) return;
        window.reset();
        stillTicks = 0;
        guardUntil = SystemClock.elapsedRealtime() + SEEK_GUARD_MS;
    }

    public void onManualSelection() {
        if (!started) return;
        manualAt = SystemClock.elapsedRealtime();
    }

    public void onPause() {
        if (!started) return;
        paused = true;
        buffering = false;
        bufferStartAt = -1;
        LineStats.flush();
    }

    public void onResume() {
        if (!started) return;
        paused = false;
        guardUntil = SystemClock.elapsedRealtime() + SEEK_GUARD_MS;
    }

    private void finishBuffer(long now) {
        buffering = false;
        long duration = now - bufferStartAt;
        if (bufferStartAt > 0 && duration > MIN_STALL_MS && bufferBefore < LOW_BUFFER_MS
                && firstFrame && now >= guardUntil) {
            window.stall();
            LineStats.stall(host.siteKey(), host.flag());
        }
        bufferStartAt = -1;
    }

    private void onTick() {
        if (!started) return;
        long now = SystemClock.elapsedRealtime();
        long delta = lastTickAt == 0 ? 0 : Math.max(0, now - lastTickAt);
        lastTickAt = now;
        if (!paused) step(now, delta);
        handler.postDelayed(this::onTick, TICK_MS);
    }

    private void step(long now, long delta) {
        long position = host.positionMs();
        if (startAt == 0 && host.playing()) startAt = now;
        if (position > 0) firstFrame = true;
        if (firstFrame && host.playing()) {
            long step = Math.min(delta, 2000L);
            window.advance(step);
            LineStats.play(host.siteKey(), host.flag(), step);
        }
        if (lastPosition >= 0 && Math.abs(position - lastPosition) > SEEK_JUMP_MS) onSeek();
        if (host.playing() && position == lastPosition && host.bufferedMs() < LOW_BUFFER_MS) {
            stillTicks++;
        } else {
            stillTicks = 0;
        }
        if (stillTicks >= POSITION_STALL_TICKS && firstFrame && now >= guardUntil) {
            window.stall();
            LineStats.stall(host.siteKey(), host.flag());
            stillTicks = 0;
        }
        if (startAt > 0 && !firstFrame && now - startAt >= STARTUP_MS && now >= guardUntil) {
            switchLine(now);
            lastPosition = position;
            return;
        }
        if (window.shouldSwitch() && now >= guardUntil && now - manualAt >= MANUAL_MS) {
            switchLine(now);
            lastPosition = position;
            return;
        }
        if (now - lastFlushAt >= FLUSH_MS) {
            LineStats.flush();
            lastFlushAt = now;
        }
        lastPosition = position;
    }

    private void switchLine(long now) {
        if (switches >= 3) return;
        switches++;
        LineStats.flush();
        window.reset();
        stillTicks = 0;
        firstFrame = false;
        startAt = 0;
        guardUntil = now + GUARD_MS;
        lastPosition = -1;
        host.onSwitchLine();
    }
}
