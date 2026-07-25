package com.gyromouse.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * On-screen pointer: a white ring (with a black outline so it stays visible on
 * any background) plus a center dot. Flashes green briefly on click.
 */
public class CursorView extends View {

    private final Paint outerStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean flash = false;      // click feedback

    public CursorView(Context context) {
        super(context);
        outerStroke.setStyle(Paint.Style.STROKE);
        outerStroke.setStrokeWidth(9f);
        outerStroke.setColor(Color.argb(200, 0, 0, 0));
        innerStroke.setStyle(Paint.Style.STROKE);
        innerStroke.setStrokeWidth(5f);
        innerStroke.setColor(Color.WHITE);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.argb(40, 255, 255, 255));
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(Color.WHITE);
    }

    /** Flashes green briefly as visual click feedback. */
    public void flashClick() {
        flash = true;
        invalidate();
        postDelayed(() -> {
            flash = false;
            invalidate();
        }, 150);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(cx, cy) * 0.62f;

        innerStroke.setColor(flash ? Color.rgb(52, 211, 153) : Color.WHITE);
        dot.setColor(flash ? Color.rgb(52, 211, 153) : Color.WHITE);

        canvas.drawCircle(cx, cy, r, fill);
        canvas.drawCircle(cx, cy, r, outerStroke);
        canvas.drawCircle(cx, cy, r, innerStroke);
        canvas.drawCircle(cx, cy, 6f, dot);
    }
}
