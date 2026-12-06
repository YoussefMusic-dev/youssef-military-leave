package com.youssef.leave;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderRx extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try {
            Notifier.check(c);
        } catch (Exception ignored) { }
        Notifier.schedule(c);
    }
}
