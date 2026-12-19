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
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class CaptureService extends Service {
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private WindowManager.LayoutParams bubbleParams;
    private TextView bubble;
    private Handler handler;
    private int frames = 0;
    private boolean sampling = false;

    private final Runnable sample = new Runnable() {
        @Override public void run() {
            if (!sampling) return;
            Image image = null;
            try {
                if (reader != null) {
                    image = reader.acquireLatestImage();
                    if (image != null) {
                        frames++;
                        if (bubble != null) {
                            String advice = getSharedPreferences("durakai", MODE_PRIVATE)
                                    .getString("last_advice", "");
                            if (advice == null || advice.trim().isEmpty()) {
                                bubble.setText("DURAK AI\\nЭкран захвачен\\nКадров: " + frames
                                        + "\\nВведи карты в приложении для подсказки");
                            } else {
                                bubble.setText("DURAK AI  •  Совет\\n" + advice
                                        + "\\nКадров: " + frames);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                if (bubble != null) bubble.setText("DURAK AI\nОшибка чтения экрана");
            } finally {
                if (image != null) image.close();
            }
            if (sampling && handler != null) handler.postDelayed(this, 1000);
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
        return b.setContentTitle("Durak AI работает")
                .setContentText("Захват экрана раз в секунду")
                .setSmallIcon(android.R.drawable.ic_menu_view).build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (projection != null) return START_NOT_STICKY;
        int resultCode = intent.getIntExtra("resultCode", Activity.RESULT_CANCELED);
        Intent data;
        if (Build.VERSION.SDK_INT >= 33) {
            data = intent.getParcelableExtra("data", Intent.class);
        } else {
            data = intent.getParcelableExtra("data");
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            MediaProjectionManager manager = (MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, data);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopSelf(); }
            }, handler);

            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            int width = metrics.widthPixels, height = metrics.heightPixels, density = metrics.densityDpi;
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            display = projection.createVirtualDisplay("DurakAI", width, height, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, handler);
            showBubble();
            sampling = true;
            handler.post(sample);
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void showBubble() {
        windowManager = (WindowManager)getSystemService(WINDOW_SERVICE);
        bubble = new TextView(this);
        bubble.setText("DURAK AI\nЗахват запущен\nПеретащи окно пальцем");
        bubble.setTextColor(0xffffffff);
        bubble.setBackgroundColor(0xdd20242a);
        bubble.setPadding(18, 14, 18, 14);
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        bubbleParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.END;
        bubbleParams.x = 24;
        bubbleParams.y = 120;

        bubble.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float downX, downY;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = bubbleParams.x;
                        startY = bubbleParams.y;
                        downX = event.getRawX();
                        downY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        bubbleParams.x = startX - (int)(event.getRawX() - downX);
                        bubbleParams.y = startY + (int)(event.getRawY() - downY);
                        if (windowManager != null && bubble.getParent() != null) {
                            windowManager.updateViewLayout(bubble, bubbleParams);
                        }
                        return true;
                    default:
                        return event.getAction() == MotionEvent.ACTION_UP;
                }
            }
        });
        windowManager.addView(bubble, bubbleParams);
    }

    @Override public void onDestroy() {
        sampling = false;
        if (handler != null) handler.removeCallbacks(sample);
        if (display != null) { display.release(); display = null; }
        if (reader != null) { reader.close(); reader = null; }
        if (projection != null) { projection.stop(); projection = null; }
        if (bubble != null && windowManager != null) {
            try { windowManager.removeView(bubble); } catch (Exception ignored) {}
            bubble = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
