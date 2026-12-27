package com.fongmi.android.tv.utils;

import android.Manifest;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.text.TextUtils;

import androidx.core.content.ContextCompat;

import com.fongmi.android.tv.App;
import com.github.catvod.utils.Prefers;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bridges Xiaomi XiaoAi playback commands to TunTV without adb.
 *
 * XiaoAi does not dispatch media keys or MediaSession commands to third-party
 * apps, but on MiTV (Android 9 / com.xiaomi.voicecontrol) its recognized query
 * history is readable through an exported ContentProvider. We poll that while
 * TunTV is playing, parse short playback commands and execute them locally.
 */
public final class XiaoAiVoiceBridge {

    public static final String ACTION_PAUSE = "pause";
    public static final String ACTION_PLAY = "play";
    public static final String ACTION_TOGGLE = "toggle";
    public static final String ACTION_NEXT = "next";
    public static final String ACTION_PREV = "prev";
    public static final String ACTION_STOP = "stop";
    public static final String ACTION_SEEK = "seek";

    private static final String HISTORY_URI = "content://com.xiaomi.voicecontrol.provider.queryhistory/instruction";
    private static final String KEY_ENABLED = "xiaoai_voice_bridge_enabled";
    private static final long POLL_MS = 250L;
    private static final long DEFAULT_SEEK_MS = 20_000L;
    private static final Pattern SEEK = Pattern.compile("^(快进|快退|后退)(?:(半|[零一二两三四五六七八九十百0-9]+)(?:个)?(秒钟|秒|分钟|分|小时|钟))?$");

    public interface Host {
        boolean isVoiceActive();

        void onVoiceAction(String action, long seekMs);
    }

    private static final Object LOCK = new Object();
    private static ScheduledExecutorService scheduler;
    private static Host host;
    private static boolean running;
    private static long floor;
    private static long lastTimestamp;
    private static String lastDialog = "";
    private static String account;
    private static boolean pollErrorLogged;
    private static boolean wasActive;
    private static String lastError = "";

    private XiaoAiVoiceBridge() {
    }

    public static boolean isEnabled() {
        return Prefers.getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(boolean enabled) {
        Prefers.put(KEY_ENABLED, enabled);
    }

    public static boolean hasPermission(Context context) {
        return context != null && ContextCompat.checkSelfPermission(context, Manifest.permission.GET_ACCOUNTS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void start(Host value) {
        if (value == null) return;
        synchronized (LOCK) {
            host = value;
            running = true;
            floor = System.currentTimeMillis();
            lastTimestamp = 0;
            lastDialog = "";
            account = null;
            pollErrorLogged = false;
            wasActive = false;
            lastError = "";
            if (scheduler == null) {
                scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "XiaoAiVoiceBridge");
                    thread.setDaemon(true);
                    return thread;
                });
                scheduler.scheduleWithFixedDelay(XiaoAiVoiceBridge::pollOnce, POLL_MS, POLL_MS, TimeUnit.MILLISECONDS);
            }
        }
        MediaControlDiagnostics.record("VOICE", "bridge attached");
    }

    public static void stop(Host value) {
        synchronized (LOCK) {
            if (host != value) return;
            host = null;
            running = false;
            if (scheduler != null) {
                scheduler.shutdownNow();
                scheduler = null;
            }
        }
        MediaControlDiagnostics.record("VOICE", "bridge detached");
    }

