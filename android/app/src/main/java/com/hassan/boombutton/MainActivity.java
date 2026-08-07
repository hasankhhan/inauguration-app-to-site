package com.hassan.boombutton;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final String TAG = "BoomButton";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<MediaPlayer> activePlayers = new ArrayList<>();
    private volatile long sequenceStartedAt;
    private volatile String sequenceEventId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            hideSystemBars();
        } catch (Throwable error) {
            Log.w(TAG, "Full-screen mode is unavailable on this device", error);
        }

        BuzzerView view = new BuzzerView(this);
        view.setContentDescription("C-ARTS Digital Transformation Portal official launch button. Double tap to start.");
        view.setOnSequenceListener(new BuzzerView.OnSequenceListener() {
            @Override public void onPressed() {
                sequenceStartedAt = System.currentTimeMillis();
                sequenceEventId = UUID.randomUUID().toString();
                playProfessionalStart();
                notifyWebsiteProgressStarted();
            }
            @Override public void onProgressMilestone(int percent) { playProgressHaptic(percent); }
            @Override public void onSequenceComplete() { playCompletionHaptic(); }
        });
        setContentView(view);
    }

    private void hideSystemBars() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void playProfessionalStart() {
        playMedia(R.raw.button_press, 0.88f);
        playMedia(R.raw.progress_riser, 0.52f);
        playPressHaptic();
    }

    private void playMedia(int soundResource, float volume) {
        try {
            MediaPlayer player = MediaPlayer.create(this, soundResource);
            if (player != null) {
                player.setVolume(volume, volume);
                activePlayers.add(player);
                player.setOnCompletionListener(mp -> {
                    activePlayers.remove(mp);
                    mp.release();
                });
                player.start();
            }
        } catch (Throwable error) {
            Log.e(TAG, "Professional sound playback failed; continuing the visual sequence", error);
        }
    }

    private Vibrator getVibrator() {
        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        return vibrator != null && vibrator.hasVibrator() ? vibrator : null;
    }

    private void playPressHaptic() {
        Vibrator vibrator = getVibrator();
        if (vibrator == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            vibrator.vibrate(VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.45f, 38)
                    .compose());
        } else {
            vibrateWaveform(vibrator, new long[]{0, 24, 32, 36}, new int[]{0, 210, 0, 105});
        }
    }

    private void playProgressHaptic(int percent) {
        Vibrator vibrator = getVibrator();
        if (vibrator == null) return;
        float strength = percent == 50 ? 0.42f : 0.30f;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            vibrator.vibrate(VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, strength)
                    .compose());
        } else {
            vibrateWaveform(vibrator, new long[]{0, 16}, new int[]{0, percent == 50 ? 105 : 78});
        }
    }

    private void playCompletionHaptic() {
        Vibrator vibrator = getVibrator();
        if (vibrator == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            vibrator.vibrate(VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.82f, 75)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f, 55)
                    .compose());
        } else {
            vibrateWaveform(vibrator,
                    new long[]{0, 70, 34, 95, 45, 42},
                    new int[]{0, 255, 0, 205, 0, 115});
        }
    }

    private void vibrateWaveform(Vibrator vibrator, long[] timings, int[] amplitudes) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1));
        } else {
            vibrator.vibrate(timings, -1);
        }
    }

    /**
     * Sends the launch event immediately so the companion site can persist it before the local
     * progress and celebration sequence finishes. The visual show remains fully usable offline.
     */
    private void notifyWebsiteProgressStarted() {
        Uri uri = Uri.parse(BuildConfig.LAUNCH_WEBSITE_URL.trim()).buildUpon()
                .encodedPath("/api/trigger")
                .clearQuery()
                .build();
        String payload = "{"
                + "\"eventId\":\"" + sequenceEventId + "\","
                + "\"startedAt\":" + sequenceStartedAt + ","
                + "\"progressDurationMs\":9200,"
                + "\"celebrationDurationMs\":4200"
                + "}";
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(uri.toString()).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("User-Agent", "BoomButton-Android/1.11");
                if (!BuildConfig.LAUNCH_API_TOKEN.trim().isEmpty()) {
                    connection.setRequestProperty(
                            "X-Launch-Token", BuildConfig.LAUNCH_API_TOKEN.trim());
                }
                byte[] body = payload.getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(body.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body);
                }
                connection.getResponseCode();
            } catch (Exception error) {
                Log.w(TAG, "Website launch event could not be delivered", error);
                // The show must still run offline; opening the browser later gives the user feedback.
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "website-progress-trigger").start();
    }

    @Override protected void onResume() {
        super.onResume();
        try {
            hideSystemBars();
        } catch (Throwable error) {
            Log.w(TAG, "Could not restore full-screen mode", error);
        }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        for (MediaPlayer player : new ArrayList<>(activePlayers)) player.release();
        activePlayers.clear();
        super.onDestroy();
    }

    public static final class BuzzerView extends View {
        interface OnSequenceListener {
            void onPressed();
            void onProgressMilestone(int percent);
            void onSequenceComplete();
        }

        private static final long PROGRESS_START = 120;
        private static final long SEQUENCE_COMPLETE = 9200;
        private static final long FINISH = SEQUENCE_COMPLETE;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final Handler handler = new Handler(Looper.getMainLooper());
        private OnSequenceListener listener;
        private long startedAt = -1L;
        private boolean running;
        private boolean completed;
        private float buttonCx;
        private float buttonCy;
        private float buttonRadiusX;
        private float buttonRadiusY;
        private Throwable renderFailure;

        BuzzerView(Context context) {
            super(context);
            setFocusable(true);
            setClickable(true);
            stroke.setStyle(Paint.Style.STROKE);
        }

        void setOnSequenceListener(OnSequenceListener value) { listener = value; }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (renderFailure != null) {
                drawSafeFallback(canvas);
                return;
            }
            int savedState = canvas.save();
            try {
                drawAnimatedScene(canvas);
                canvas.restoreToCount(savedState);
            } catch (Throwable error) {
                renderFailure = error;
                Log.e(TAG, "Advanced renderer failed; switching to safe renderer", error);
                canvas.restoreToCount(savedState);
                drawSafeFallback(canvas);
            }
        }

        private void drawAnimatedScene(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            drawBackground(canvas, w, h);
            drawOfficialCopy(canvas, w, h);

            long elapsed = running ? System.currentTimeMillis() - startedAt : 0;
            float shakeX = 0f;
            float shakeY = 0f;
            if (running && elapsed < 360) {
                float power = 7f;
                shakeX = (float) Math.sin(elapsed * 0.135) * power;
                shakeY = (float) Math.cos(elapsed * 0.174) * power * 0.7f;
            }

            canvas.save();
            canvas.translate(shakeX, shakeY);
            boolean pressed = running || completed;
            drawButton(canvas, w, h, pressed, elapsed);
            if (!completed && (!running || elapsed < SEQUENCE_COMPLETE)) drawLightning(canvas, w, h, elapsed);
            canvas.restore();

            if (running) {
                drawSequenceUi(canvas, w, h, elapsed);
                if (elapsed < FINISH) postInvalidateOnAnimation();
                else markCompleted();
            } else if (completed) {
                drawCompletedHint(canvas, w, h);
            } else {
                drawHint(canvas, w, h);
            }
        }

        private void drawSafeFallback(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            buttonCx = w * .5f;
            buttonCy = h * .53f;
            buttonRadiusX = w * .36f;
            buttonRadiusY = w * .27f;
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF87AECA);
            canvas.drawRect(0, 0, w, h, paint);
            drawOfficialCopy(canvas, w, h);
            paint.setColor(0xFF252B33);
            canvas.drawOval(w * .17f, h * .48f, w * .83f, h * .65f, paint);
            paint.setColor(0xFFFF3824);
            canvas.drawOval(w * .23f, h * .43f, w * .77f, h * .58f, paint);

            long elapsed = running ? System.currentTimeMillis() - startedAt : 0;
            String label = "TAP THE BUTTON";
            if (running) label = "SENDING…";
            else if (completed) label = "SEQUENCE COMPLETE";
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(label.length() == 1 ? w * .25f : w * .07f);
            paint.setColor(Color.WHITE);
            canvas.drawText(label, w * .5f, h * .30f, paint);
            if (running && elapsed < SEQUENCE_COMPLETE) {
                float progress = progressFor(elapsed);
                paint.setColor(0x66FFFFFF);
                canvas.drawRoundRect(w * .14f, h * .35f, w * .86f, h * .39f,
                        w * .02f, w * .02f, paint);
                paint.setColor(0xFFFFB300);
                canvas.drawRoundRect(w * .14f, h * .35f,
                        w * (.14f + .72f * progress), h * .39f,
                        w * .02f, w * .02f, paint);
            }
            if (running && elapsed < FINISH) postInvalidateOnAnimation();
            else if (running && elapsed >= FINISH) markCompleted();
        }

        private void drawBackground(Canvas canvas, float w, float h) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{Color.rgb(111, 151, 183), Color.rgb(184, 216, 233), Color.rgb(119, 158, 188)},
                    new float[]{0f, .48f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(new RadialGradient(w * .5f, h * .47f, w * .68f,
                    new int[]{0xA8F4FDFF, 0x1FFFFFFF, 0x007FA8C6},
                    new float[]{0f, .58f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            stroke.setStrokeWidth(Math.max(1f, w / 480f));
            stroke.setColor(0x3386B5D4);
            float grid = w / 7f;
            for (float x = 0; x <= w; x += grid) canvas.drawLine(x, 0, x, h * .58f, stroke);
            for (float y = 0; y < h * .58f; y += grid) canvas.drawLine(0, y, w, y, stroke);

            float horizon = h * .58f;
            for (int i = -5; i <= 5; i++) {
                float topX = w * .5f + i * w * .08f;
                float bottomX = w * .5f + i * w * .31f;
                canvas.drawLine(topX, horizon, bottomX, h, stroke);
            }
            float y = horizon;
            float step = h * .045f;
            while (y < h) {
                canvas.drawLine(0, y, w, y, stroke);
                y += step;
                step *= 1.22f;
            }
            drawTechMarks(canvas, w, h);
        }

        private void drawTechMarks(Canvas canvas, float w, float h) {
            stroke.setStrokeWidth(w * .007f);
            stroke.setStrokeCap(Paint.Cap.SQUARE);
            stroke.setColor(0x4DE4F3FC);
            float[][] marks = {
                    {.035f, .045f, .23f}, {.76f, .105f, .18f}
            };
            for (float[] m : marks) {
                float x = w * m[0], y = h * m[1], length = w * m[2];
                canvas.drawLine(x, y, x + length, y, stroke);
                canvas.drawLine(x, y + h * .012f, x + length * .76f, y + h * .012f, stroke);
                canvas.drawLine(x, y + h * .024f, x + length * .48f, y + h * .024f, stroke);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x47EDF8FF);
            canvas.drawRect(w * .03f, h * .215f, w * .045f, h * .262f, paint);
            canvas.drawRect(w * .515f, h * .108f, w * .528f, h * .143f, paint);
        }

        private void drawOfficialCopy(Canvas canvas, float w, float h) {
            float unit = Math.min(w, h);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);

            paint.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(unit * .034f);
            paint.setLetterSpacing(.08f);
            paint.setColor(0xEAF7FBFF);
            canvas.drawText("CENTER FOR AUTISM REHABILITATION", w * .5f, h * .079f, paint);
            canvas.drawText("AND TRAINING SINDH (C-ARTS)", w * .5f, h * .104f, paint);

            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(1f, w * .0025f));
            stroke.setColor(0xB8FFD86A);
            canvas.drawLine(w * .18f, h * .123f, w * .82f, h * .123f, stroke);

            paint.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(unit * .05f);
            paint.setLetterSpacing(.035f);
            paint.setColor(0xFFF8FCFF);
            canvas.drawText("C-ARTS DIGITAL TRANSFORMATION PORTAL", w * .5f, h * .155f, paint);

            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            paint.setTextSize(unit * .028f);
            paint.setLetterSpacing(.08f);
            paint.setColor(0xE5FFD86A);
            canvas.drawText("CHIEF GUEST", w * .5f, h * .183f, paint);

            paint.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(unit * .04f);
            paint.setLetterSpacing(.02f);
            paint.setColor(0xFFF8FCFF);
            canvas.drawText("HER EXCELLENCY ASEEFA BHUTTO ZARDARI", w * .5f, h * .209f, paint);

            paint.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
            paint.setTextSize(unit * .026f);
            paint.setLetterSpacing(.025f);
            paint.setColor(0xCBDDEBF3);
            canvas.drawText("FIRST LADY OF THE ISLAMIC REPUBLIC OF PAKISTAN", w * .5f, h * .232f, paint);

            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            paint.setTextSize(unit * .026f);
            paint.setLetterSpacing(.09f);
            paint.setColor(0xCBEAF5FA);
            canvas.drawText("C-ARTS DIGITAL TRANSFORMATION INITIATIVE  •  2026",
                    w * .5f, h * .94f, paint);
        }

        private void drawButton(Canvas canvas, float w, float h, boolean pressed, long elapsed) {
            buttonCx = w * .5f;
            buttonCy = h * .535f;
            float pulse = 1f;
            float bw = w * .63f * pulse;
            float baseH = h * .13f * pulse;
            float redH = h * .105f * pulse;
            float down = pressed ? h * .022f : 0f;
            float topY = buttonCy - redH * .60f + down;
            buttonRadiusX = bw * .5f;
            buttonRadiusY = baseH * .75f;

            paint.setShader(new RadialGradient(buttonCx, buttonCy + baseH * .42f, bw * .7f,
                    new int[]{0x67000000, 0x12000000, 0x00000000}, null, Shader.TileMode.CLAMP));
            canvas.drawOval(buttonCx - bw * .58f, buttonCy + baseH * .12f,
                    buttonCx + bw * .62f, buttonCy + baseH * .92f, paint);
            paint.setShader(null);

            path.reset();
            path.moveTo(buttonCx - bw / 2, buttonCy - baseH * .16f);
            path.cubicTo(buttonCx - bw / 2, buttonCy - baseH * .52f,
                    buttonCx + bw / 2, buttonCy - baseH * .52f,
                    buttonCx + bw / 2, buttonCy - baseH * .16f);
            path.lineTo(buttonCx + bw / 2, buttonCy + baseH * .37f);
            path.cubicTo(buttonCx + bw / 2, buttonCy + baseH * .78f,
                    buttonCx - bw / 2, buttonCy + baseH * .78f,
                    buttonCx - bw / 2, buttonCy + baseH * .37f);
            path.close();
            paint.setShader(new LinearGradient(buttonCx - bw / 2, 0, buttonCx + bw / 2, 0,
                    new int[]{0xFF20252D, 0xFF4E5662, 0xFF242A32, 0xFF171C22}, null, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            paint.setShader(null);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(w * .009f);
            stroke.setColor(0xFF16202A);
            canvas.drawPath(path, stroke);

            rect.set(buttonCx - bw / 2, buttonCy - baseH * .50f,
                    buttonCx + bw / 2, buttonCy + baseH * .20f);
            paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                    0xFF59636E, 0xFF252B34, Shader.TileMode.CLAMP));
            canvas.drawOval(rect, paint);
            paint.setShader(null);
            stroke.setStrokeWidth(w * .008f);
            stroke.setColor(0xFF151B22);
            canvas.drawOval(rect, stroke);
            stroke.setStrokeWidth(w * .010f);
            stroke.setColor(0xAA8D98A4);
            canvas.drawArc(rect, 15, 150, false, stroke);

            float rw = bw * .79f;
            float topOvalH = redH * .63f;
            path.reset();
            path.moveTo(buttonCx - rw / 2, topY);
            path.cubicTo(buttonCx - rw / 2, topY + topOvalH * .5f,
                    buttonCx + rw / 2, topY + topOvalH * .5f,
                    buttonCx + rw / 2, topY);
            path.lineTo(buttonCx + rw / 2, topY + redH * .55f);
            path.cubicTo(buttonCx + rw / 2, topY + redH,
                    buttonCx - rw / 2, topY + redH,
                    buttonCx - rw / 2, topY + redH * .55f);
            path.close();
            paint.setShader(new LinearGradient(buttonCx - rw / 2, 0, buttonCx + rw / 2, 0,
                    new int[]{0xFFC61613, 0xFFFF3323, 0xFFB9090C}, null, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            paint.setShader(null);
            stroke.setStrokeWidth(w * .007f);
            stroke.setColor(0xFF8A0D0B);
            canvas.drawPath(path, stroke);

            rect.set(buttonCx - rw / 2, topY - topOvalH * .5f,
                    buttonCx + rw / 2, topY + topOvalH * .5f);
            paint.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                    new int[]{0xFFFF4A2E, 0xFFFF331F, 0xFFF31617}, null, Shader.TileMode.CLAMP));
            canvas.drawOval(rect, paint);
            paint.setShader(null);

            canvas.save();
            canvas.clipPath(ovalPath(rect));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x43FFAF74);
            float stripe = rw * .14f;
            for (float x = rect.left - rw; x < rect.right + rw; x += stripe * 2.1f) {
                path.reset();
                path.moveTo(x, rect.bottom);
                path.lineTo(x + stripe, rect.bottom);
                path.lineTo(x + stripe + rw * .42f, rect.top);
                path.lineTo(x + rw * .42f, rect.top);
                path.close();
                canvas.drawPath(path, paint);
            }
            paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                    new int[]{0x75FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawOval(rect.left + rw * .06f, rect.top + topOvalH * .12f,
                    rect.right - rw * .12f, rect.top + topOvalH * .43f, paint);
            paint.setShader(null);
            canvas.restore();

            stroke.setStrokeWidth(w * .007f);
            stroke.setColor(0xFF980D0A);
            canvas.drawOval(rect, stroke);

        }

        private Path ovalPath(RectF oval) {
            Path result = new Path();
            result.addOval(oval, Path.Direction.CW);
            return result;
        }

        private void drawLightning(Canvas canvas, float w, float h, long elapsed) {
            float flicker = running ? .72f + .28f * (float) Math.sin(elapsed * .05) : 1f;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeJoin(Paint.Join.MITER);
            stroke.setStrokeWidth(w * .012f);
            stroke.setColor(Color.argb((int) (255 * flicker), 255, 194, 0));
            float cy = h * .48f;
            drawBolt(canvas, w * .05f, cy, w * .23f, false);
            drawBolt(canvas, w * .95f, cy, w * .23f, true);
        }

        private void drawBolt(Canvas canvas, float x, float y, float size, boolean mirror) {
            float d = mirror ? -1f : 1f;
            path.reset();
            path.moveTo(x, y - size * .45f);
            path.lineTo(x + d * size * .28f, y - size * .18f);
            path.lineTo(x + d * size * .17f, y - size * .38f);
            path.lineTo(x + d * size * .52f, y - size * .05f);
            path.lineTo(x + d * size * .34f, y - size * .02f);
            path.lineTo(x + d * size * .52f, y + size * .34f);
            canvas.drawPath(path, stroke);
        }

        private void drawHint(Canvas canvas, float w, float h) {
            float unit = Math.min(w, h);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xDDEBF7FF);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            paint.setTextSize(unit * .052f);
            paint.setLetterSpacing(.14f);
            canvas.drawText("LAUNCH PORTAL", w * .5f, h * .79f, paint);
        }

        private void drawCompletedHint(Canvas canvas, float w, float h) {
            float unit = Math.min(w, h);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            paint.setLetterSpacing(.12f);
            paint.setTextSize(unit * .046f);
            paint.setColor(0xE8EDF7FC);
            canvas.drawText("SEQUENCE COMPLETE", w * .5f, h * .78f, paint);
            paint.setTextSize(unit * .032f);
            paint.setLetterSpacing(.08f);
            paint.setColor(0xA8D8E8F2);
            canvas.drawText("BUTTON LOCKED", w * .5f, h * .815f, paint);
        }

        private void drawSequenceUi(Canvas canvas, float w, float h, long elapsed) {
            if (elapsed < SEQUENCE_COMPLETE) {
                drawProgressBar(canvas, w, h, elapsed);
            }
        }

        private float progressFor(long elapsed) {
            return Math.max(0f, Math.min(1f,
                    (elapsed - PROGRESS_START) / (float) (SEQUENCE_COMPLETE - PROGRESS_START)));
        }

        private void drawProgressBar(Canvas canvas, float w, float h, long elapsed) {
            float unit = Math.min(w, h);
            float progress = progressFor(elapsed);
            float left = w * .12f;
            float right = w * .88f;
            float top = h * .305f;
            float bottom = h * .352f;
            float radius = w * .025f;

            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD));
            paint.setTextSize(unit * .07f);
            paint.setLetterSpacing(.09f);
            paint.setColor(0xF2FFFFFF);
            canvas.drawText(progress >= .98f ? "READY!" : "GET READY", w * .5f, h * .275f, paint);

            paint.setColor(0x4A163348);
            canvas.drawRoundRect(left - w * .012f, top - w * .012f,
                    right + w * .012f, bottom + w * .012f, radius, radius, paint);
            paint.setColor(0xB8EAF7FF);
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);

            if (progress > 0f) {
                float fillRight = left + (right - left) * progress;
                paint.setShader(new LinearGradient(left, 0, right, 0,
                        new int[]{0xFFFFD529, 0xFFFF8A00, 0xFFFF3D20}, null, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(left, top, fillRight, bottom, radius, radius, paint);
                paint.setShader(null);
                paint.setColor(0x66FFFFFF);
                canvas.drawRoundRect(left + w * .01f, top + h * .005f,
                        Math.max(left + w * .01f, fillRight - w * .01f), top + h * .015f,
                        radius, radius, paint);
            }

            String progressStatus = Math.round(progress * 100f) + "%";
            paint.setTextSize(unit * .05f);
            paint.setLetterSpacing(.035f);
            paint.setColor(0xEFFFFFFF);
            canvas.drawText(progressStatus, w * .5f, h * .405f, paint);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN && !running && !completed) {
                float nx = (event.getX() - buttonCx) / Math.max(1f, buttonRadiusX);
                float ny = (event.getY() - buttonCy) / Math.max(1f, buttonRadiusY);
                if (renderFailure != null || nx * nx + ny * ny <= 1.55f) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    performClick();
                    startSequence();
                    return true;
                }
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        private void startSequence() {
            running = true;
            completed = false;
            startedAt = System.currentTimeMillis();
            announceForAccessibility("Progress started");
            if (listener != null) listener.onPressed();
            long fillDuration = SEQUENCE_COMPLETE - PROGRESS_START;
            handler.postDelayed(() -> notifyProgressMilestone(25), PROGRESS_START + fillDuration / 4);
            handler.postDelayed(() -> notifyProgressMilestone(50), PROGRESS_START + fillDuration / 2);
            handler.postDelayed(() -> notifyProgressMilestone(75), PROGRESS_START + fillDuration * 3 / 4);
            handler.postDelayed(this::markCompleted, SEQUENCE_COMPLETE);
            invalidate();
        }

        private void notifyProgressMilestone(int percent) {
            if (listener != null && running) listener.onProgressMilestone(percent);
        }

        private void markCompleted() {
            if (completed) return;
            running = false;
            completed = true;
            setClickable(false);
            if (listener != null) listener.onSequenceComplete();
            setContentDescription("Sequence complete. Button disabled.");
            announceForAccessibility("Sequence complete. Button disabled.");
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            handler.removeCallbacksAndMessages(null);
            super.onDetachedFromWindow();
        }

    }
}
