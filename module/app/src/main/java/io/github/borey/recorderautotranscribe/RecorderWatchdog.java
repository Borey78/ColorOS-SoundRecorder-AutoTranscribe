package io.github.borey.recorderautotranscribe;

import android.app.BroadcastOptions;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Optional persisted watchdog jobs that wake the recorder's own conversion job. */
public final class RecorderWatchdog extends JobService {
    private static final int IMMEDIATE = 1129600818;
    private static final int PERIODIC = 1129600817;
    private static final String[] SU_CANDIDATES = {
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/debug_ramdisk/su", "/data/adb/ksu/bin/su", "/data/adb/magisk/su", "su"
    };
    private volatile Process process;

    static void configure(Context context, boolean enabled, boolean immediate) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (!enabled) {
            scheduler.cancel(PERIODIC);
            scheduler.cancel(IMMEDIATE);
            return;
        }
        ComponentName component = new ComponentName(context, RecorderWatchdog.class);
        JobInfo pending = scheduler.getPendingJob(PERIODIC);
        if (pending == null || !pending.isPersisted()) {
            scheduler.schedule(new JobInfo.Builder(PERIODIC, component)
                    .setPersisted(true).setPeriodic(900_000L).build());
        }
        if (immediate && scheduler.getPendingJob(IMMEDIATE) == null) {
            scheduler.schedule(new JobInfo.Builder(IMMEDIATE, component)
                    .setMinimumLatency(0L).build());
        }
    }

    @Override public boolean onStartJob(final JobParameters parameters) {
        new Thread(() -> runWatchdog(parameters), "RecorderWatchdog").start();
        return true;
    }

    private void runWatchdog(JobParameters parameters) {
        boolean retry;
        String outcome;
        try {
            if (!ModuleSettings.load(this).enabled) {
                configure(this, false, false);
                jobFinished(parameters, false);
                return;
            }
            // 1. 优先非 root 唤醒：显式广播 + ContentProvider 轻量探活
            sendScanBroadcast();
            tryNonRootProviderWake();
            // 2. 兜底探测 su（兼容 KernelSU 未授权时不直接崩溃）
            String suBinary = findSuBinary();
            if (suBinary == null) {
                outcome = "已发送非 root 唤醒广播；未检测到可用 su（可在 KernelSU 授权以支持冷启动）";
                retry = false;
            } else {
                String suError = tryRootStartRecorder(suBinary);
                if (suError == null) {
                    sendScanBroadcast();
                    outcome = "已请求启动录音机（su 兜底成功）；等待扫描回执";
                    retry = false;
                } else {
                    outcome = "已发送非 root 唤醒广播；su 兜底未生效（" + suError + "）";
                    retry = false;
                }
            }
        } catch (Exception error) {
            outcome = "后台唤醒失败：" + error.getClass().getSimpleName() + " "
                    + String.valueOf(error.getMessage());
            retry = parameters.getJobId() == IMMEDIATE;
        }
        getSharedPreferences("watchdog", MODE_PRIVATE).edit()
                .putLong("lastAttempt", System.currentTimeMillis())
                .putString("outcome", outcome).apply();
        jobFinished(parameters, retry);
    }

    private void sendScanBroadcast() {
        Intent scan = new Intent(MainHook.SCAN_NOW_ACTION)
                .setPackage(MainHook.TARGET)
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        try {
            android.os.Bundle cfg = getContentResolver().call(ModuleSettings.URI, "get", null, null);
            if (cfg != null) {
                String token = cfg.getString("token");
                if (token != null) scan.putExtra("token", token);
            }
        } catch (Throwable ignored) { }
        if (Build.VERSION.SDK_INT >= 34) {
            sendBroadcast(scan, null,
                    BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
        } else {
            sendBroadcast(scan);
        }
    }

    private void tryNonRootProviderWake() {
        try {
            getContentResolver().getType(Uri.parse("content://com.coloros.soundrecorder.provider/"));
        } catch (Throwable ignored) { }
    }

    private static String findSuBinary() {
        for (String candidate : SU_CANDIDATES) {
            if ("su".equals(candidate)) continue;
            File f = new File(candidate);
            if (f.exists() && f.canExecute()) return candidate;
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(":")) {
                if (dir == null || dir.isEmpty()) continue;
                File f = new File(dir, "su");
                if (f.exists() && f.canExecute()) return f.getAbsolutePath();
            }
        }
        return null;
    }

    private String tryRootStartRecorder(String suBinary) {
        try {
            process = new ProcessBuilder(suBinary, "-c",
                    "am startservice --user 0 -n com.coloros.soundrecorder/"
                            + "com.soundrecorder.convertservice.convert.NewConvertTextService")
                    .redirectErrorStream(true).start();
            if (!process.waitFor(15L, TimeUnit.SECONDS)) {
                process.destroy();
                return "root 启动超时";
            }
            int exitCode = process.exitValue();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (InputStream in = process.getInputStream()) {
                byte[] buffer = new byte[512];
                int total = 0, read;
                while (total < 4096 && (read = in.read(buffer, 0, Math.min(512, 4096 - total))) > 0) {
                    output.write(buffer, 0, read);
                    total += read;
                }
            }
            String text = new String(output.toByteArray(), StandardCharsets.UTF_8);
            if (exitCode != 0 || text.contains("Error") || text.contains("Permission Denial")
                    || text.contains("not found")) {
                return "退出码 " + exitCode;
            }
            return null;
        } catch (Throwable error) {
            return error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
        }
    }

    @Override public boolean onStopJob(JobParameters parameters) {
        Process current = process;
        if (current == null) return true;
        current.destroy();
        return true;
    }
}
