package id.agendefault.app;

import android.app.Application;
import android.content.Intent;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Pasang crash handler paling awal: error ditampilkan di layar, bukan crash diam. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                Intent intent = new Intent(this, CrashActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.putExtra("stack", sw.toString());
                startActivity(intent);
            } catch (Throwable ignored) {
                if (previous != null) previous.uncaughtException(thread, error);
            }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        });
    }
}
