package com.privacyshade.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Interactive miniature phone preview inside the main app showing a realistic sample chat
 * screen behind the exact live privacy filter configuration.
 */
public class PreviewView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF phoneRect = new RectF();
    private final RectF screenRect = new RectF();
    private final RectF bubbleRect = new RectF();
    private final Path clipPath = new Path();

    private int mode = Prefs.MODE_SIDES;
    private int opacity = 78;
    private int widthPct = 28;
    private int softness = 65;
    private int bandPos = 52;
    private int extraDim = 0;
    private int colorId = Prefs.COLOR_BLACK;
    private boolean active = false;

    public PreviewView(Context context) {
        super(context);
        init();
    }

    public PreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        textPaint.setTextAlign(Paint.Align.RIGHT);
    }

    public void updateFromPrefs(Context ctx) {
        this.mode = Prefs.getMode(ctx);
        this.opacity = Prefs.getOpacity(ctx);
        this.widthPct = Prefs.getWidth(ctx);
        this.softness = Prefs.getSoftness(ctx);
        this.bandPos = Prefs.getBandPos(ctx);
        this.extraDim = Prefs.getExtraDim(ctx);
        this.colorId = Prefs.getColorId(ctx);
        this.active = Prefs.isActive(ctx) && !Prefs.isPaused(ctx);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float density = getResources().getDisplayMetrics().density;

        // Draw phone bezel centered horizontally
        float phoneH = h - 4 * density;
        float phoneW = Math.min(w - 16 * density, phoneH * 1.48f);
        float left = (w - phoneW) * 0.5f;
        float top = 2 * density;

        phoneRect.set(left, top, left + phoneW, top + phoneH);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#FF0A0F14"));
        canvas.drawRoundRect(phoneRect, 18 * density, 18 * density, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * density);
        paint.setColor(active ? Color.parseColor("#AA2DD4BF") : Color.parseColor("#FF2C3B4E"));
        canvas.drawRoundRect(phoneRect, 18 * density, 18 * density, paint);
        paint.setStyle(Paint.Style.FILL);

        float pad = 4 * density;
        screenRect.set(left + pad, top + pad, left + phoneW - pad, top + phoneH - pad);

        clipPath.reset();
        clipPath.addRoundRect(screenRect, 14 * density, 14 * density, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        canvas.translate(screenRect.left, screenRect.top);

        int sw = Math.max(1, Math.round(screenRect.width()));
        int sh = Math.max(1, Math.round(screenRect.height()));

        // Sample bright chat screen background so the dimming contrast is crystal clear
        paint.setColor(Color.parseColor("#FFEAF0F6"));
        canvas.drawRect(0, 0, sw, sh, paint);

        // Top app bar
        float barH = sh * 0.17f;
        paint.setColor(Color.parseColor("#FF1D4E55"));
        canvas.drawRect(0, 0, sw, barH, paint);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(11.5f * density);
        textPaint.setFakeBoldText(true);
        canvas.drawText("معاينة مباشرة للشاشة", sw - 12 * density, barH * 0.64f, textPaint);

        // Chat bubbles
        float b1Top = barH + sh * 0.07f;
        float bH = sh * 0.15f;
        paint.setColor(Color.WHITE);
        bubbleRect.set(sw * 0.10f, b1Top, sw * 0.68f, b1Top + bH);
        canvas.drawRoundRect(bubbleRect, 9 * density, 9 * density, paint);
        textPaint.setFakeBoldText(false);
        textPaint.setColor(Color.parseColor("#FF1E293B"));
        textPaint.setTextSize(10f * density);
        canvas.drawText("وصلت فين؟ ابعتلي الكود", bubbleRect.right - 10 * density, b1Top + bH * 0.65f, textPaint);

        float b2Top = b1Top + bH + sh * 0.06f;
        paint.setColor(Color.parseColor("#FFCCFBF1"));
        bubbleRect.set(sw * 0.30f, b2Top, sw * 0.90f, b2Top + bH);
        canvas.drawRoundRect(bubbleRect, 9 * density, 9 * density, paint);
        textPaint.setColor(Color.parseColor("#FF0F172A"));
        canvas.drawText("تمام، الكود هو ٤٩٢٠", bubbleRect.right - 10 * density, b2Top + bH * 0.65f, textPaint);

        // Mini input bar + simulated keyboard rows
        float kbTop = sh * 0.68f;
        paint.setColor(Color.parseColor("#FFD2DBE5"));
        canvas.drawRect(0, kbTop, sw, sh, paint);

        paint.setColor(Color.parseColor("#FFF8FAFC"));
        float keyRows = 3;
        float keyGap = 3.5f * density;
        float rowH = (sh - kbTop - keyGap * (keyRows + 1)) / keyRows;
        int cols = 9;
        float keyW = (sw - keyGap * (cols + 1)) / cols;
        for (int r = 0; r < keyRows; r++) {
            float ry = kbTop + keyGap + r * (rowH + keyGap);
            for (int c = 0; c < cols; c++) {
                float rx = keyGap + c * (keyW + keyGap);
                bubbleRect.set(rx, ry, rx + keyW, ry + rowH);
                canvas.drawRoundRect(bubbleRect, 3 * density, 3 * density, paint);
            }
        }

        // Apply the REAL privacy filter logic right on top of the fake chat screen!
        PrivacyOverlayView.drawPrivacyFilter(
                canvas,
                sw,
                sh,
                mode,
                opacity,
                widthPct,
                softness,
                bandPos,
                extraDim,
                colorId,
                1.0f,
                true
        );

        canvas.restore();
    }
}
