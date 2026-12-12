package be.rst.tiksave;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.util.concurrent.atomic.AtomicInteger;

public class DownloadService extends Service {
    private static final String CH = "dl";
    private static final int FG_ID = 1;
    private final AtomicInteger running = new AtomicInteger();
    private int resultId = 100;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(new NotificationChannel(CH, "Téléchargements", NotificationManager.IMPORTANCE_LOW));
        Notification n = build("Récupération du média…", android.R.drawable.stat_sys_download, true);
        if (Build.VERSION.SDK_INT >= 29) startForeground(FG_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(FG_ID, n);

        String url = intent == null ? null : intent.getStringExtra("url");
        if (url == null) { finishIfIdle(); return START_NOT_STICKY; }
        running.incrementAndGet();
        attempt(nm, url, 1, resultId++);
        return START_NOT_STICKY;
    }

    private void attempt(NotificationManager nm, String url, int n, int nid) {
        Downloader.run(this, url, (ok, msg, retry) -> {
            if (retry && n < MAX_TRIES) {
                nm.notify(nid, build("X n'a pas encore rendu la vidéo disponible, nouvel essai dans 1 min (" + n + "/" + MAX_TRIES + ")",
                        android.R.drawable.stat_sys_download, true));
                retryHandler.postDelayed(() -> attempt(nm, url, n + 1, nid), 60_000);
                return;
            }
            nm.notify(nid, build(retry ? "Échec : vidéo X toujours indisponible" : msg,
                    ok ? android.R.drawable.stat_sys_download_done : android.R.drawable.stat_notify_error, false));
            running.decrementAndGet();
            finishIfIdle();
        }, n > 1);
    }

    private static final int MAX_TRIES = 12;
    private final android.os.Handler retryHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    private void finishIfIdle() {
        if (running.get() > 0) return;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification build(String text, int icon, boolean ongoing) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH)
                .setSmallIcon(icon)
                .setContentTitle("TikSave")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .setTimeoutAfter(ongoing ? 0 : 15000)
                .build();
    }
}
