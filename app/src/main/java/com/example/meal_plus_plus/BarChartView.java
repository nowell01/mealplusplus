package com.example.meal_plus_plus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

//Simple bar chart of calories per day against the daily goal, drawn on a Canvas
//(no third-party chart library). Over-goal days are red AND marked with a ▲ so the
//information does not rely on colour alone (WCAG 1.4.1).
public class BarChartView extends View {

    //One bar. total == 0 means nothing was logged that day.
    public static final class Bar {
        final String label;
        final int total;
        final int goal;

        public Bar(String label, int total, int goal) {
            this.label = label;
            this.total = total;
            this.goal = goal;
        }
    }

    private final List<Bar> bars = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path marker = new Path();

    public BarChartView(Context context) {
        this(context, null);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        barPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary));
        overPaint.setColor(ContextCompat.getColor(context, R.color.over_budget));
        int onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
        int onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);

        goalPaint.setColor(onSurface);
        goalPaint.setStyle(Paint.Style.STROKE);
        goalPaint.setStrokeWidth(dp(2));
        goalPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));

        axisPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline));
        axisPaint.setStrokeWidth(dp(1));

        labelPaint.setColor(onSurfaceVariant);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12,
                getResources().getDisplayMetrics()));

        emptyPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setBars(List<Bar> data) {
        bars.clear();
        bars.addAll(data);
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bars.isEmpty()) return;

        float left = getPaddingLeft();
        float right = getWidth() - getPaddingRight();
        float top = getPaddingTop() + dp(14); // room for the ▲ marker
        float labelHeight = labelPaint.getTextSize() + dp(6);
        float bottom = getHeight() - getPaddingBottom() - labelHeight;
        float chartH = bottom - top;

        int max = 1;
        for (Bar b : bars) max = Math.max(max, Math.max(b.total, b.goal));
        max = (int) (max * 1.1f);

        float slot = (right - left) / bars.size();
        float barW = Math.max(dp(3), slot * 0.62f);
        int labelEvery = bars.size() <= 14 ? 1 : (int) Math.ceil(bars.size() / 10.0);

        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            float cx = left + slot * i + slot / 2f;
            if (b.total > 0) {
                float h = chartH * b.total / max;
                rect.set(cx - barW / 2f, bottom - h, cx + barW / 2f, bottom);
                boolean over = b.total > b.goal;
                canvas.drawRoundRect(rect, dp(3), dp(3), over ? overPaint : barPaint);
                if (over) {
                    float m = Math.min(dp(6), barW / 2f + dp(1));
                    float y = rect.top - dp(3);
                    marker.reset();
                    marker.moveTo(cx, y - m * 1.4f);
                    marker.lineTo(cx - m, y);
                    marker.lineTo(cx + m, y);
                    marker.close();
                    canvas.drawPath(marker, overPaint);
                }
            } else {
                // Not logged: a small grey stub so the gap is visible.
                rect.set(cx - barW / 2f, bottom - dp(3), cx + barW / 2f, bottom);
                canvas.drawRect(rect, emptyPaint);
            }
            // Goal line segment for this day (goals can differ between days)
            float gy = bottom - chartH * b.goal / max;
            canvas.drawLine(left + slot * i, gy, left + slot * (i + 1), gy, goalPaint);

            if (i % labelEvery == 0 || i == bars.size() - 1) {
                canvas.drawText(b.label, cx, getHeight() - getPaddingBottom() - dp(2), labelPaint);
            }
        }
        canvas.drawLine(left, bottom, right, bottom, axisPaint);
    }
}
