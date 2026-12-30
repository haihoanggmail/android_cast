package com.hachihi.cast;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Point;
import android.media.projection.MediaProjection;
import android.os.*;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.view.WindowManager;
import java.util.concurrent.*;

public final class CastService extends Service {
    static final String START = "com.hachihi.cast.START";
    static final String STOP = "com.hachihi.cast.STOP";
    static final String DATA = "capture";
    static final String QUALITY = "quality";
    static final int PORT = 8765;

    static volatile boolean running = false, ready = false;
    static volatile int viewers = 0, maxViewers = SessionGate.MAX_VIEWERS;
    static volatile String status = "IDLE", url = "", pin = "", error = "", peer = "WAITING";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private volatile boolean stopping;
    private PeerEngine engine;
    private CastServer server;
    private Discovery discovery;
    private Lan.Address lan;
    private ScheduledFuture<?> ticker;
    private long idleSince;

    @Override public IBinder onBind(Intent i) { return null; }

    private void syncTile() {
        try {
            TileService.requestListeningState(this, new ComponentName(this, CastTile.class));
        } catch (Exception ignored) {}
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (STOP.equals(intent.getAction())) { halt(""); return START_NOT_STICKY; }
        if (!START.equals(intent.getAction()) || running) return START_NOT_STICKY;
        Intent consent = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra(DATA, Intent.class)
                : intent.getParcelableExtra(DATA);
        intent.removeExtra(DATA);
        if (consent == null) { stopSelf(); return START_NOT_STICKY; }
        running = true;
        ready = false;
        status = "STARTING";
        error = "";
        url = "";
        pin = "";
        peer = "WAITING";
        viewers = 0;
        syncTile();
        try {
            Notification notification = notification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(41, notification);
            }
        } catch (Exception e) {
            halt("FOREGROUND: " + e.getClass().getSimpleName());
            return START_NOT_STICKY;
        }
        int quality = intent.getIntExtra(QUALITY, 1);
        worker.execute(() -> initialize(consent, quality));
        return START_NOT_STICKY;
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            nm.createNotificationChannel(
                    new NotificationChannel("cast", "HACHIHI Cast", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent open = PendingIntent.getActivity(
                this, 1, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent draw = PendingIntent.getService(
                this, 3, new Intent(this, DrawOverlayService.class).setAction(DrawOverlayService.ACTION_TOGGLE_DRAW),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(
                this, 2, new Intent(this, CastService.class).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "cast")
                : new Notification.Builder(this);
        return b.setContentTitle("HACHIHI Cast")
                .setContentText("Đang chia sẻ / Screen sharing • LAN")
                .setSmallIcon(R.drawable.ic_cast)
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(R.drawable.ic_brush, getString(R.string.notif_action_draw), draw)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dừng / Stop", stop)
                .build();
    }

    private Point displaySize() {
        Point p = new Point();
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm != null) wm.getDefaultDisplay().getRealSize(p);
        return p;
    }

    private void initialize(Intent consent, int quality) {
        try {
            if (stopping) return;
            FileTransferStore.SHARED.init(this);
            lan = Lan.find(this);
            if (lan == null) throw new IllegalStateException("NO_WIFI_IPV4");
            Point p = displaySize();
            engine = new PeerEngine(this, consent, new MediaProjection.Callback() {
                @Override public void onStop() { main.post(() -> halt("PROJECTION_STOPPED")); }
                @Override public void onCapturedContentResize(int w, int h) {
                    try {
                        worker.execute(() -> {
                            if (!stopping && engine != null) {
                                try { engine.resize(w, h); }
                                catch (Exception e) { main.post(() -> halt("RESIZE_FAILED")); }
                            }
                        });
                    } catch (RejectedExecutionException ignored) {}
                }
            }, p.x, p.y, quality, lan);
            if (stopping) { cleanup(); return; }
            server = new CastServer(this, lan, PORT, engine);
            server.start(5_000, false);
            try { discovery = new Discovery(lan, PORT); } catch (Exception ignored) {}
            if (stopping) { cleanup(); return; }
            pin = server.pin();
            url = server.url();
            status = "WAITING";
            ready = true;
            idleSince = SystemClock.elapsedRealtime();
            main.post(() -> {
                if (!stopping && Settings.canDrawOverlays(this)
                        && getSharedPreferences("ui", MODE_PRIVATE).getBoolean("overlay_auto", true)) {
                    try {
                        startService(new Intent(this, DrawOverlayService.class)
                                .setAction(DrawOverlayService.ACTION_SHOW)
                                .putExtra(DrawOverlayService.EXTRA_AUTO, true));
                    } catch (Exception ignored) {}
                }
            });
            ticker = worker.scheduleWithFixedDelay(() -> {
                if (stopping) return;
                try {
                    Lan.Address current = Lan.find(this);
                    if (current == null || !lan.host().equals(current.host())) {
                        main.post(() -> halt("NETWORK_CHANGED"));
                        return;
                    }
                    if (Build.VERSION.SDK_INT < 34) {
                        Point size = displaySize();
                        engine.resize(size.x, size.y);
                    }
                    server.tick();
                    peer = engine.state;
                    int count = server.viewerCount();
                    viewers = count;
                    maxViewers = server.maxViewers();
                    status = count > 0 ? "VIEWER" : "WAITING";
                    if (count > 0) {
                        idleSince = SystemClock.elapsedRealtime();
                    } else if (SystemClock.elapsedRealtime() - idleSince >= 120_000) {
                        main.post(() -> halt("IDLE_TIMEOUT"));
                    }
                } catch (Exception e) {
                    main.post(() -> halt("SESSION_ERROR"));
                }
            }, 1, 1, TimeUnit.SECONDS);
        } catch (Exception e) {
            main.post(() -> halt("START: "
                    + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())));
        }
    }

    private void halt(String reason) {
        if (stopping) return;
        stopping = true;
        ready = false;
        status = "STOPPING";
        if (!reason.isEmpty()) error = reason;
        try {
            worker.execute(() -> {
                cleanup();
                main.post(() -> {
                    running = false;
                    status = "IDLE";
                    url = "";
                    pin = "";
                    peer = "WAITING";
                    viewers = 0;
                    syncTile();
                    stopForeground(STOP_FOREGROUND_REMOVE);
                    stopSelf();
                });
            });
        } catch (RejectedExecutionException e) {
            running = false;
            status = "IDLE";
            url = "";
            pin = "";
            peer = "WAITING";
            viewers = 0;
            syncTile();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private void cleanup() {
        if (ticker != null) { ticker.cancel(false); ticker = null; }
        if (discovery != null) { discovery.close(); discovery = null; }
        if (server != null) { server.stop(); server = null; }
        if (engine != null) { engine.close(); engine = null; }
        DrawStore.SHARED.resetForNewSession();
        if (DrawOverlayService.autoStarted) {
            main.post(() -> {
                try {
                    stopService(new Intent(this, DrawOverlayService.class));
                } catch (Exception ignored) {}
            });
        }
        lan = null;
    }

    @Override public void onDestroy() {
        if (!stopping) {
            stopping = true;
            ready = false;
            try {
                worker.execute(() -> {
                    cleanup();
                    running = false;
                    status = "IDLE";
                    pin = "";
                    url = "";
                    peer = "WAITING";
                    viewers = 0;
                    syncTile();
                });
            } catch (RejectedExecutionException ignored) {}
        }
        worker.shutdown();
        super.onDestroy();
    }
}
