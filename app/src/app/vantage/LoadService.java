package app.vantage;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Keeps a download going while the app is in the background. */
public class LoadService extends Service implements Loads.On {
    private static volatile LoadService live; private long last;
    static void done(Context c) { final LoadService s = live; if (s != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { if (Loads.count() == 0) s.end(); } }); }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() { super.onCreate(); live = this; Loads.on(this); if (Build.VERSION.SDK_INT >= 26) { NotificationChannel ch = new NotificationChannel("load", "Downloads", NotificationManager.IMPORTANCE_LOW); ch.setShowBadge(false); ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch); } }
    @Override public int onStartCommand(Intent i, int f, int id) { try { if (Build.VERSION.SDK_INT >= 29) startForeground(1, note(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(1, note(null)); } catch (RuntimeException e) { stopSelf(); } if (Loads.count() == 0) end(); return START_NOT_STICKY; }
    private Notification note(Loads.Load l) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "load") : new Notification.Builder(this); b.setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true).setOnlyAlertOnce(true).setContentTitle(l == null ? "Downloading a wallpaper" : l.item.title).setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Main.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE));
        if (l != null) b.setContentText(Item.bytes(l.done) + " of " + Item.bytes(l.total)).setProgress(100, Math.round(l.part()*100), false); return b.build();
    }
    @Override public void load(Loads.Load l) { long t = System.currentTimeMillis(); if (l.state != Loads.RUN || t - last < 700) return; last = t; ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(1, note(l)); }
    private void end() { stopForeground(true); stopSelf(); }
    @Override public void onTimeout(int id, int type) { end(); }
    @Override public void onDestroy() { Loads.off(this); live = null; super.onDestroy(); }
}