    public static String status(Context context) {
        boolean permission = hasPermission(context);
        String accountState = "未检查";
        if (permission) {
            List<Account> accounts = readAccounts(context);
            boolean xiaomi = false;
            for (Account item : accounts) {
                if (isXiaomi(item)) {
                    xiaomi = true;
                    break;
                }
            }
            if (accounts.isEmpty()) accountState = "0 个账号";
            else if (xiaomi) accountState = "已找到小米账号";
            else accountState = "非小米账号(" + accounts.size() + ")";
        }
        String serviceState;
        synchronized (LOCK) {
            if (host == null || !running) serviceState = "未启动";
            else if (!isEnabled()) serviceState = "已关闭";
            else serviceState = host.isVoiceActive() ? "播放中" : "等待播放";
        }
        String error;
        synchronized (LOCK) {
            error = lastError;
        }
        return "小爱语音桥: " + (isEnabled() ? "开" : "关")
                + " | 账号权限: " + (permission ? "已授权" : "未授权")
                + " | 账号: " + accountState
                + " | 服务: " + serviceState
                + (error.isEmpty() ? "" : " | " + error);
    }

    private static boolean isXiaomi(Account item) {
        if (item == null || TextUtils.isEmpty(item.name) || item.type == null) return false;
        return item.type.toLowerCase(Locale.US).contains("xiaomi");
    }

    private static List<Account> readAccounts(Context context) {
        List<Account> result = new ArrayList<>();
        if (context == null || !hasPermission(context)) return result;
        try {
            Account[] accounts = AccountManager.get(context.getApplicationContext()).getAccounts();
            if (accounts == null) return result;
            for (Account item : accounts) if (isXiaomi(item)) result.add(item);
            for (Account item : accounts) if (!isXiaomi(item) && item != null && !TextUtils.isEmpty(item.name)) result.add(item);
        } catch (Throwable error) {
            setError("账号读取失败: " + error.getClass().getSimpleName());
        }
        return result;
    }

    public static String findAccountName(Context context) {
        List<Account> accounts = readAccounts(context);
        for (Account item : accounts) if (isXiaomi(item)) return item.name;
        return accounts.isEmpty() ? null : accounts.get(0).name;
    }

    private static Cursor queryHistory(Context context, String userId) {
        return context.getContentResolver().query(Uri.parse(HISTORY_URI), null,
                "userId=? AND dialog_id=? AND pageSize=? AND timestamp",
                new String[]{userId, "", "6", "0"}, null);
    }

