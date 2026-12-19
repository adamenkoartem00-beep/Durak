package com.durakai.assistant;

import android.app.*;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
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

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.nio.ByteBuffer;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class CaptureService extends Service {
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private WindowManager.LayoutParams bubbleParams;
    private TextView bubble;
    private Handler handler;
    private TextRecognizer textRecognizer;
    private final AtomicBoolean ocrBusy = new AtomicBoolean(false);
    private int frames = 0;
    private boolean sampling = false;
    private String latestOcr = "Ожидаю кадр игры…";
    private String latestCardTokens = "Карты пока не подтверждены";

    private final Runnable sample = new Runnable() {
        @Override public void run() {
            if (!sampling) return;
            Image image = null;
            try {
                if (reader != null) {
                    image = reader.acquireLatestImage();
                    if (image != null) {
                        frames++;
                        Bitmap frame = imageToBitmap(image);
                        if (frame != null) runOcr(frame);
                    }
                }
                updateBubble();
            } catch (Exception e) {
                latestOcr = "Не удалось обработать кадр";
                updateBubble();
            } finally {
                if (image != null) image.close();
            }
            if (sampling && handler != null) handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        startForeground(7, notification());
    }

    private Bitmap imageToBitmap(Image image) {
        Image.Plane[] planes = image.getPlanes();
        if (planes == null || planes.length == 0) return null;
        Image.Plane plane = planes[0];
        ByteBuffer buffer = plane.getBuffer();
        int pixelStride = plane.getPixelStride();
        int rowStride = plane.getRowStride();
        int paddedWidth = rowStride / pixelStride;
        Bitmap padded = Bitmap.createBitmap(paddedWidth, image.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            buffer.rewind();
            padded.copyPixelsFromBuffer(buffer);
            return Bitmap.createBitmap(padded, 0, 0, image.getWidth(), image.getHeight());
        } finally {
            if (!padded.isRecycled()) padded.recycle();
        }
    }

    private void runOcr(Bitmap bitmap) {
        if (textRecognizer == null || !ocrBusy.compareAndSet(false, true)) {
            bitmap.recycle();
            return;
        }
        // Focus OCR on the player's card fan. The game controls, counters and
        // overlay diagnostics at the very bottom generate unrelated OCR tokens.
        final int frameHeight = bitmap.getHeight();
        final int roiTop = Math.min(frameHeight - 1, (int)(frameHeight * 0.54f));
        final int roiBottom = Math.max(roiTop + 1, Math.min(frameHeight, (int)(frameHeight * 0.88f)));
        final Bitmap handRegion;
        try {
            handRegion = Bitmap.createBitmap(bitmap, 0, roiTop,
                    bitmap.getWidth(), roiBottom - roiTop);
        } catch (Exception error) {
            if (!bitmap.isRecycled()) bitmap.recycle();
            ocrBusy.set(false);
            latestOcr = "Не удалось выделить область карт";
            if (handler != null) handler.post(this::updateBubble);
            return;
        }
        if (!bitmap.isRecycled()) bitmap.recycle();
        try {
        InputImage input = InputImage.fromBitmap(handRegion, 0);
        textRecognizer.process(input)
                .addOnSuccessListener(result -> {
                    StringBuilder found = new StringBuilder();
                    StringBuilder hand = new StringBuilder();
                    Set<String> cardTokens = new LinkedHashSet<>();
                    for (Text.TextBlock block : result.getTextBlocks()) {
                        for (Text.Line line : block.getLines()) {
                            String value = line.getText().replace('\n', ' ').trim();
                            if (value.isEmpty()) continue;
                            if (found.length() < 220) {
                                if (found.length() > 0) found.append(" · ");
                                found.append(value);
                            }
                            android.graphics.Rect box = line.getBoundingBox();
                            if (box != null && hand.length() < 120) {
                                if (hand.length() > 0) hand.append(" | ");
                                hand.append(value);
                            }
                            CardTextParser.Result parsed = CardTextParser.parse(value);
                            if (parsed.isUsable()) cardTokens.add(parsed.card.toString());
                        }
                    }
                    latestCardTokens = cardTokens.isEmpty()
                            ? "OCR не подтвердил обозначения карт"
                            : "Текстовые совпадения: " + join(cardTokens);
                    latestOcr = hand.length() > 0
                            ? "Рука (OCR, без подтверждения масти): " + hand
                            : (found.length() > 0 ? "Текст на экране: " + found
                            : "Текст не найден — карты могут быть графическими");
                    getSharedPreferences("durakai", MODE_PRIVATE).edit()
                            .putString("last_ocr", latestOcr)
                            .putString("last_card_tokens", latestCardTokens)
                            .apply();
                })
                .addOnFailureListener(error -> latestOcr = "Ошибка распознавания текста")
                .addOnCompleteListener(task -> {
                    if (!handRegion.isRecycled()) handRegion.recycle();
                    ocrBusy.set(false);
                    if (handler != null) handler.post(this::updateBubble);
                });
        } catch (Exception error) {
            if (!handRegion.isRecycled()) handRegion.recycle();
            ocrBusy.set(false);
            latestOcr = "Не удалось запустить распознавание";
            if (handler != null) handler.post(this::updateBubble);
        }
    }

    private String join(Set<String> values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append(", ");
            out.append(value);
        }
        return out.toString();
    }

    private void updateBubble() {
        if (bubble == null) return;
        String advice = getSharedPreferences("durakai", MODE_PRIVATE)
                .getString("last_advice", "");
        String shortOcr = latestOcr;
        if (shortOcr.length() > 95) shortOcr = shortOcr.substring(0, 92) + "…";
        String shortCards = latestCardTokens;
        if (shortCards.length() > 90) shortCards = shortCards.substring(0, 87) + "…";
        if (advice == null || advice.trim().isEmpty()) {
            bubble.setText("DURAK AI\nКадров: " + frames + "\n" + shortCards
                    + "\n" + shortOcr + "\nСовет не рассчитан: состояние партии не подтверждено");
        } else {
            bubble.setText("DURAK AI • Совет\n" + advice + "\n" + shortCards
                    + "\n" + shortOcr + "\nКадров: " + frames);
        }
    }

    private Notification notification() {
        String channel = "durakai_capture";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(channel, "Durak AI screen capture", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, channel) : new Notification.Builder(this);
        return b.setContentTitle("Durak AI работает")
                .setContentText("Захват экрана и локальное распознавание текста")
                .setSmallIcon(android.R.drawable.ic_menu_view).build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (projection != null) return START_NOT_STICKY;
        int resultCode = intent.getIntExtra("resultCode", Activity.RESULT_CANCELED);
        Intent data;
        if (Build.VERSION.SDK_INT >= 33) data = intent.getParcelableExtra("data", Intent.class);
        else data = intent.getParcelableExtra("data");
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
        bubble.setText("DURAK AI\nЗахват и OCR запускаются…\nПеретащи окно пальцем");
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
                        startX = bubbleParams.x; startY = bubbleParams.y;
                        downX = event.getRawX(); downY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        bubbleParams.x = startX - (int)(event.getRawX() - downX);
                        bubbleParams.y = startY + (int)(event.getRawY() - downY);
                        if (windowManager != null && bubble.getParent() != null)
                            windowManager.updateViewLayout(bubble, bubbleParams);
                        return true;
                    default: return event.getAction() == MotionEvent.ACTION_UP;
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
        if (textRecognizer != null) { textRecognizer.close(); textRecognizer = null; }
        if (bubble != null && windowManager != null) {
            try { windowManager.removeView(bubble); } catch (Exception ignored) {}
            bubble = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
