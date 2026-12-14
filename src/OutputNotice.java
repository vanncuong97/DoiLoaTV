package vn.cuong.doiloa;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroupOverlay;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;

/** One non-interactive status pill, either over the movie or inside the preview activity. */
final class OutputNotice {
    final VoiceService owner;
    private final WindowManager windows;
    private Pill live;
    private static WeakReference<Pill> visible = new WeakReference<>(null);

    OutputNotice(VoiceService owner) {
        this.owner = owner;
        windows = owner.getSystemService(WindowManager.class);
    }

    boolean show(int result) {
        if (!VoiceService.connected() || windows == null) return false;
        dismissOther(live);
        try {
            boolean fresh = live == null;
            if (fresh) {
                int height = owner.getResources().getDisplayMetrics().heightPixels;
                live = new Pill(owner, height, false);
            }
            live.bind(result);
            if (fresh) {
                WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                        PixelFormat.TRANSLUCENT);
                params.setTitle("DoiLoaNotice");
                params.setFitInsetsTypes(0);
                params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                windows.addView(live.frame, params);
            }
            live.present(fresh, this::close);
            return true;
        } catch (RuntimeException failure) {
            android.util.Log.w("DoiLoaNotice", "Overlay unavailable", failure);
            close();
            return false;
        }
    }

    void close() {
        Pill previous = live;
        live = null;
        if (previous == null) return;
        previous.stop();
        try {
            windows.removeViewImmediate(previous.frame);
        } catch (IllegalArgumentException detached) {
            // The accessibility service may already have lost its window.
        }
    }

    static void preview(Activity activity, int result) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        int width = decor.getWidth();
        int height = decor.getHeight();
        if (width == 0 || height == 0) return;
        dismissOther(null);
        ViewGroupOverlay overlay = decor.getOverlay();
        Pill pill = new Pill(activity, height, true);
        pill.bind(result);
        FrameLayout frame = pill.frame;
        frame.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        int left = (width - frame.getMeasuredWidth()) / 2;
        frame.layout(left, height - frame.getMeasuredHeight(), left + frame.getMeasuredWidth(), height);
        overlay.add(frame);
        pill.present(true, () -> overlay.remove(frame));
    }

    private static void dismissOther(Pill keep) {
        Pill old = visible.get();
        if (old == null || old == keep) return;
        visible.clear();
        old.stop();
        if (old.isAttachedToWindow()) old.remove.run();
    }

    private static final class Pill extends TextView {
        private static final int ENTER_MS = 280;
        private static final int HOLD_MS = 2000;
        // 72 dp above the bottom on a 960 x 540 dp TV. Keep that position on all displays.
        private static final float BOTTOM_FRACTION = 72f / 540f;
        private static final int HEIGHT_DP = 40;
        // Only the background is translucent. Keep text and status symbols readable.
        private static final int SURFACE = 0xb8888a98;
        private static final int MINT = 0xffb8ffe9;
        private static final int AMBER = 0xffffc669;
        private static final int CORAL = 0xffff9286;
        private final float density;
        private final boolean preview;
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path();
        private final ValueAnimator motion = ValueAnimator.ofFloat(0f, 1f);
        private final Runnable fade = this::fadeOut;
        private final FrameLayout frame;
        private Runnable remove;
        private boolean tv;
        private boolean checked;
        private boolean failed;
        private int accent;
        private float progress;

        Pill(Context context, int screenHeight, boolean preview) {
            super(context);
            this.preview = preview;
            density = getResources().getDisplayMetrics().density;
            // Give the shadow and entrance room inside the overlay's clipped window.
            frame = new FrameLayout(context);
            frame.setPadding(dp(14), dp(12), dp(14), Math.round(screenHeight * BOTTOM_FRACTION));
            frame.addView(this, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            setGravity(Gravity.CENTER_VERTICAL);
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            setTextColor(0xffffffff);
            setShadowLayer(1.75f * density, 0f, 0.8f * density, 0x9c10121c);
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            setMinHeight(dp(HEIGHT_DP));
            setIncludeFontPadding(false);
            setFocusable(false);
            setClickable(false);
            setImportantForAccessibility(preview ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES);
            GradientDrawable panel = new GradientDrawable();
            panel.setColor(SURFACE);
            panel.setCornerRadius(dp(64));
            setBackground(panel);
            setElevation(dp(2));
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            ink.setTextAlign(Paint.Align.CENTER);
            ink.setTypeface(getTypeface());
            motion.setInterpolator(new LinearInterpolator());
            motion.setDuration(1450);
            motion.addUpdateListener(animation -> {
                progress = animation.getAnimatedFraction();
                invalidate();
            });
        }

        private int dp(float units) {
            return Math.round(units * density);
        }

        void bind(int result) {
            stop();
            boolean changed = result == Protocol.CHANGED || result == Protocol.CHANGED + Protocol.OPTICAL;
            tv = result == Protocol.TV || result == Protocol.CHANGED;
            failed = !changed && result != Protocol.TV && result != Protocol.OPTICAL;
            checked = changed && !preview;
            accent = MINT;
            String label;
            if (failed) {
                accent = result == Protocol.OFFLINE || result == Protocol.KEY_ERROR ? CORAL : AMBER;
                label = Feedback.text(result);
            } else if (changed) {
                label = tv ? "Loa TV" : "Loa ngoài";
            } else {
                label = tv ? "Đang dùng loa TV" : "Đang dùng loa ngoài";
            }
            setPadding(dp(46), dp(6), dp(preview ? 70 : checked ? 46 : 20), dp(6));
            setText(label);
        }

        void present(boolean fresh, Runnable remove) {
            this.remove = remove;
            visible = new WeakReference<>(this);
            progress = 0f;
            boolean withMotion = ValueAnimator.areAnimatorsEnabled();
            if (withMotion) {
                setScaleX(fresh ? 0.9f : 0.97f);
                setScaleY(getScaleX());
                setTranslationY(fresh ? frame.getPaddingBottom() + Math.max(getHeight(), getMinHeight()) : dp(3));
                setAlpha(fresh ? 0f : 0.9f);
                animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                        .setInterpolator(new OvershootInterpolator(0.85f)).setDuration(ENTER_MS).start();
                if (!failed) motion.start();
            } else {
                progress = 1f;
                setAlpha(1f);
                setScaleX(1f);
                setScaleY(1f);
                setTranslationY(0f);
            }
            AccessibilityManager accessibility = getContext().getSystemService(AccessibilityManager.class);
            int hold = accessibility == null ? HOLD_MS : accessibility.getRecommendedTimeoutMillis(
                    HOLD_MS, AccessibilityManager.FLAG_CONTENT_TEXT | AccessibilityManager.FLAG_CONTENT_ICONS);
            postDelayed(fade, hold + (withMotion ? ENTER_MS : 0));
        }

        private void fadeOut() {
            animate().alpha(0f).translationY(dp(9)).setInterpolator(new AccelerateInterpolator())
                    .setDuration(220).withEndAction(remove).start();
        }

        void stop() {
            removeCallbacks(fade);
            animate().cancel();
            motion.cancel();
        }

        @Override protected void onDetachedFromWindow() {
            stop();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int save = canvas.save();
            canvas.translate(0, getHeight() / 2f);
            canvas.scale(density, density);
            ink.setColor(accent);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(2f);
            float width = getWidth() / density;
            int symbol = canvas.save();
            canvas.translate(25f, 0);
            canvas.scale(0.82f, 0.82f);
            if (failed) {
                canvas.drawCircle(0, 0, 10.5f, ink);
                canvas.drawLine(0, -5, 0, 1, ink);
                ink.setStrokeWidth(2.6f);
                canvas.drawPoint(0, 5, ink);
            } else {
                drawOutput(canvas);
            }
            canvas.restoreToCount(symbol);
            canvas.translate(width, 0);
            if (preview) {
                canvas.scale(0.9f, 0.9f);
                drawSample(canvas);
            } else if (checked) {
                canvas.scale(0.88f, 0.88f);
                drawCheck(canvas);
            }
            canvas.restoreToCount(save);
        }

        private void drawOutput(Canvas canvas) {
            if (tv) {
                canvas.drawRoundRect(-13, -8, 6, 6, 2.5f, 2.5f, ink);
                canvas.drawLine(-7, 10, 0, 10, ink);
            } else {
                shape.rewind();
                shape.moveTo(-11, -4);
                shape.lineTo(-6, -4);
                shape.lineTo(0, -9);
                shape.lineTo(0, 9);
                shape.lineTo(-6, 4);
                shape.lineTo(-11, 4);
                shape.close();
                canvas.drawPath(shape, ink);
            }
            float origin = tv ? 5f : -1f;
            for (int i = 0; i < 2; i++) {
                float pulse = (float) Math.sin(Math.PI * (2 * progress - i * 0.17f));
                float amount = pulse * pulse * (1 - progress);
                float radius = (tv ? 5 : 7) + i * 4 + 1.4f * amount;
                ink.setAlpha(Math.round(255 - 92 * amount));
                canvas.drawArc(origin - radius, -radius, origin + radius, radius,
                        -39, 78, false, ink);
            }
            ink.setAlpha(255);
        }

        private void drawCheck(Canvas canvas) {
            float amount = Math.max(0, Math.min(1, (progress - 0.16f) * 6));
            if (amount == 0) return;
            canvas.translate(-26, 0);
            ink.setStyle(Paint.Style.FILL);
            ink.setAlpha(Math.round(55 * amount));
            canvas.drawCircle(0, 0, 11, ink);
            ink.setStyle(Paint.Style.STROKE);
            ink.setAlpha(255);
            float first = Math.min(1, amount * 3);
            canvas.drawLine(-5, 0, -5 + first * 3.5f, first * 3.5f, ink);
            float second = (amount * 3 - 1) / 2;
            if (second > 0) canvas.drawLine(-1.5f, 3.5f, -1.5f + second * 7, 3.5f - second * 7, ink);
        }

        private void drawSample(Canvas canvas) {
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(0x4a242735);
            canvas.drawRoundRect(-65, -12, -13, 12, 12, 12, ink);
            ink.setColor(0xffedf4fb);
            ink.setTextSize(12);
            canvas.drawText("MẪU", -39, 4.5f, ink);
        }
    }
}
