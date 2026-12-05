package pk.safarpsx.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class TrendChartView extends View {
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Double> values = new ArrayList<>();
    private List<String> labels = new ArrayList<>();
    private final int lineColor;

    TrendChartView(Context context, int lineColor) {
        super(context);
        this.lineColor = lineColor;
        gridPaint.setColor(0xFFE2E8F0);
        gridPaint.setStrokeWidth(dp(1));
        linePaint.setColor(lineColor);
        linePaint.setStrokeWidth(dp(2.5f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        fillPaint.setColor((lineColor & 0x00FFFFFF) | 0x22000000);
        pointPaint.setColor(lineColor);
        textPaint.setColor(0xFF64748B);
        textPaint.setTextSize(dp(10));
        setContentDescription("Price history chart");
    }

    void setData(List<Double> nextValues, List<String> nextLabels) {
        values = new ArrayList<>(nextValues);
        labels = new ArrayList<>(nextLabels);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = dp(48);
        float right = getWidth() - dp(12);
        float top = dp(12);
        float bottom = getHeight() - dp(25);
        if (right <= left || bottom <= top) return;

        for (int i = 0; i < 3; i++) {
            float y = top + (bottom - top) * i / 2f;
            canvas.drawLine(left, y, right, y, gridPaint);
        }
        if (values.isEmpty()) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("No saved chart points yet", (left + right) / 2f, (top + bottom) / 2f, textPaint);
            return;
        }

        double min = values.get(0);
        double max = min;
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        if (min == max) {
            double padding = Math.max(Math.abs(min) * 0.01, 0.5);
            min -= padding;
            max += padding;
        }
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(format(max), dp(2), top + textPaint.getTextSize(), textPaint);
        canvas.drawText(format(min), dp(2), bottom, textPaint);

        Path line = new Path();
        float xStep = values.size() == 1 ? 0 : (right - left) / (values.size() - 1);
        for (int i = 0; i < values.size(); i++) {
            float x = values.size() == 1 ? (left + right) / 2f : left + xStep * i;
            float y = bottom - (float) ((values.get(i) - min) / (max - min)) * (bottom - top);
            if (i == 0) line.moveTo(x, y);
            else line.lineTo(x, y);
        }
        Path area = new Path(line);
        area.lineTo(values.size() == 1 ? (left + right) / 2f : right, bottom);
        area.lineTo(left, bottom);
        area.close();
        canvas.drawPath(area, fillPaint);
        canvas.drawPath(line, linePaint);

        float lastX = values.size() == 1 ? (left + right) / 2f : right;
        float lastY = bottom - (float) ((values.get(values.size() - 1) - min) / (max - min)) * (bottom - top);
        canvas.drawCircle(lastX, lastY, dp(4), pointPaint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        if (!labels.isEmpty()) canvas.drawText(labels.get(0), left, getHeight() - dp(4), textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        if (!labels.isEmpty()) canvas.drawText(labels.get(labels.size() - 1), right, getHeight() - dp(4), textPaint);
    }

    private String format(double value) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
