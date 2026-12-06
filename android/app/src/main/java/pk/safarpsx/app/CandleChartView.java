package pk.safarpsx.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class CandleChartView extends View {
    static final class Candle {
        final long timestamp;
        final double open;
        final double high;
        final double low;
        final double close;

        Candle(long timestamp, double open, double high, double low, double close) {
            this.timestamp = timestamp;
            this.open = open;
            this.high = high;
            this.low = low;
            this.close = close;
        }
    }

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint upPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint downPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Candle> candles = new ArrayList<>();

    CandleChartView(Context context) {
        super(context);
        gridPaint.setColor(0xFFE2E8F0);
        gridPaint.setStrokeWidth(dp(1));
        upPaint.setColor(0xFF15803D);
        downPaint.setColor(0xFFB91C1C);
        upPaint.setStrokeWidth(dp(1.5f));
        downPaint.setStrokeWidth(dp(1.5f));
        textPaint.setColor(0xFF64748B);
        textPaint.setTextSize(dp(10));
        setContentDescription("Intraday candlestick chart");
    }

    void setData(List<Candle> data) {
        candles = new ArrayList<>(data);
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
        if (candles.isEmpty()) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("No intraday candle data", (left + right) / 2f,
                    (top + bottom) / 2f, textPaint);
            return;
        }

        double min = candles.get(0).low;
        double max = candles.get(0).high;
        for (Candle candle : candles) {
            min = Math.min(min, candle.low);
            max = Math.max(max, candle.high);
        }
        if (min == max) {
            double padding = Math.max(Math.abs(min) * 0.01, 0.5);
            min -= padding;
            max += padding;
        }

        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(format(max), dp(2), top + textPaint.getTextSize(), textPaint);
        canvas.drawText(format(min), dp(2), bottom, textPaint);

        float plotWidth = right - left;
        float candleWidth = Math.max(dp(3),
                Math.min(dp(12), plotWidth / Math.max(candles.size() * 1.8f, 1)));
        float step = candles.size() == 1 ? 0 : plotWidth / (candles.size() - 1);
        for (int i = 0; i < candles.size(); i++) {
            Candle candle = candles.get(i);
            float x = candles.size() == 1 ? (left + right) / 2f : left + step * i;
            float openY = bottom - (float) ((candle.open - min) / (max - min)) * (bottom - top);
            float closeY = bottom - (float) ((candle.close - min) / (max - min)) * (bottom - top);
            float highY = bottom - (float) ((candle.high - min) / (max - min)) * (bottom - top);
            float lowY = bottom - (float) ((candle.low - min) / (max - min)) * (bottom - top);
            Paint paint = candle.close >= candle.open ? upPaint : downPaint;
            canvas.drawLine(x, highY, x, lowY, paint);
            float bodyTop = Math.min(openY, closeY);
            float bodyBottom = Math.max(openY, closeY);
            if (bodyBottom - bodyTop < dp(1.5f)) bodyBottom = bodyTop + dp(1.5f);
            canvas.drawRect(x - candleWidth / 2f, bodyTop,
                    x + candleWidth / 2f, bodyBottom, paint);
        }
    }

    private String format(double value) {
        return new DecimalFormat("#,##0.##",
                DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
