package com.deskbuddy.chip;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;

/** The camera LED, switched with CameraManager instead of termux-torch. No preview, no camera use. */
final class Torch {

    private static CameraManager manager;
    private static String cameraId;
    private static boolean scanned;
    private static boolean userOn;

    private Torch() {
    }

    /** The drawer's flashlight switch (what a blink goes back to). */
    static synchronized boolean isOn() {
        return userOn;
    }

    static synchronized void set(Context ctx, boolean on) {
        userOn = on;
        hardware(ctx, on);
    }

    static synchronized boolean available(Context ctx) {
        scan(ctx);
        return cameraId != null;
    }

    static synchronized void hardware(Context ctx, boolean on) {
        scan(ctx);
        if (cameraId == null) return;
        try {
            manager.setTorchMode(cameraId, on);
        } catch (Exception ignored) {
            // in use by the camera app, or no LED on this phone: nothing to do
        }
    }

    private static void scan(Context ctx) {
        if (scanned) return;
        scanned = true;
        try {
            manager = (CameraManager) ctx.getApplicationContext().getSystemService(Context.CAMERA_SERVICE);
            if (manager == null) return;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics features = manager.getCameraCharacteristics(id);
                Boolean flash = features.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer face = features.get(CameraCharacteristics.LENS_FACING);
                boolean back = face == null || face == CameraCharacteristics.LENS_FACING_BACK;
                if (Boolean.TRUE.equals(flash) && back) {
                    cameraId = id;
                    return;
                }
            }
        } catch (Exception e) {
            manager = null;
            cameraId = null;
        }
    }
}
