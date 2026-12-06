package com.youssef.leave;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootRx extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Notifier.ensureChannel(c);
        Notifier.schedule(c);
    }
}
