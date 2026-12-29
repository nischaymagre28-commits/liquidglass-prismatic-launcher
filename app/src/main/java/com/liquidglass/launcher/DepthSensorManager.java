package com.liquidglass.launcher;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Smooth low-pass filtered accelerometer parallax driver for 3D Depth Effect
 * and Dynamic Specular Light Sheen. Automatically pauses in onPause to save battery.
 */
public class DepthSensorManager implements SensorEventListener {
    public interface Listener {
        void onTiltChanged(float tiltX, float tiltY);
    }

    private final SensorManager sensorManager;
    private final Sensor sensor;
    private final Listener listener;
    private boolean registered = false;

    private float smoothX = 0f;
    private float smoothY = 0f;
    private float baseX = 0f;
    private float baseY = 5.0f;
    private boolean calibrated = false;
    private long lastDispatchMs = 0L;

    public DepthSensorManager(Context ctx, Listener listener) {
        this.listener = listener;
        sensorManager = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor s = null;
        if (sensorManager != null) {
            s = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (s == null) {
                s = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }
        sensor = s;
    }

    public void start() {
        if (registered || sensorManager == null || sensor == null) return;
        try {
            calibrated = false;
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            registered = true;
        } catch (Throwable ignored) {
        }
    }

    public void stop() {
        if (!registered || sensorManager == null) return;
        try {
            sensorManager.unregisterListener(this);
        } catch (Throwable ignored) {
        }
        registered = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null || event.values.length < 2) return;
        float gx = event.values[0];
        float gy = event.values[1];
        if (!calibrated) {
            baseX = gx;
            baseY = gy;
            calibrated = true;
        }
        // Gently recenter baseline for comfortable hand angles
        baseX = baseX * 0.992f + gx * 0.008f;
        baseY = baseY * 0.992f + gy * 0.008f;

        float nx = Math.max(-1f, Math.min(1f, (gx - baseX) / 4.2f));
        float ny = Math.max(-1f, Math.min(1f, (gy - baseY) / 4.2f));

        smoothX = smoothX * 0.84f + nx * 0.16f;
        smoothY = smoothY * 0.84f + ny * 0.16f;

        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastDispatchMs >= 16L) { // cap ~60fps dispatch
            lastDispatchMs = now;
            if (listener != null) {
                listener.onTiltChanged(smoothX, smoothY);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
