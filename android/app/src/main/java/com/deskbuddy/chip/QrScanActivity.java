package com.deskbuddy.chip;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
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
 *
 * <p>Drawn in the same pixel language as the face: black, cyan brackets, a line that sweeps the box, and one
 * plain sentence at the bottom that says what to do next.
 */
public final class QrScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    private static final int REQ_CAMERA = 21;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int EYE = 0xFF4DE8FF;
    private static final int FG = 0xFFE9F7FF;
    private static final int MUTED = 0xFF6F8796;
    private static final int GOOD = 0xFF5DFFA8;
    private static final int BAD = 0xFFFF5D6C;

    private SurfaceView view;
    private Viewfinder box;
    private TextView title;
    private TextView hint;
    private TextView torchButton;
    private Camera camera;
    private MultiFormatReader reader;
    private final ExecutorService decode = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean busy;
    private volatile long lastFrame;
    private volatile boolean accepted;
    private boolean surfaceReady;
    private boolean torchOn;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        view = new SurfaceView(this);
        view.getHolder().addCallback(this);
        root.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));

        box = new Viewfinder(this);
        root.addView(box, new FrameLayout.LayoutParams(MATCH, MATCH));

        // top strip: what to do, and a way out
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        top.setPadding(dp(20), dp(46), dp(20), dp(14));

        TextView mark = new TextView(this);
        mark.setText("CHIP");
        mark.setTextColor(EYE);
        mark.setTextSize(14);
        mark.setLetterSpacing(0.34f);
        mark.setTypeface(mono());
        mark.setGravity(Gravity.CENTER);
        top.addView(mark);

        title = new TextView(this);
        title.setText("Scan the code on your PC");
        title.setTextColor(FG);
        title.setTextSize(20);
        title.setTypeface(mono());
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(8), 0, 0);
        top.addView(title);
        root.addView(top, new FrameLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));

        // bottom strip: the hint, the torch, and Cancel
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(dp(20), dp(12), dp(20), dp(24));

        hint = new TextView(this);
        hint.setText("Hold the phone about a hand away. The code is in the Pair sheet in Chip for Windows.");
        hint.setTextColor(MUTED);
        hint.setTextSize(16);
        hint.setTypeface(mono());
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(3), 1f);
        bottom.addView(hint, new LinearLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        actions.setPadding(0, dp(16), 0, 0);

        torchButton = pixelButton("Light: off", false);
        torchButton.setOnClickListener(v -> toggleTorch());
        actions.addView(torchButton, actionParams());

        TextView cancel = pixelButton("Cancel", true);
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cancelParams = actionParams();
        cancelParams.setMargins(dp(10), 0, 0, 0);
        actions.addView(cancel, cancelParams);

        bottom.addView(actions, new LinearLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(bottom, new FrameLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        setContentView(root);

        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        reader = new MultiFormatReader();
        reader.setHints(hints);
    }

    private LinearLayout.LayoutParams actionParams() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        box.animate(true);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            hidePermissionAdvice();
            if (surfaceReady) openCamera();
        }
    }

    @Override
    protected void onPause() {
        box.animate(false);
        closeCamera();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        decode.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] granted) {
        if (code != REQ_CAMERA) return;
        if (granted.length > 0 && granted[0] == PackageManager.PERMISSION_GRANTED) {
            hidePermissionAdvice();
            if (surfaceReady) openCamera();
            return;
        }
        boolean again = shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
        showPermissionAdvice(again);
    }

    /**
     * After a "no", Android stops showing the system box. The only way back is the app's own page in
     * Settings, so the screen says that and offers one tap to it — never a dead scanner.
     */
    private void showPermissionAdvice(boolean canAskAgain) {
        box.animate(false);
        title.setText("Camera is off for Chip");
        title.setTextColor(BAD);
        hint.setTextColor(FG);
        hint.setText(canAskAgain
                ? "Chip needs the camera to read the code. Tap Allow in the box, or paste the address in Settings."
                : "Chip needs the camera to read the code. Turn on Camera for Chip, or paste the address in Settings.");
        if (!canAskAgain) {
            torchButton.setText("App info");
            torchButton.setVisibility(View.VISIBLE);
            torchButton.setOnClickListener(v -> {
                Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null));
                info.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(info);
                } catch (Exception ignored) {
                }
            });
        } else {
            torchButton.setVisibility(View.GONE);
        }
    }

    private void hidePermissionAdvice() {
        title.setText("Scan the code on your PC");
        title.setTextColor(FG);
        hint.setTextColor(MUTED);
        hint.setText("Hold the phone about a hand away. The code is in the Pair sheet in Chip for Windows.");
        torchButton.setVisibility(View.VISIBLE);
        torchButton.setOnClickListener(v -> toggleTorch());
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
            title.setText("No camera here");
            title.setTextColor(BAD);
            hint.setTextColor(FG);
            hint.setText("Paste the address in Settings instead. The Pair sheet shows it under the code.");
            box.animate(false);
            return;
        }
        try {
            Camera.Parameters params = camera.getParameters();
            if (params.getSupportedFocusModes() != null
                    && params.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            Camera.Size best = null;
            if (params.getSupportedPreviewSizes() != null) {
                for (Camera.Size size : params.getSupportedPreviewSizes()) {
                    if (size.width <= 1280 && size.height <= 720
                            && (best == null || size.width * size.height > best.width * best.height)) {
                        best = size;
                    }
                }
            }
            if (best != null) params.setPreviewSize(best.width, best.height);
            camera.setParameters(params);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(view.getHolder());
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (Exception e) {
            title.setText("The camera did not start");
            title.setTextColor(BAD);
            hint.setTextColor(FG);
            hint.setText("Close other camera apps, then open the scanner again. Or paste the address in Settings.");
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
        torchOn = false;
        torchButton.setText("Light: off");
        torchButton.setTextColor(0xFFA9C2D1);
        torchButton.setBackground(pixelBg(0xFF0F1D26));
    }

    /** A QR code is dark ink, so the light helps at night and costs nothing in the day. */
    private void toggleTorch() {
        Camera current = camera;
        if (current == null) return;
        try {
            Camera.Parameters params = current.getParameters();
            if (params.getSupportedFlashModes() == null
                    || !params.getSupportedFlashModes().contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                hint.setText("This camera has no light. Use a bright room instead.");
                return;
            }
            torchOn = !torchOn;
            params.setFlashMode(torchOn ? Camera.Parameters.FLASH_MODE_TORCH
                    : Camera.Parameters.FLASH_MODE_OFF);
            current.setParameters(params);
            torchButton.setText(torchOn ? "Light: on" : "Light: off");
            torchButton.setTextColor(torchOn ? 0xFF052029 : 0xFFA9C2D1);
            torchButton.setBackground(torchOn ? pixelBg(EYE) : pixelBg(0xFF0F1D26));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera cam) {
        if (busy || accepted || data == null) return;
        long now = System.currentTimeMillis();
        if (now - lastFrame < 200) return;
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
            hint.setTextColor(BAD);
            hint.setText("That code has no laptop address in it. Use the code in Chip for Windows.");
            accepted = false;
            return;
        }
        ChipApp.get().prefs().setLaptopUrl(url);
        ChipApp.get().reloadUi();

        // Show the result on the phone itself: the hand-off is invisible otherwise, and a silent scanner
        // reads as a broken one.
        box.animate(false);
        box.setFound(true);
        title.setText("Linked");
        title.setTextColor(GOOD);
        hint.setTextColor(GOOD);
        hint.setText(readable(url));
        torchButton.setVisibility(View.GONE);

        ui.postDelayed(() -> {
            if (isTaskRoot()) {
                // Opened from the launcher shortcut with no page underneath: show the face, not a dead end.
                startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            }
            finish();
        }, 900);
    }

    /** The address without the scheme, so the line reads like a place and not a URL dump. */
    private static String readable(String url) {
        String value = url.replaceFirst("^https?://", "");
        int slash = value.indexOf('/');
        if (slash < 0) return "Linked to " + value;
        String host = value.substring(0, slash);
        String code = value.substring(slash + 1);
        return "Linked to " + host + " with code " + code;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static Typeface mono() {
        return Typeface.create("monospace", Typeface.NORMAL);
    }

    private TextView pixelButton(String label, boolean primary) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(mono());
        button.setTextSize(18);
        button.setLetterSpacing(0.06f);
        button.setSingleLine(true);
        button.setPadding(dp(14), dp(12), dp(14), dp(12));
        button.setTextColor(primary ? 0xFF052029 : 0xFFA9C2D1);
        button.setBackground(pixelBg(primary ? EYE : 0xFF0F1D26));
        return button;
    }

    private GradientDrawable pixelBg(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(0);
        return shape;
    }

    /**
     * The box the user aims with: a dimmed frame, four cyan corners and a line that sweeps down. The line is
     * the only motion, so the eye follows it and the camera picture stays clear.
     */
    private static final class Viewfinder extends View {
        private final Paint dim = new Paint();
        private final Paint bracket = new Paint();
        private final Paint line = new Paint();
        private final RectF frame = new RectF();
        private float sweep;
        private boolean running;
        private boolean found;

        Viewfinder(android.content.Context context) {
            super(context);
            dim.setColor(0x8C000000);
            bracket.setColor(EYE);
            bracket.setStyle(Paint.Style.STROKE);
            bracket.setStrokeCap(Paint.Cap.BUTT);
            line.setColor(EYE);
        }

        void setFound(boolean value) {
            found = value;
            bracket.setColor(value ? GOOD : EYE);
            line.setColor(value ? GOOD : EYE);
            invalidate();
        }

        void animate(boolean on) {
            running = on;
            if (on) {
                sweep = 0f;
                postInvalidateOnAnimation();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float side = Math.min(w * 0.76f, h * 0.46f);
            float left = (w - side) / 2f;
            float top = h * 0.24f;
            frame.set(left, top, left + side, top + side);

            // dim everything but the box
            canvas.drawRect(0, 0, w, frame.top, dim);
            canvas.drawRect(0, frame.bottom, w, h, dim);
            canvas.drawRect(0, frame.top, frame.left, frame.bottom, dim);
            canvas.drawRect(frame.right, frame.top, w, frame.bottom, dim);

            bracket.setStrokeWidth(dp(3));
            float arm = side * 0.18f;
            // four corners, drawn as pairs of lines
            canvas.drawLine(frame.left, frame.top, frame.left + arm, frame.top, bracket);
            canvas.drawLine(frame.left, frame.top, frame.left, frame.top + arm, bracket);
            canvas.drawLine(frame.right, frame.top, frame.right - arm, frame.top, bracket);
            canvas.drawLine(frame.right, frame.top, frame.right, frame.top + arm, bracket);
            canvas.drawLine(frame.left, frame.bottom, frame.left + arm, frame.bottom, bracket);
            canvas.drawLine(frame.left, frame.bottom, frame.left, frame.bottom - arm, bracket);
            canvas.drawLine(frame.right, frame.bottom, frame.right - arm, frame.bottom, bracket);
            canvas.drawLine(frame.right, frame.bottom, frame.right, frame.bottom - arm, bracket);

            if (running) {
                line.setStrokeWidth(dp(2));
                line.setAlpha(210);
                float y = frame.top + (frame.height() * sweep);
                canvas.drawLine(frame.left + dp(4), y, frame.right - dp(4), y, line);
                sweep += 0.018f;
                if (sweep > 1f) sweep = 0f;
                postInvalidateOnAnimation();
            }
        }

        private float dp(int value) {
            return value * getResources().getDisplayMetrics().density;
        }
    }
}
