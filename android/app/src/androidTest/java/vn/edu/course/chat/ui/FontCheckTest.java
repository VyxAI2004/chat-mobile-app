package vn.edu.course.chat.ui;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import vn.edu.course.chat.R;

@RunWith(AndroidJUnit4.class)
public class FontCheckTest {
    private static final String SAMPLE = "Be Vietnam Pro Plus Jakarta Sans AaBbCcGgQqRr 0123456789";

    private static float measureTextWidth(Context context, int styleRes) {
        TextView textView = new TextView(context);
        textView.setTextAppearance(styleRes);
        Paint paint = new Paint();
        paint.setTypeface(textView.getTypeface());
        paint.setTextSize(32f);
        return paint.measureText(SAMPLE);
    }

    @Test
    public void bodyLargeUsesPlusJakartaSans() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        float customWidth = measureTextWidth(context, R.style.TextAppearance_ChatApp_BodyLarge);
        Paint defaultPaint = new Paint();
        defaultPaint.setTypeface(Typeface.DEFAULT);
        defaultPaint.setTextSize(32f);
        float defaultWidth = defaultPaint.measureText(SAMPLE);
        assertTrue(
                "custom=" + customWidth + " default=" + defaultWidth,
                Math.abs(customWidth - defaultWidth) > 1f
        );
    }

    @Test
    public void headlineSmallUsesBeVietnamPro() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        float customWidth = measureTextWidth(context, R.style.TextAppearance_ChatApp_HeadlineSmall);
        Paint defaultPaint = new Paint();
        defaultPaint.setTypeface(Typeface.DEFAULT_BOLD);
        defaultPaint.setTextSize(32f);
        float defaultWidth = defaultPaint.measureText(SAMPLE);
        assertTrue(
                "custom=" + customWidth + " default=" + defaultWidth,
                Math.abs(customWidth - defaultWidth) > 1f
        );
    }
}
