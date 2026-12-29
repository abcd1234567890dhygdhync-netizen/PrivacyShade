package com.privacyshade.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

public class PrivacyOverlayView extends View {
    private int mode = Prefs.MODE_SIDES;
    private int opacity = 78;
    private int widthPct = 28;
    private int softness = 65;
    private int bandPos = 52;
    private int extraDim = 0;
    private int colorId = Prefs.COLOR_BLACK;
    private float maxAlphaFactor = 1.0f;

    private static final Paint sPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PrivacyOverlayView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
    }

    public void updateFromPrefs(Context ctx, float maxSafeAlpha) {
        this.mode = Prefs.getMode(ctx);
        this.opacity = Prefs.getOpacity(ctx);
        this.widthPct = Prefs.getWidth(ctx);
        this.softness = Prefs.getSoftness(ctx);
        this.bandPos = Prefs.getBandPos(ctx);
        this.extraDim = Prefs.getExtraDim(ctx);
        this.colorId = Prefs.getColorId(ctx);
        this.maxAlphaFactor = maxSafeAlpha;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawPrivacyFilter(
                canvas,
                getWidth(),
                getHeight(),
                mode,
                opacity,
                widthPct,
                softness,
                bandPos,
                extraDim,
                colorId,
                maxAlphaFactor,
                false
        );
    }

    public static void drawPrivacyFilter(
            Canvas canvas,
            int w,
            int h,
            int mode,
            int opacityPct,
            int widthPct,
            int softnessPct,
            int bandPosPct,
            int extraDimPct,
            int colorId,
            float maxWindowAlpha,
            boolean isPreview
    ) {
        if (w <= 0 || h <= 0) return;

        int rgb = Prefs.getBaseRgb(colorId);
        int r = Color.red(rgb);
        int g = Color.green(rgb);
        int b = Color.blue(rgb);

        float alphaNorm = Math.max(0f, Math.min(1f, opacityPct / 100f));
        float safeDenom = Math.max(0.25f, maxWindowAlpha);
        int fullAlpha = Math.min(255, Math.round(255f * (alphaNorm / safeDenom)));
        int dimAlpha = Math.min(255, Math.round(255f * ((extraDimPct / 100f) / safeDenom)));

        // Optional uniform dim over entire surface for extra privacy / night comfort
        if (dimAlpha > 0) {
            sPaint.setShader(null);
            sPaint.setColor(Color.argb(dimAlpha, r, g, b));
            canvas.drawRect(0, 0, w, h, sPaint);
        }

        int solidColor = Color.argb(fullAlpha, r, g, b);
        int zeroColor = Color.argb(0, r, g, b);
        float softFrac = Math.max(0.02f, softnessPct / 100f);

        if (mode == Prefs.MODE_SIDES || mode == Prefs.MODE_MESH) {
            float curtainW = w * (widthPct / 100f);
            float feather = curtainW * softFrac;
            float innerStop = Math.max(0f, curtainW - feather);
            float fadeEnd = Math.min(w * 0.49f, curtainW + feather * 0.55f);

            // Left edge gradient
            LinearGradient leftGrad = new LinearGradient(
                    0, 0, Math.max(1f, fadeEnd), 0,
                    new int[]{solidColor, solidColor, zeroColor},
                    new float[]{0f, fadeEnd > 0 ? Math.min(0.92f, innerStop / fadeEnd) : 0f, 1f},
                    Shader.TileMode.CLAMP
            );
            sPaint.setShader(leftGrad);
            canvas.drawRect(0, 0, fadeEnd + 1f, h, sPaint);

            // Right edge gradient
            float rightStart = w - fadeEnd;
            LinearGradient rightGrad = new LinearGradient(
                    w, 0, Math.min(w - 1f, rightStart), 0,
                    new int[]{solidColor, solidColor, zeroColor},
                    new float[]{0f, fadeEnd > 0 ? Math.min(0.92f, innerStop / fadeEnd) : 0f, 1f},
                    Shader.TileMode.CLAMP
            );
            sPaint.setShader(rightGrad);
            canvas.drawRect(rightStart - 1f, 0, w, h, sPaint);
            sPaint.setShader(null);

            if (mode == Prefs.MODE_MESH) {
                // Fine vertical privacy louver lines mimicking optical privacy film
                float step = isPreview ? 4f : Math.max(6f, w / 95f);
                float strokeW = isPreview ? 1.5f : Math.max(2f, step * 0.42f);
                sLinePaint.setStrokeWidth(strokeW);

                float edgeZone = w * Math.min(0.49f, (widthPct + 8) / 100f);
                for (float x = 0; x <= w; x += step) {
                    float distFromEdge = Math.min(x, w - x);
                    float edgeWeight;
                    if (distFromEdge < edgeZone) {
                        edgeWeight = 1f - (distFromEdge / edgeZone) * 0.55f;
                    } else {
                        // Ultra-light louvers across center for anti-shoulder-surf break-up
                        edgeWeight = 0.14f;
                    }
                    int lineAlpha = Math.round(fullAlpha * edgeWeight * 0.72f);
                    if (lineAlpha > 4) {
                        sLinePaint.setColor(Color.argb(lineAlpha, r, g, b));
                        canvas.drawLine(x, 0, x, h, sLinePaint);
                    }
                }
            }
        } else if (mode == Prefs.MODE_BAND) {
            // Clear horizontal band centered at bandPosPct; widthPct controls dark coverage ratio
            float clearHalfH = h * (0.48f - (widthPct / 100f) * 0.85f);
            clearHalfH = Math.max(h * 0.08f, Math.min(h * 0.40f, clearHalfH));
            float centerY = h * (bandPosPct / 100f);
            float clearTop = Math.max(0f, centerY - clearHalfH);
            float clearBottom = Math.min(h, centerY + clearHalfH);
            float feather = Math.max(4f, h * 0.11f * softFrac);

            if (clearTop > 0f) {
                float gradEnd = Math.min(h, clearTop + feather * 0.45f);
                float stop = gradEnd > 0 ? Math.max(0f, Math.min(0.95f, (clearTop - feather * 0.55f) / gradEnd)) : 0f;
                LinearGradient topGrad = new LinearGradient(
                        0, 0, 0, Math.max(1f, gradEnd),
                        new int[]{solidColor, solidColor, zeroColor},
                        new float[]{0f, stop, 1f},
                        Shader.TileMode.CLAMP
                );
                sPaint.setShader(topGrad);
                canvas.drawRect(0, 0, w, gradEnd + 1f, sPaint);
            }

            if (clearBottom < h) {
                float gradStart = Math.max(0f, clearBottom - feather * 0.45f);
                float span = h - gradStart;
                float stop = span > 0 ? Math.max(0f, Math.min(0.95f, (h - (clearBottom + feather * 0.55f)) / span)) : 0f;
                LinearGradient botGrad = new LinearGradient(
                        0, h, 0, Math.min(h - 1f, gradStart),
                        new int[]{solidColor, solidColor, zeroColor},
                        new float[]{0f, stop, 1f},
                        Shader.TileMode.CLAMP
                );
                sPaint.setShader(botGrad);
                canvas.drawRect(0, gradStart - 1f, w, h, sPaint);
            }
            sPaint.setShader(null);
        } else if (mode == Prefs.MODE_FRAME) {
            // Smooth 4-edge spotlight vignette
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float maxR = (float) Math.hypot(cx, cy);
            float innerFrac = Math.max(0.18f, 0.72f - (widthPct / 100f) * 0.95f);
            float midStop = Math.min(0.96f, innerFrac + (1f - innerFrac) * (1f - softFrac * 0.65f));

            RadialGradient vignette = new RadialGradient(
                    cx, cy, Math.max(1f, maxR),
                    new int[]{zeroColor, Color.argb(Math.round(fullAlpha * 0.25f), r, g, b), solidColor},
                    new float[]{innerFrac, midStop, 1f},
                    Shader.TileMode.CLAMP
            );
            sPaint.setShader(vignette);
            canvas.drawRect(0, 0, w, h, sPaint);
            sPaint.setShader(null);
        }
    }
}
