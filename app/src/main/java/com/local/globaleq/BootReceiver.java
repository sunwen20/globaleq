package com.local.globaleq;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** 开机自启：仅在总开关与开机自启都打开时拉起音效服务。 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        if (c == null || i == null) return;
        String a = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a)
                && !"android.intent.action.QUICKBOOT_POWERON".equals(a)
                && !"com.htc.intent.action.QUICKBOOT_POWERON".equals(a)) {
            return;
        }
        SharedPreferences p = c.getSharedPreferences("ge", Context.MODE_PRIVATE);
        if (!p.getBoolean("enabled", false) || !p.getBoolean("bootStart", false)) return;
        EffectService.start(c);
    }
}
