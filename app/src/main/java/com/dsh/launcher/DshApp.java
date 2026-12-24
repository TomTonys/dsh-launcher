package com.dsh.launcher;

import android.app.Application;
import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 全局异常兜底：把未捕获的崩溃写到 filesDir/last_crash.txt，
 * 同时尽力再写一份到外部可见的 Android/data/<包名>/files/last_crash.txt，
 * 方便在手机上直接用文件管理器查看（不用 root/adb）。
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

    /** 把异常写到 files/last_crash.txt（+ 外部副本），供设置页显示。 */
    public static void writeCrash(Context ctx, String where, Throwable t) {
        try {
            StringWriter sw = new StringWriter();
            sw.write("[" + where + "]\n");
            if (t != null) t.printStackTrace(new PrintWriter(sw));
            byte[] data = sw.toString().getBytes("UTF-8");
            File f = new File(ctx.getFilesDir(), "last_crash.txt");
            FileOutputStream out = new FileOutputStream(f, false);
            out.write(data);
            out.close();

            // 外部可见副本：Android/data/com.dsh.launcher/files/last_crash.txt
            File ext = ctx.getExternalFilesDir(null);
            if (ext != null) {
                File ef = new File(ext, "last_crash.txt");
                FileOutputStream out2 = new FileOutputStream(ef, false);
                out2.write(data);
                out2.close();
            }
        } catch (Throwable ignored) {
        }
    }
}
