package com.local.globaleq;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private SharedPreferences sp;
    private float[] gains = new float[10];
    private int bass;
    private int virt;
    private boolean enabled;
    private boolean bootStart;

    private SeekBar[] eqBars = new SeekBar[10];
    private TextView[] eqVals = new TextView[10];
    private SeekBar bassBar, virtBar;
    private TextView bassVal, virtVal;
    private TextView statusChip;
    private final Handler H = new Handler(Looper.getMainLooper());

    /** 单个预设：EQ 曲线（dB，10 段）+ 低音增强 + 空间环绕强度。 */
    private static class Preset {
        final String name;
        final float[] g;
        final int bass;
        final int virt;
        Preset(String n, float[] g, int b, int v) {
            this.name = n; this.g = g; this.bass = b; this.virt = v;
        }
    }

    private static final List<Preset> PRESETS = new ArrayList<>();
    static {
        PRESETS.add(new Preset("平直", new float[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, 0, 0));
        PRESETS.add(new Preset("流行", new float[]{-2, 0, 2, 3, 4, 4, 3, 2, 0, -2}, 200, 150));
        PRESETS.add(new Preset("人声", new float[]{-3, -1, 1, 2, 3, 4, 4, 3, 1, 0}, 100, 200));
        PRESETS.add(new Preset("摇滚", new float[]{5, 4, 2, 0, -1, 0, 2, 4, 5, 3}, 350, 100));
        PRESETS.add(new Preset("低音", new float[]{8, 7, 5, 2, 0, 0, 0, 0, 0, 0}, 600, 0));
        PRESETS.add(new Preset("高音", new float[]{0, 0, 0, 0, 0, 1, 3, 5, 7, 8}, 0, 150));
        PRESETS.add(new Preset("影院", new float[]{2, 1, 0, 0, 0, 0, 1, 2, 3, 4}, 300, 500));
        PRESETS.add(new Preset("青年活力", new float[]{4, 5, 4, 2, 1, 0, 1, 2, 2, 3}, 300, 200));
        PRESETS.add(new Preset("均衡耐听", new float[]{2, 3, 2, 1, 0, 1, 2, 2, 1, 0}, 150, 100));
        PRESETS.add(new Preset("成熟清晰", new float[]{2, 2, 1, 0, 0, 1, 3, 3, 2, 1}, 100, 100));
    }

    // EQ 滑条：0 进度 = -15 dB，150 = 0，300 = +15 dB（每格 0.1 dB）
    private static final int EQ_MAX = 300;
    private static final int EQ_MID = 150;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("ge", MODE_PRIVATE);
        gains = EffectService.loadGains(sp);
        bass = sp.getInt("bass", 0);
        virt = sp.getInt("virt", 0);
        enabled = sp.getBoolean("enabled", false);
        bootStart = sp.getBoolean("bootStart", false);

        EffectService.start(this);
        buildUi();

        H.postDelayed(this::refreshStatus, 500);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        if (statusChip == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        if (!enabled) {
            statusChip.setText("已关闭");
            g.setColor(0x22888888);
            statusChip.setBackground(g);
            statusChip.setTextColor(0xFF9AA5B8);
            return;
        }
        boolean ok = EffectService.controlOk;
        statusChip.setText(ok ? EffectService.statusMsg : "本设备未授权挂总线，效果可能只对部分音源生效");
        g.setColor(ok ? 0x222E7D5B : 0x338A6A1E);
        statusChip.setBackground(g);
        statusChip.setTextColor(ok ? 0xFF57E6A8 : 0xFFE6C46A);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(26), dp(20), dp(20));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0B0E28, 0xFF161030, 0xFF23102C});
        root.setBackground(bg);

        // 标题 + 状态
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("全局音效");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        head.addView(title);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tp);

        statusChip = new TextView(this);
        statusChip.setTextSize(12);
        statusChip.setPadding(dp(12), dp(6), dp(12), dp(6));
        head.addView(statusChip);
        root.addView(head);

        // 总开关
        Switch sw = new Switch(this);
        sw.setText("启用全局音效");
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(17);
        sw.setChecked(enabled);
        LinearLayout.LayoutParams swp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swp.topMargin = dp(18);
        sw.setLayoutParams(swp);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean v) {
                enabled = v;
                sp.edit().putBoolean("enabled", v).apply();
                EffectService s = EffectService.inst;
                if (s != null) s.rebuild();
                else EffectService.start(MainActivity.this);
                refreshStatus();
            }
        });
        root.addView(sw);

        // 预设
        TextView presetLabel = new TextView(this);
        presetLabel.setText("预设");
        presetLabel.setTextColor(0xFF9FB0D0);
        presetLabel.setTextSize(13);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(18);
        presetLabel.setLayoutParams(plp);
        root.addView(presetLabel);

        LinearLayout presetWrap = new LinearLayout(this);
        presetWrap.setOrientation(LinearLayout.VERTICAL);
        presetWrap.setPadding(0, dp(6), 0, 0);
        int rows = (int) Math.ceil(PRESETS.size() / 3.0);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                if (idx >= PRESETS.size()) {
                    // 空位用透明占位，保证同一行按钮等宽
                    View pad = new View(this);
                    LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, dp(44), 1f);
                    pp.rightMargin = dp(8);
                    if (c == 2) pp.rightMargin = 0;
                    pad.setLayoutParams(pp);
                    row.addView(pad);
                    continue;
                }
                Preset p = PRESETS.get(idx);
                Button btn = new Button(this);
                btn.setText(p.name);
                btn.setSingleLine(true);
                btn.setTextSize(13);
                btn.setTextColor(Color.WHITE);
                btn.setPadding(dp(6), dp(8), dp(6), dp(8));
                GradientDrawable bd = new GradientDrawable();
                bd.setCornerRadius(dp(14));
                bd.setColor(0x22FFFFFF);
                btn.setBackground(bd);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(44), 1f);
                bp.rightMargin = dp(8);
                if (c == 2) bp.rightMargin = 0;
                btn.setLayoutParams(bp);
                btn.setOnClickListener(v -> applyPreset(p));
                row.addView(btn);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);
            presetWrap.addView(row);
        }
        root.addView(presetWrap);

        // 滚动区：EQ + 效果
        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svp.topMargin = dp(14);
        sv.setLayoutParams(svp);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < 10; i++) {
            box.addView(eqRow(i));
        }

        box.addView(effectRow("低音增强", bass, v -> bass = v, true));
        box.addView(effectRow("空间环绕", virt, v -> virt = v, false));

        sv.addView(box);
        root.addView(sv);

        // 开机自启
        CheckBox boot = new CheckBox(this);
        boot.setText("开机后自动启用音效");
        boot.setTextColor(Color.WHITE);
        boot.setTextSize(15);
        boot.setChecked(bootStart);
        boot.setOnCheckedChangeListener((b, v) -> {
            bootStart = v;
            sp.edit().putBoolean("bootStart", v).apply();
        });
        root.addView(boot);

        TextView tip = new TextView(this);
        tip.setText("说明：效果挂在系统输出总线上（Legacy 模式）。部分机型/ROM 不允许第三方挂总线，此时效果只对部分音源生效；蓝牙输出上部分效果可能不可用。");
        tip.setTextColor(0xFF8290B0);
        tip.setTextSize(11);
        tip.setLineSpacing(dp(3), 1f);
        root.addView(tip);

        setContentView(root);
    }

    private LinearLayout eqRow(int i) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));

        TextView label = new TextView(this);
        label.setText(freqLabel(EffectService.FREQS[i]));
        label.setTextColor(0xFFC7D2EA);
        label.setTextSize(13);
        label.setWidth(dp(72));
        r.addView(label);

        SeekBar bar = new SeekBar(this);
        bar.setMax(EQ_MAX);
        bar.setProgress((int) (EQ_MID + gains[i] * 10));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        bar.setLayoutParams(bp);
        final int idx = i;
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int pr, boolean fromUser) {
                gains[idx] = (pr - EQ_MID) / 10f;
                if (eqVals[idx] != null) eqVals[idx].setText(fmtDb(gains[idx]));
                EffectService.saveGains(sp, gains);
                EffectService srv = EffectService.inst;
                if (srv != null) srv.applyAll();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        eqBars[i] = bar;
        r.addView(bar);

        TextView val = new TextView(this);
        val.setText(fmtDb(gains[i]));
        val.setTextColor(0xFF78E6F0);
        val.setTextSize(13);
        val.setWidth(dp(86));
        val.setGravity(Gravity.END);
        eqVals[i] = val;
        r.addView(val);
        return r;
    }

    private LinearLayout effectRow(String name, int value,
                                  final java.util.function.IntConsumer setter,
                                  boolean bassRow) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextColor(0xFFC7D2EA);
        label.setTextSize(14);
        label.setWidth(dp(96));
        r.addView(label);

        SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        bar.setProgress(value);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        bar.setLayoutParams(bp);
        TextView val = new TextView(this);
        val.setText(String.valueOf(value));
        val.setTextColor(0xFF78E6F0);
        val.setTextSize(13);
        val.setWidth(dp(70));
        val.setGravity(Gravity.END);
        if (bassRow) { bassVal = val; bassBar = bar; } else { virtVal = val; virtBar = bar; }

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int pr, boolean fromUser) {
                setter.accept(pr);
                val.setText(String.valueOf(pr));
                if (bassRow) sp.edit().putInt("bass", pr).apply();
                else sp.edit().putInt("virt", pr).apply();
                EffectService srv = EffectService.inst;
                if (srv != null) srv.applyAll();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        r.addView(bar);
        r.addView(val);
        return r;
    }

    private void applyPreset(Preset p) {
        for (int i = 0; i < 10; i++) {
            gains[i] = p.g[i];
            if (eqBars[i] != null) eqBars[i].setProgress((int) (EQ_MID + p.g[i] * 10));
            if (eqVals[i] != null) eqVals[i].setText(fmtDb(p.g[i]));
        }
        bass = p.bass;
        virt = p.virt;
        if (bassBar != null) bassBar.setProgress(p.bass);
        if (bassVal != null) bassVal.setText(String.valueOf(p.bass));
        if (virtBar != null) virtBar.setProgress(p.virt);
        if (virtVal != null) virtVal.setText(String.valueOf(p.virt));
        sp.edit().putInt("bass", p.bass).putInt("virt", p.virt).apply();

        EffectService.saveGains(sp, gains);
        EffectService srv = EffectService.inst;
        if (srv != null) srv.applyAll();
    }

    private String fmtDb(float db) {
        return String.format("%+.1f dB", db);
    }

    private String freqLabel(int hz) {
        if (hz >= 1000) return (hz / 1000) + "k";
        return hz + "Hz";
    }

    private int dp(float v) {
        return (int) android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
