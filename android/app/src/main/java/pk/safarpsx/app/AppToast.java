package pk.safarpsx.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class AppToast {
    private AppToast() {
    }

    public static Toast makeText(Context context, CharSequence message, int duration) {
        if (!(context instanceof Activity)) {
            return Toast.makeText(context, message, duration);
        }
        int horizontalPadding = dp(context, 14);

        LinearLayout card = new LinearLayout(context);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(horizontalPadding, dp(context, 12), horizontalPadding, dp(context, 12));
        card.setBackground(background(context));
        card.setElevation(dp(context, 6));
        card.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        ImageView logo = new ImageView(context);
        logo.setImageResource(R.drawable.ic_launcher_native);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setBackground(background(Color.rgb(7, 25, 48), dp(context, 9)));
        logo.setClipToOutline(true);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(context, 36), dp(context, 36));
        logoParams.setMargins(0, 0, dp(context, 12), 0);
        card.addView(logo, logoParams);

        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(context);
        title.setText("SAFAR PSX");
        title.setTextColor(Color.rgb(13, 148, 136));
        title.setTextSize(10);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        text.addView(title);

        TextView detail = new TextView(context);
        detail.setText(message);
        detail.setTextColor(Color.rgb(15, 23, 42));
        detail.setTextSize(13);
        detail.setMaxLines(3);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(context, 2);
        text.addView(detail, detailParams);
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));

        int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
        int cardWidth = Math.max(dp(context, 1),
                Math.min(screenWidth - dp(context, 32), dp(context, 520)));
        Toast toast = new Toast(context);
        toast.setDuration(duration);
        toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, dp(context, 88));
        toast.setView(card);
        card.setLayoutParams(new ViewGroup.LayoutParams(cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        return toast;
    }

    private static GradientDrawable background(Context context) {
        GradientDrawable drawable = background(Color.WHITE,
                dp(context, 18));
        drawable.setStroke(Math.max(1, Math.round(context.getResources().getDisplayMetrics().density)),
                Color.rgb(226, 232, 240));
        return drawable;
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable background(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }
}
