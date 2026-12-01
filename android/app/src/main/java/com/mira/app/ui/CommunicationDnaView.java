package com.mira.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import com.google.android.material.color.MaterialColors;
import com.mira.app.R;

import java.util.Map;

/** A five-axis view of which settings have values, rather than a score of the user. */
public class CommunicationDnaView extends View {
    public static final String[] FIELDS = {
            MemoryOptions.FIELD_DEPTH, MemoryOptions.FIELD_TONE, MemoryOptions.FIELD_EXAMPLES,
            MemoryOptions.FIELD_FORMATTING, MemoryOptions.FIELD_TEACHING
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean[] configured = new boolean[FIELDS.length];
    private final String[] labels = new String[FIELDS.length];
    private final float density;
    private final float labelSize;
    private final int ink;
    private final int accent;
    private final int fill;

    public CommunicationDnaView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        labelSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                11, getResources().getDisplayMetrics());
        ink = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer);
        accent = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary);
        fill = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer);
        int[] axisLabels = {R.string.memory_axis_depth, R.string.memory_field_tone,
                R.string.memory_field_examples, R.string.memory_axis_format, R.string.memory_axis_order};
        for (int i = 0; i < axisLabels.length; i++) {
            labels[i] = context.getString(axisLabels[i]);
        }
    }

    public int setProfile(Map<String, String> profile) {
        int count = 0;
        for (int i = 0; i < FIELDS.length; i++) {
            String value = profile.get(FIELDS[i]);
            configured[i] = value != null && !value.isBlank() && !"no_strong_preference".equals(value);
            if (configured[i]) {
                count++;
            }
        }
        invalidate();
        return count;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        float radius = Math.max(12 * density,
                Math.min(x * 0.58f, y * 0.68f));

        paint.setStrokeWidth(density);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(ink);
        paint.setAlpha(75);
        for (int ring = 1; ring <= 3; ring++) {
            polygon(x, y, radius * ring / 3f, false);
            canvas.drawPath(path, paint);
        }
        for (int i = 0; i < FIELDS.length; i++) {
            canvas.drawLine(x, y, axisX(x, radius, i), axisY(y, radius, i), paint);
        }

        polygon(x, y, radius, true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        paint.setAlpha(110);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(accent);
        paint.setStrokeWidth(1.5f * density);
        canvas.drawPath(path, paint);

        paint.setTextSize(labelSize);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < FIELDS.length; i++) {
            paint.setStyle(configured[i] ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setColor(configured[i] ? accent : ink);
            paint.setAlpha(configured[i] ? 255 : 145);
            canvas.drawCircle(axisX(x, radius, i), axisY(y, radius, i), 4 * density, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ink);
            float desiredX = axisX(x, radius + 18 * density, i);
            float half = paint.measureText(labels[i]) / 2;
            float labelX = Math.max(half + 2, Math.min(getWidth() - half - 2, desiredX));
            float labelY = axisY(y, radius + 20 * density, i) + labelSize / 3f;
            canvas.drawText(labels[i], labelX, labelY, paint);
        }
    }

    private void polygon(float x, float y, float radius, boolean showProfile) {
        path.reset();
        for (int i = 0; i < FIELDS.length; i++) {
            float size = showProfile && !configured[i] ? 0 : radius;
            float px = axisX(x, size, i);
            float py = axisY(y, size, i);
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.close();
    }

    private static float axisX(float center, float radius, int index) {
        return center + radius * (float) Math.sin(index * 2 * Math.PI / FIELDS.length);
    }

    private static float axisY(float center, float radius, int index) {
        return center - radius * (float) Math.cos(index * 2 * Math.PI / FIELDS.length);
    }
}
