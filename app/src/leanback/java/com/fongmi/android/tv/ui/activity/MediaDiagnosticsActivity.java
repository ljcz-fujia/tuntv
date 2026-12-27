package com.fongmi.android.tv.ui.activity;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.ActivityMediaDiagnosticsBinding;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.utils.MediaControlDiagnostics;
import com.fongmi.android.tv.utils.XiaoAiVoiceBridge;

public class MediaDiagnosticsActivity extends BaseActivity {

    private static final long REFRESH_MS = 500;
    private static final int REQUEST_ACCOUNTS = 1001;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    private ActivityMediaDiagnosticsBinding mBinding;
    private String lastLog = "";
    private String lastInfo = "";

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, MediaDiagnosticsActivity.class));
    }

    @Override
    protected boolean customWall() {
        return false;
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityMediaDiagnosticsBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        MediaControlDiagnostics.ensureReceiver(this);
        MediaControlDiagnostics.record("PAGE", "diagnostics opened");
        refresh();
        handler.postDelayed(refreshTask, REFRESH_MS);
    }

    @Override
    protected void initEvent() {
        mBinding.refresh.setOnClickListener(this::onRefresh);
        mBinding.clear.setOnClickListener(this::onClear);
        mBinding.xiaoai.setOnClickListener(this::onXiaoAi);
    }

    private void onXiaoAi(View view) {
        if (XiaoAiVoiceBridge.hasPermission(this)) {
            XiaoAiVoiceBridge.probe(this);
            refresh();
        } else {
            requestPermissions(new String[]{Manifest.permission.GET_ACCOUNTS}, REQUEST_ACCOUNTS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_ACCOUNTS) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            XiaoAiVoiceBridge.probe(this);
        } else {
            MediaControlDiagnostics.record("VOICE", "GET_ACCOUNTS denied by user");
        }
        refresh();
    }

    private void onRefresh(View view) {
        refresh();
    }

    private void onClear(View view) {
        MediaControlDiagnostics.clear();
        lastLog = "";
        refresh();
    }

    private void refresh() {
        String info = MediaControlDiagnostics.info(this) + "\n" + XiaoAiVoiceBridge.status(this);
        if (!info.equals(lastInfo)) {
            lastInfo = info;
            mBinding.info.setText(info);
        }
        String events = MediaControlDiagnostics.events();
        if (events.equals(lastLog)) return;
        lastLog = events;
        mBinding.log.setText(events);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(refreshTask);
        handler.postDelayed(refreshTask, REFRESH_MS);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refreshTask);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(refreshTask);
        super.onDestroy();
    }
}
