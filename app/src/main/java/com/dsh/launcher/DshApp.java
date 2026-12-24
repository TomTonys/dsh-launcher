package com.dsh.launcher;

import android.app.Application;
import android.content.Context;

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
            writeCrash(this, "uncaught", throwable);
            if (prev != null) prev.uncaughtException(thread, throwable);
        });
    }

    /** 把异常写到 files/last_crash.txt，供设置页显示。 */
    public static void writeCrash(Context ctx, String where, Throwable t) {
        try {
            StringWriter sw = new StringWriter();
            sw.write("[" + where + "]\n");
            if (t != null) t.printStackTrace(new PrintWriter(sw));
            File f = new File(ctx.getFilesDir(), "last_crash.txt");
            FileOutputStream out = new FileOutputStream(f, false);
            out.write(sw.toString().getBytes("UTF-8"));
            out.close();
        } catch (Throwable ignored) {
        }
    }
}
