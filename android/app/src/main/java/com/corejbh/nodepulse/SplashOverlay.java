package com.corejbh.nodepulse;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/**
 * The launch screen: the app mark on the deep blue field it belongs to, the name, and the
 * one line that says what the app does. It is a plain view tree laid over the WebView, so
 * the page is already loading behind it and nothing waits for the splash to finish.
 *
 * <p>It fades in, holds and fades out over {@link #TOTAL_MS} — a second — then removes
 * itself from the root. Nothing else in the app ever adds it again: the renderer-death
 * recovery rebuilds the WebView below it, so a dead renderer cannot bring it back.
 */
final class SplashOverlay {

    /** 250 + 460 + 290: a second on screen, the page loading the whole time. */
    static final long FADE_IN_MS = 250L;
    static final long HOLD_MS = 460L;
    static final long FADE_OUT_MS = 290L;
    static final long TOTAL_MS = FADE_IN_MS + HOLD_MS + FADE_OUT_MS;

    private SplashOverlay() {
    }

    /**
     * Adds the launch screen above everything in {@code parent} and starts its animation.
     * The caller has already put the WebView in place; this only draws over it.
     */
    static View show(final Activity activity, ViewGroup parent) {
        final FrameLayout splash = new FrameLayout(activity);
        splash.setBackgroundColor(activity.getColor(R.color.np_background));
        // A second of decoration: a screen reader has nothing to read here, and the mark
        // is the same one the launcher shows.
        splash.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        /* The field stays opaque for the whole second and only its content fades in: the
           WebView may finish painting before the fade does, and a half-transparent overlay
           would let the globe show through it. The field is the same #040914 the page and
           the window use, so an opaque first frame is invisible. */
        final FrameLayout content = new FrameLayout(activity);
        splash.addView(content, matchParent());
        content.addView(new GlowView(activity, dp(activity, 40)), matchParent());

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        content.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        final ImageView mark = new ImageView(activity);
        mark.setImageResource(R.mipmap.ic_launcher);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        column.addView(mark, new LinearLayout.LayoutParams(dp(activity, 116), dp(activity, 116)));

        TextView title = new TextView(activity);
        title.setText(R.string.splash_title);
        title.setTextColor(0xFFE8F6FF);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setLetterSpacing(0.30f);
        // letterSpacing adds the gap after the last glyph too, so the word is measured one
        // gap wide of its ink. Padding the start by one gap puts the ink, not the box, on
        // the centre line; it is given in sp for the same reason the gap is.
        title.setPadding(sp(activity, 9f), 0, 0, 0);
        title.setIncludeFontPadding(false);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(activity, 34);
        column.addView(title, titleLp);

        TextView subtitle = new TextView(activity);
        subtitle.setText(R.string.splash_subtitle);
        subtitle.setTextColor(0xFF7FC6E8);
        subtitle.setAlpha(0.88f);
        subtitle.setTypeface(Typeface.MONOSPACE);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        subtitle.setLetterSpacing(0.14f);
        subtitle.setPadding(sp(activity, 1.55f), 0, 0, 0);
        subtitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(activity, 14);
        column.addView(subtitle, subLp);

        parent.addView(splash, matchParent());

        content.setAlpha(0f);
        mark.setScaleX(0.92f);
        mark.setScaleY(0.92f);
        content.animate().alpha(1f).setDuration(FADE_IN_MS)
                .setInterpolator(new DecelerateInterpolator()).start();
        mark.animate().scaleX(1f).scaleY(1f).setDuration(FADE_IN_MS)
                .setInterpolator(new DecelerateInterpolator()).start();

        splash.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (splash.getParent() == null) return;
                if (activity.isFinishing() || activity.isDestroyed()) {
                    parent.removeView(splash);
                    return;
                }
                splash.animate().alpha(0f).setDuration(FADE_OUT_MS)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                if (splash.getParent() == parent) parent.removeView(splash);
                            }
                        }).start();
            }
        }, FADE_IN_MS + HOLD_MS);

        return splash;
    }

    private static FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static int sp(Activity activity, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                activity.getResources().getDisplayMetrics()));
    }

    /**
     * The deep field behind the mark: one soft cyan glow where the mark sits, and a
     * scatter of faint stars. Both come from a fixed seed and are drawn into the view's
     * own canvas, so the screen is a still image — no frame loop competing with the page
     * that is loading.
     */
    private static final class GlowView extends View {

        private static final int GLOW_CYAN = 0x3338BDF8;
        private static final int GLOW_DEEP = 0x1A1D6FB8;
        private static final int STARS = 34;
        private static final long SEED = 0x4E50_5553L;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Random random = new Random(SEED);
        private final int liftPx;
        private Shader glow;

        GlowView(Activity activity, int liftPx) {
            super(activity);
            this.liftPx = liftPx;
            star.setColor(Color.WHITE);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            float cx = w / 2f;
            // The mark sits above the middle of the screen, so the glow follows it.
            float cy = h / 2f - liftPx;
            float radius = Math.max(w, h) * 0.46f;
            glow = new RadialGradient(cx, cy, radius,
                    new int[]{GLOW_CYAN, GLOW_DEEP, 0x00040914},
                    new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w == 0 || h == 0) return;
            if (glow != null) {
                paint.setShader(glow);
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
            }
            random.setSeed(SEED);
            for (int i = 0; i < STARS; i++) {
                float x = random.nextFloat() * w;
                float y = random.nextFloat() * h;
                float r = 0.6f + random.nextFloat() * 1.4f;
                star.setAlpha(14 + random.nextInt(38));
                canvas.drawCircle(x, y, r, star);
            }
        }
    }
}
