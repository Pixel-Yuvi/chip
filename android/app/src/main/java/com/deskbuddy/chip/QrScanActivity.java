package com.deskbuddy.chip;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Scan the QR code Chip for Windows shows, so the phone link needs no typing.
 * The code carries the LAN proxy address (<c>http://192.168.x.x:8766/&lt;code&gt;</c>); scanning it saves
 * exactly what pasting it into Settings → Laptop address would.
 */
public final class QrScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    private static final int REQ_CAMERA = 21;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private SurfaceView view;
    private TextView hint;
    private Camera camera;
    private MultiFormatReader reader;
    private final ExecutorService decode = Executors.newSingleThreadExecutor();

    private volatile boolean busy;
    private volatile long lastFrame;
    private volatile boolean accepted;
    private boolean surfaceReady;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        view = new SurfaceView(this);
        view.getHolder().addCallback(this);
        root.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));

        hint = new TextView(this);
        hint.setTextColor(0xFFE9F7FF);
        hint.setTextSize(16);
        hint.setGravity(Gravity.CENTER);
        hint.setText("Point the camera at the QR code in Chip for Windows");
        hint.setBackgroundColor(0x66000000);
        int pad = dp(14);
        hint.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                MATCH, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        hintParams.setMargins(dp(16), dp(16), dp(16), dp(84));
        root.addView(hint, hintParams);

        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams cancelParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        cancelParams.setMargins(dp(16), dp(16), dp(20), dp(20));
        root.addView(cancel, cancelParams);

        setContentView(root);

        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        reader = new MultiFormatReader();
        reader.setHints(hints);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else if (surfaceReady) {
            openCamera();
        }
    }

    @Override
    protected void onPause() {
        closeCamera();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        decode.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] granted) {
        if (code == REQ_CAMERA && granted.length > 0 && granted[0] == PackageManager.PERMISSION_GRANTED) {
            if (surfaceReady) openCamera();
        } else {
            hint.setText("Chip needs the camera to scan the pairing code.");
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        closeCamera();
    }

    private void openCamera() {
        if (camera != null) return;
        try {
            camera = Camera.open();
        } catch (Exception e) {
            hint.setText("No camera available on this device. Paste the address in Settings instead.");
            return;
        }
        try {
            Camera.Parameters params = camera.getParameters();
            if (params.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            Camera.Size best = null;
            for (Camera.Size size : params.getSupportedPreviewSizes()) {
                if (size.width <= 1280 && size.height <= 720
                        && (best == null || size.width * size.height > best.width * best.height)) {
                    best = size;
                }
            }
            if (best != null) params.setPreviewSize(best.width, best.height);
            camera.setParameters(params);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(view.getHolder());
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (Exception e) {
            hint.setText("The camera could not start. Paste the address in Settings instead.");
            closeCamera();
        }
    }

    private void closeCamera() {
        Camera current = camera;
        camera = null;
        if (current == null) return;
        try {
            current.setPreviewCallback(null);
            current.stopPreview();
        } catch (Exception ignored) {
        }
        try {
            current.release();
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera cam) {
        if (busy || accepted || data == null) return;
        long now = System.currentTimeMillis();
        if (now - lastFrame < 250) return;
        lastFrame = now;

        int width = cam.getParameters().getPreviewSize().width;
        int height = cam.getParameters().getPreviewSize().height;
        if (width <= 0 || height <= 0 || data.length < width * height) return;

        byte[] frame = data.clone();
        busy = true;
        decode.execute(() -> {
            try {
                PlanarYUVLuminanceSource source =
                        new PlanarYUVLuminanceSource(frame, width, height, 0, 0, width, height, false);
                BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
                Result result = reader.decodeWithState(bitmap);
                String text = result.getText();
                if (text != null && !text.trim().isEmpty() && !accepted) {
                    accepted = true;
                    runOnUiThread(() -> accept(text.trim()));
                }
            } catch (Exception ignored) {
            } finally {
                busy = false;
            }
        });
    }

    /**
     * Save the scanned address exactly as if it had been pasted into Settings, then close the scanner so the
     * screen underneath is what comes back — the settings page already there, or the face. Never a new copy of
     * the settings page on top of the old one.
     */
    private void accept(String text) {
        String url = Prefs.sanitize(text);
        if (url.isEmpty() || (!url.contains(".") && !url.contains("localhost"))) {
            hint.setText("That QR code has no laptop address in it.");
            accepted = false;
            return;
        }
        ChipApp.get().prefs().setLaptopUrl(url);
        ChipApp.get().reloadUi();
        if (isTaskRoot()) {
            // Opened from the launcher shortcut with no page underneath: show the face, not a dead end.
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
