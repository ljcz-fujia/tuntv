package com.fongmi.android.tv.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.BuildConfig;
import com.fongmi.android.tv.setting.PlayerSetting;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Records media-key, broadcast and MediaSession events so a TV user can see
 * what the voice assistant actually sent without adb/logcat.
 */
public final class MediaControlDiagnostics {

    private static final int MAX_EVENTS = 300;
    private static final String FILE_NAME = "media_control_diag.log";
    private static final String[] BROADCAST_ACTIONS = {
            "com.xiaomi.mitv.player.control",
            "com.xiaomi.voicecontrol.floatui",
            "com.xiaomi.voicecontrol.ttsState"
    };

    private static final Object LOCK = new Object();
    private static final Deque<String> EVENTS = new ArrayDeque<>();
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static boolean loaded;
    private static boolean registered;
    private static BroadcastReceiver receiver;

    private MediaControlDiagnostics() {
    }

    public static boolean isMediaKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                return true;
            default:
                return false;
        }
    }

    public static boolean isVoiceAssistKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_VOICE_ASSIST || keyCode == KeyEvent.KEYCODE_ASSIST;
    }

    public static void ensureReceiver(Context context) {
        if (context == null) return;
        synchronized (LOCK) {
            if (registered) return;
            Context app = context.getApplicationContext();
            IntentFilter filter = new IntentFilter();
            for (String action : BROADCAST_ACTIONS) filter.addAction(action);
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    recordBroadcast(intent);
                }
            };
            try {
                if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
                else app.registerReceiver(receiver, filter);
                registered = true;
                record("BCAST", "receiver registered");
            } catch (Throwable error) {
                record("BCAST", "register failed: " + error);
            }
        }
    }

    public static void recordKeyEvent(String source, KeyEvent event) {
        if (event == null) return;
        String action;
        if (event.getAction() == KeyEvent.ACTION_DOWN) action = "DOWN";
        else if (event.getAction() == KeyEvent.ACTION_UP) action = "UP";
        else action = String.valueOf(event.getAction());
        record("KEY", source + " " + KeyEvent.keyCodeToString(event.getKeyCode())
                + " action=" + action + " repeat=" + event.getRepeatCount());
    }

    public static void recordBroadcast(Intent intent) {
        if (intent == null) return;
        StringBuilder builder = new StringBuilder();
        builder.append(intent.getAction());
        Bundle extras = intent.getExtras();
        if (extras != null) {
            for (String key : extras.keySet()) {
                Object value;
                try {
                    value = extras.get(key);
                } catch (Throwable error) {
                    value = "<error>";
                }
                String text = String.valueOf(value);
                if (text.length() > 200) text = text.substring(0, 200) + "...";
                builder.append(' ').append(key).append('=').append(text);
            }
        }
        record("BCAST", builder.toString());
    }

    public static void record(String tag, String message) {
        long now = System.currentTimeMillis();
        String line = formatTime(now) + " [" + tag + "] " + message;
        synchronized (LOCK) {
            loadLocked();
            EVENTS.addLast(line);
            while (EVENTS.size() > MAX_EVENTS) EVENTS.removeFirst();
            final List<String> copy = new ArrayList<>(EVENTS);
            WRITER.execute(() -> save(copy));
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            loadLocked();
            EVENTS.clear();
            WRITER.execute(() -> save(new ArrayList<>()));
        }
    }

    public static String info(Context context) {
        StringBuilder builder = new StringBuilder();
        builder.append("TunTV ").append(BuildConfig.VERSION_NAME)
                .append(" (").append(BuildConfig.VERSION_CODE).append(")")
                .append(BuildConfig.LITE_BUILD ? " LITE" : "").append("\n");
        if (context != null) {
            builder.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
            builder.append("Android: ").append(Build.VERSION.RELEASE)
                    .append(" SDK ").append(Build.VERSION.SDK_INT).append('\n');
            builder.append("ABI: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append('\n');
            builder.append("Player: ").append(kernelName()).append('\n');
            builder.append("XiaoAi: ").append(packageVersion(context, "com.xiaomi.voicecontrol")).append('\n');
        }
        return builder.toString();
    }

    public static String events() {
        List<String> copy;
        synchronized (LOCK) {
            loadLocked();
            copy = new ArrayList<>(EVENTS);
        }
        if (copy.isEmpty()) return "(no events yet)";
        StringBuilder builder = new StringBuilder();
        for (int i = copy.size() - 1; i >= 0; i--) builder.append(copy.get(i)).append('\n');
        return builder.toString();
    }

    private static String kernelName() {
        switch (PlayerSetting.getPlayer()) {
            case 0:
                return "EXO";
            case 1:
                return "IJK";
            case 2:
                return "MPV";
            default:
                return String.valueOf(PlayerSetting.getPlayer());
        }
    }

    private static String packageVersion(Context context, String pkg) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg, 0);
            String version = info.versionName == null ? "?" : info.versionName;
            return version + " (" + info.versionCode + ")";
        } catch (Throwable error) {
            return "not installed";
        }
    }

    private static String formatTime(long time) {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date(time));
    }

    private static void loadLocked() {
        if (loaded) return;
        loaded = true;
        try {
            File file = file();
            if (file == null || !file.exists()) return;
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    EVENTS.addLast(line);
                    while (EVENTS.size() > MAX_EVENTS) EVENTS.removeFirst();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static File file() {
        App app = App.get();
        if (app == null) return null;
        return new File(app.getFilesDir(), FILE_NAME);
    }

    private static void save(List<String> lines) {
        try {
            File file = file();
            if (file == null) return;
            File temp = new File(file.getParentFile(), FILE_NAME + ".tmp");
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.write('\n');
                }
            }
            if (!temp.renameTo(file)) {
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                    for (String line : lines) {
                        writer.write(line);
                        writer.write('\n');
                    }
                }
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        } catch (Throwable ignored) {
        }
    }
}
