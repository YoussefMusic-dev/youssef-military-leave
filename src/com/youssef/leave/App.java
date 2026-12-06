package com.youssef.leave;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Db.get(this);
        Notifier.ensureChannel(this);
        Notifier.schedule(this);
    }
}
