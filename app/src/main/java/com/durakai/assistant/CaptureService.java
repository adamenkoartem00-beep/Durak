package com.durakai.assistant;

import android.app.*;
import android.app.Activity;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

public class CaptureService extends Service {
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private TextView bubble;
    private Handler handler;
    private int frames = 0;
    private final Runnable sample = new Runnable() {
        @Override public void run() {
            if (reader != null) {
                Image image = null;
                try {
                    image = reader.acquireLatestImage();
                    if (image != null) {
                        frames++;
                        if (bubble != null) bubble.setText("DURAK AI\nЭкран захвачен\nКадров: " + frames + "\nАнализ: подготовка");
                    }
                } catch (Exception ignored) {
                } finally {
                    if (image != null) image.close();
                }
            }
            if (handler != null) handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        startForeground(7, notification());
    }

    private Notification notification() {
        String channel = "durakai_capture";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(channel, "Durak AI screen capture", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, channel) : new Notification.Builder(this);
        return b.setContentTitle("Durak AI работает").setContentText("Захват экрана раз в секунду").setSmallIcon(android.R.drawable.ic_menu_view).build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        int resultCode = intent.getIntExtra("resultCode", Activity.RESULT_CANCELED);
        android.content.Intent data = intent.getParcelableExtra("data");
        try {
            MediaProjectionManager manager = (MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, data);
            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            int width = metrics.widthPixels, height = metrics.heightPixels, density = metrics.densityDpi;
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            display = projection.createVirtualDisplay("DurakAI", width, height, density, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, handler);
            showBubble();
            handler.post(sample);
        } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    private void showBubble() {
        windowManager = (WindowManager)getSystemService(WINDOW_SERVICE);
        bubble = new TextView(this);
        bubble.setText("DURAK AI\nЗахват запущен");
        bubble.setTextColor(0xffffffff);
        bubble.setBackgroundColor(0xdd20242a);
        bubble.setPadding(18, 14, 18, 14);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.END;
        p.x = 24; p.y = 120;
        windowManager.addView(bubble, p);
    }

    @Override public void onDestroy() {
        if (handler != null) handler.removeCallbacks(sample);
        if (display != null) display.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        if (bubble != null && windowManager != null) windowManager.removeView(bubble);
        super.onDestroy();
    }
    @Override public android.os.IBinder onBind(Intent intent) { return null; }
}
