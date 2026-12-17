package com.local.globaleq;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.Virtualizer;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/**
 * 全局音效服务：把系统自带的 Equalizer / BassBoost / Virtualizer 挂到
 * 音频会话 0（全局输出总线）。效果链跟随本进程存活，所以用前台服务保活。
 */
public class EffectService extends Service {

    private static final String TAG = "GlobalEq";
    public static EffectService inst;

    private Equalizer eq;
    private BassBoost bass;
    private Virtualizer virt;
    private SharedPreferences sp;

    public static boolean controlOk = false;
    public static String statusMsg = "未启动";

    /** 参考频段（Hz），把设备实际波段就近映射过去。 */
    public static final int[] FREQS = {31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};

    public static void start(Context c) {
        if (c == null) return;
        Intent i = new Intent(c, EffectService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            try { c.startService(i); } catch (Throwable ignored) {}
        }
    }

    public static void stop(Context c) {
        if (c == null) return;
        c.stopService(new Intent(c, EffectService.class));
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        sp = getSharedPreferences("ge", MODE_PRIVATE);
        fg();
        attach();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        applyAll();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        releaseFx();
        if (inst == this) inst = null;
        super.onDestroy();
    }

    private void fg() {
        try {
            String cid = "ge";
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                NotificationChannel ch = new NotificationChannel(cid, "全局音效",
                        NotificationManager.IMPORTANCE_MIN);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
                b = new Notification.Builder(this, cid);
            } else {
                b = new Notification.Builder(this);
            }
            b.setContentTitle("全局音效");
            b.setContentText("音效运行中");
            b.setSmallIcon(android.R.drawable.ic_media_play);
            startForeground(12, b.build());
        } catch (Throwable t) {
            Log.w(TAG, "fg", t);
        }
    }

    private void attach() {
        releaseFx();
        try { eq = new Equalizer(0, 0); } catch (Throwable t) { Log.w(TAG, "eq", t); }
        try { bass = new BassBoost(0, 0); } catch (Throwable t) { Log.w(TAG, "bass", t); }
        try { virt = new Virtualizer(0, 0); } catch (Throwable t) { Log.w(TAG, "virt", t); }
        controlOk = eq != null && eq.hasControl();
        statusMsg = controlOk ? "已接管全局输出" : "本设备未授权挂总线，效果可能只在部分音源生效";
    }

    private void releaseFx() {
        if (eq != null) { try { eq.release(); } catch (Throwable ignored) {} eq = null; }
        if (bass != null) { try { bass.release(); } catch (Throwable ignored) {} bass = null; }
        if (virt != null) { try { virt.release(); } catch (Throwable ignored) {} virt = null; }
    }

    /** 重新挂一次总线（例如开关切换后）。 */
    public void rebuild() {
        attach();
        applyAll();
    }

    public void applyAll() {
        if (sp == null) sp = getSharedPreferences("ge", MODE_PRIVATE);
        boolean on = sp.getBoolean("enabled", false);
        if (!on) {
            disableAll();
            return;
        }
        float[] g = loadGains();
        if (eq != null) {
            try {
                short[] range = eq.getBandLevelRange();
                short n = eq.getNumberOfBands();
                for (short i = 0; i < n; i++) {
                    int f = eq.getCenterFreq(i) / 1000;
                    int best = nearest(f);
                    int lvl = (int) (g[best] * 100);
                    if (lvl > range[1]) lvl = range[1];
                    if (lvl < range[0]) lvl = range[0];
                    eq.setBandLevel(i, (short) lvl);
                }
                eq.setEnabled(true);
            } catch (Throwable t) { Log.w(TAG, "apply eq", t); }
        }
        if (bass != null) {
            try {
                bass.setStrength((short) sp.getInt("bass", 0));
                bass.setEnabled(true);
            } catch (Throwable t) { Log.w(TAG, "apply bass", t); }
        }
        if (virt != null) {
            try {
                virt.setStrength((short) sp.getInt("virt", 0));
                virt.setEnabled(true);
            } catch (Throwable t) { Log.w(TAG, "apply virt", t); }
        }
    }

    private void disableAll() {
        if (eq != null) { try { eq.setEnabled(false); } catch (Throwable ignored) {} }
        if (bass != null) { try { bass.setEnabled(false); } catch (Throwable ignored) {} }
        if (virt != null) { try { virt.setEnabled(false); } catch (Throwable ignored) {} }
    }

    private int nearest(int hz) {
        int best = 0, bestd = Integer.MAX_VALUE;
        for (int j = 0; j < FREQS.length; j++) {
            int d = Math.abs(FREQS[j] - hz);
            if (d < bestd) { bestd = d; best = j; }
        }
        return best;
    }

    public static float[] loadGains(SharedPreferences p) {
        float[] g = new float[FREQS.length];
        String raw = p.getString("gains", "");
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split(",");
            for (int i = 0; i < g.length && i < parts.length; i++) {
                try { g[i] = Float.parseFloat(parts[i]); } catch (Throwable ignored) {}
            }
        }
        return g;
    }

    private float[] loadGains() { return loadGains(sp); }

    public static void saveGains(SharedPreferences p, float[] g) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < g.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(g[i]);
        }
        p.edit().putString("gains", sb.toString()).apply();
    }
}
