package com.durakai.assistant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 42;
    private MediaProjectionManager projectionManager;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        projectionManager = (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(28, 36, 28, 28);
        TextView title = new TextView(this);
        title.setText("DURAK AI  •  тестовая сборка\n\nПомощник пока проверяет захват экрана. Распознавание карт и игровые подсказки ещё не подключены.");
        title.setTextSize(18);
        layout.addView(title);
        Button start = new Button(this);
        start.setText("Разрешить захват экрана");
        layout.addView(start);
        Button stop = new Button(this);
        stop.setText("Остановить помощник");
        layout.addView(stop);
        setContentView(layout);
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent overlay = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(overlay);
                return;
            }
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_CAPTURE);
        });
        stop.setOnClickListener(v -> stopService(new Intent(this, CaptureService.class)));
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK && data != null) {
            Intent service = new Intent(this, CaptureService.class);
            service.putExtra("resultCode", resultCode);
            service.putExtra("data", data);
            startForegroundService(service);
        }
    }
}
