package com.dsh.launcher;

import android.app.Application;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 全局异常兜底：把未捕获的崩溃写到 filesDir/last_crash.txt，
 * 方便在机上定位问题（否则闪退后什么都看不到）。
 */
public class DshApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler prev =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                StringWriter sw = new StringWriter();
                throwable.printStackTrace(new PrintWriter(sw));
                File f = new File(getFilesDir(), "last_crash.txt");
                FileOutputStream out = new FileOutputStream(f, false);
                out.write(sw.toString().getBytes("UTF-8"));
                out.close();
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(thread, throwable);
        });
    }
}