    public static void probe(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        MediaControlDiagnostics.record("VOICE", "probe start");
        if (!hasPermission(app)) {
            MediaControlDiagnostics.record("VOICE", "probe: GET_ACCOUNTS not granted");
            return;
        }
        List<Account> accounts = readAccounts(app);
        StringBuilder types = new StringBuilder();
        for (Account item : accounts) {
            if (types.length() > 0) types.append(',');
            types.append(item.type);
        }
        MediaControlDiagnostics.record("VOICE", "accounts count=" + accounts.size() + " types=[" + types + "]");
        List<String> labels = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < accounts.size(); i++) {
            labels.add(isXiaomi(accounts.get(i)) ? "xiaomi" : "account" + (i + 1));
            ids.add(accounts.get(i).name);
        }
        labels.add("empty");
        ids.add("");
        String working = null;
        for (int i = 0; i < ids.size(); i++) {
            Cursor cursor = null;
            try {
                cursor = queryHistory(app, ids.get(i));
                if (cursor == null) {
                    MediaControlDiagnostics.record("VOICE", "probe user=" + labels.get(i) + " rows=null");
                    continue;
                }
                int count = cursor.getCount();
                MediaControlDiagnostics.record("VOICE", "probe user=" + labels.get(i) + " rows=" + count);
                if (count > 0) {
                    if (working == null) working = ids.get(i);
                    dumpRows(cursor, labels.get(i));
                }
            } catch (Throwable error) {
                MediaControlDiagnostics.record("VOICE", "probe user=" + labels.get(i) + " error=" + shortError(error));
            } finally {
                if (cursor != null) cursor.close();
            }
        }
        Cursor raw = null;
        try {
            raw = app.getContentResolver().query(Uri.parse(HISTORY_URI), null, null, null, null);
            if (raw == null) {
                MediaControlDiagnostics.record("VOICE", "probe no-selection rows=null");
            } else {
                MediaControlDiagnostics.record("VOICE", "probe no-selection rows=" + raw.getCount());
                if (raw.getCount() > 0) {
                    if (working == null) working = ids.get(0);
                    dumpRows(raw, "all");
                }
            }
        } catch (Throwable error) {
            MediaControlDiagnostics.record("VOICE", "probe no-selection error=" + shortError(error));
        } finally {
            if (raw != null) raw.close();
        }
        if (working != null) {
            synchronized (LOCK) {
                account = working;
                lastError = "";
            }
        } else {
            synchronized (LOCK) {
                account = null;
                lastError = "未找到可用的 userId";
            }
            MediaControlDiagnostics.record("VOICE", "probe: no working userId");
        }
    }

    private static void dumpRows(Cursor cursor, String label) {
        try {
            int shown = 0;
            while (cursor.moveToNext() && shown < 6) {
                int instructionIndex = cursor.getColumnIndex("instruction");
                int timestampIndex = cursor.getColumnIndex("timestamp");
                int dialogIndex = cursor.getColumnIndex("dialog_id");
                String raw = instructionIndex >= 0 ? cursor.getString(instructionIndex) : "";
                long timestamp = timestampIndex >= 0 ? cursor.getLong(timestampIndex) : 0;
                String dialog = dialogIndex >= 0 ? cursor.getString(dialogIndex) : "";
                JSONObject instruction = raw == null || raw.isEmpty() ? new JSONObject() : new JSONObject(raw);
                JSONObject header = instruction.optJSONObject("header");
                String namespace = header == null ? "" : header.optString("namespace");
                String instructionName = header == null ? "" : header.optString("name");
                JSONObject payload = instruction.optJSONObject("payload");
                String text = payload == null ? "" : payload.optString("text").trim();
                MediaControlDiagnostics.record("VOICE", "row[" + label + "] " + namespace + "." + instructionName
                        + (text.isEmpty() ? "" : " text=\"" + truncate(text, 80) + "\"")
                        + " ts=" + timestamp + " dialog=" + truncate(dialog, 12));
                shown++;
            }
        } catch (Throwable error) {
            MediaControlDiagnostics.record("VOICE", "dumpRows[" + label + "] error=" + shortError(error));
        }
    }

    private static String shortError(Throwable error) {
        if (error == null) return "null";
        String message = error.getMessage();
        return error.getClass().getSimpleName() + (message == null ? "" : ": " + truncate(message, 120));
    }

    private static void pollOnce() {
        Host current;
        synchronized (LOCK) {
            if (!running || host == null) return;
            current = host;
        }
        if (!isEnabled()) return;
        if (!current.isVoiceActive()) {
            synchronized (LOCK) {
                wasActive = false;
            }
            return;
        }
        boolean justActivated;
        synchronized (LOCK) {
            justActivated = !wasActive;
            if (justActivated) {
                wasActive = true;
                floor = System.currentTimeMillis();
                lastTimestamp = 0;
                lastDialog = "";
            }
        }
        if (justActivated) return;
        Context context = App.get();
        if (context == null) return;
        if (!hasPermission(context)) {
            synchronized (LOCK) {
                if (!"未授予账户权限".equals(lastError)) {
                    lastError = "未授予账户权限";
                    MediaControlDiagnostics.record("VOICE", "GET_ACCOUNTS not granted; tap authorization in diagnostics");
                }
            }
            return;
        }
        String name;
        synchronized (LOCK) {
            name = account;
        }
        if (name == null) {
            List<Account> accounts = readAccounts(context);
            name = accounts.isEmpty() ? "" : accounts.get(0).name;
            synchronized (LOCK) {
                account = name;
            }
        }
        Cursor cursor = null;
        try {
            cursor = queryHistory(context, name);
            if (cursor == null) {
                recordError("provider returned null for " + (name.isEmpty() ? "empty userId" : "account"));
                return;
            }
            String bestDialog = null;
            String bestQuery = null;
            long bestTime = -1;
            long startFloor;
            long previousTimestamp;
            String previousDialog;
            synchronized (LOCK) {
                startFloor = floor;
                previousTimestamp = lastTimestamp;
                previousDialog = lastDialog;
            }
            int timestampIndex = cursor.getColumnIndex("timestamp");
            int instructionIndex = cursor.getColumnIndex("instruction");
            int dialogIndex = cursor.getColumnIndex("dialog_id");
            if (instructionIndex < 0) return;
            while (cursor.moveToNext()) {
                long timestamp = timestampIndex >= 0 ? cursor.getLong(timestampIndex) : 0;
                if (timestamp < startFloor || timestamp < previousTimestamp) continue;
                String dialog = dialogIndex >= 0 ? cursor.getString(dialogIndex) : "";
                if (timestamp == previousTimestamp && TextUtils.equals(dialog, previousDialog)) continue;
                String raw = cursor.getString(instructionIndex);
                if (TextUtils.isEmpty(raw)) continue;
                JSONObject instruction = new JSONObject(raw);
                JSONObject header = instruction.optJSONObject("header");
                if (header == null) continue;
                if (!"Template".equals(header.optString("namespace")) || !"Query".equals(header.optString("name"))) continue;
                JSONObject payload = instruction.optJSONObject("payload");
                String text = payload == null ? "" : payload.optString("text").trim();
                if (text.isEmpty()) continue;
                if (timestamp >= bestTime) {
                    bestTime = timestamp;
                    bestDialog = dialog == null ? "" : dialog;
                    bestQuery = text;
                }
            }
            if (bestQuery != null) {
                synchronized (LOCK) {
                    if (bestTime < lastTimestamp) return;
                    if (bestTime == lastTimestamp && TextUtils.equals(bestDialog, lastDialog)) return;
                    lastTimestamp = bestTime;
                    lastDialog = bestDialog == null ? "" : bestDialog;
                }
                handleQuery(bestQuery, current);
            }
            if (pollErrorLogged) {
                synchronized (LOCK) {
                    pollErrorLogged = false;
                    lastError = "";
                }
            }
        } catch (Throwable error) {
            synchronized (LOCK) {
                account = null;
            }
            recordError(shortError(error));
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private static void recordError(String message) {
        synchronized (LOCK) {
            lastError = "读取失败: " + message;
            if (pollErrorLogged) return;
            pollErrorLogged = true;
        }
        MediaControlDiagnostics.record("VOICE", "provider error " + message);
    }

    private static void setError(String message) {
        synchronized (LOCK) {
            lastError = message == null ? "" : message;
        }
    }

    private static void handleQuery(String query, Host current) {
        VoiceCommand command = parse(query);
        if (command == null) return;
        MediaControlDiagnostics.record("VOICE", "query=\"" + truncate(query, 60) + "\" -> " + command.action
                + (command.seekMs != 0 ? " " + command.seekMs + "ms" : ""));
        // The command is already recognized by XiaoAi; cut its "not supported"
        // spoken reply while TunTV performs the action. Best-effort: some
        // firmware versions reject third-party calls to this service.
        stopXiaoAiSpeech(App.get());
        App.post(() -> {
            Host active;
            synchronized (LOCK) {
                active = host;
                if (!running || active == null || active != current) return;
            }
            if (!active.isVoiceActive()) return;
            active.onVoiceAction(command.action, command.seekMs);
        });
    }

    private static void stopXiaoAiSpeech(Context context) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        for (int i = 0; i < 10; i++) {
            final boolean log = i == 0;
            App.post(() -> {
                try {
                    Intent intent = new Intent("com.xiaomi.mitv.voice.STOPSPEAKING");
                    intent.setComponent(new ComponentName("com.xiaomi.voicecontrol", "com.xiaomi.voicecontrol.VoiceControlService"));
                    ComponentName started = app.startService(intent);
                    if (log) MediaControlDiagnostics.record("VOICE", started == null ? "stop-speaking unavailable" : "stop-speaking sent");
                } catch (Throwable error) {
                    if (log) MediaControlDiagnostics.record("VOICE", "stop-speaking error " + error.getClass().getSimpleName());
                }
            }, i * 150L);
        }
    }

    static VoiceCommand parse(String raw) {
        if (raw == null) return null;
        String query = raw.trim().replaceAll("[\\s，。！？,.!?、：:；;\"'“”‘’]", "");
        query = query.replaceFirst("^(小爱同学|小爱)", "");
        query = query.replaceFirst("^(请|帮我|给我)", "");
        query = query.replaceFirst("(一下|吧|呀|啊)$", "");
        if (query.isEmpty()) return null;
        switch (query) {
            case "暂停":
            case "暂停播放":
            case "停":
            case "停一下":
            case "停下":
            case "别播了":
            case "停止":
            case "停止播放":
                return new VoiceCommand(ACTION_PAUSE, 0);
            case "继续":
            case "继续播放":
            case "接着播":
            case "接着播放":
            case "恢复播放":
            case "播放":
            case "播放视频":
                return new VoiceCommand(ACTION_PLAY, 0);
            case "下一集":
            case "下集":
            case "下一个":
            case "下一集播放":
            case "换下一集":
                return new VoiceCommand(ACTION_NEXT, 0);
            case "上一集":
            case "上集":
            case "上一个":
            case "上一集播放":
            case "换上一集":
                return new VoiceCommand(ACTION_PREV, 0);
            default:
                break;
        }
        Matcher matcher = SEEK.matcher(query);
        if (!matcher.matches()) return null;
        boolean backward = !"快进".equals(matcher.group(1));
        String number = matcher.group(2);
        String unit = matcher.group(3);
        long durationMs = DEFAULT_SEEK_MS;
        if (!TextUtils.isEmpty(number) && !TextUtils.isEmpty(unit)) {
            double value = parseNumber(number);
            if (Double.isNaN(value) || value <= 0) return null;
            long factor;
            if (unit.startsWith("秒")) factor = 1000L;
            else if (unit.startsWith("分")) factor = 60_000L;
            else factor = 3_600_000L;
            double milliseconds = value * factor;
            if (milliseconds < 1000 || milliseconds > 4 * 3_600_000d) return null;
            durationMs = Math.round(milliseconds);
        }
        return new VoiceCommand(ACTION_SEEK, backward ? -durationMs : durationMs);
    }

    private static double parseNumber(String value) {
        if ("半".equals(value)) return 0.5;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
        }
        int total = 0;
        int current = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            int digit = chineseDigit(c);
            if (digit >= 0) {
                current = digit;
            } else if (c == '十') {
                if (current == 0) current = 1;
                total += current * 10;
                current = 0;
            } else if (c == '百') {
                if (current == 0) current = 1;
                total += current * 100;
                current = 0;
            } else {
                return Double.NaN;
            }
        }
        return total + current;
    }

    private static int chineseDigit(char c) {
        switch (c) {
            case '零':
                return 0;
            case '一':
                return 1;
            case '二':
            case '两':
                return 2;
            case '三':
                return 3;
            case '四':
                return 4;
            case '五':
                return 5;
            case '六':
                return 6;
            case '七':
                return 7;
            case '八':
                return 8;
            case '九':
                return 9;
            case '0':
            case '1':
            case '2':
            case '3':
            case '4':
            case '5':
            case '6':
            case '7':
            case '8':
            case '9':
                return c - '0';
            default:
                return -1;
        }
    }

    private static String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    static final class VoiceCommand {
        final String action;
        final long seekMs;

        VoiceCommand(String action, long seekMs) {
            this.action = action;
            this.seekMs = seekMs;
        }
    }
}
