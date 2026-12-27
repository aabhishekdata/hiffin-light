package local.studio.light;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

final class ColourWheel extends View {
    interface Listener {
        void pick(int hue, int saturation);
    }

    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private SweepGradient spectrum;
    private RadialGradient white;
    private float cx, cy, radius;
    private int hue, saturation;

    ColourWheel(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setContentDescription("Colour wheel. Drag around for hue and towards the centre for less saturation.");
    }

    void select(int hue, int saturation) {
        this.hue = hue;
        this.saturation = saturation;
        invalidate();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        cx = width / 2f;
        cy = height / 2f;
        radius = Math.max(1, Math.min(cx, cy) - density * 13);
        spectrum = new SweepGradient(cx, cy, new int[]{Color.RED, Color.YELLOW,
                Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED}, null);
        white = new RadialGradient(cx, cy, radius, Color.WHITE, 0x00ffffff, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setShader(spectrum);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(white);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);
        double angle = Math.toRadians(hue);
        float distance = radius * saturation / 100f;
        float x = cx + distance * (float) Math.cos(angle);
        float y = cy + distance * (float) Math.sin(angle);
        paint.setColor(0xff17191e);
        canvas.drawCircle(x, y, 12 * density, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 10 * density, paint);
        paint.setColor(Color.HSVToColor(new float[]{hue, saturation / 100f, 1}));
        canvas.drawCircle(x, y, 7 * density, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = (event.getX() - cx) / radius;
        float y = (event.getY() - cy) / radius;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(x, y) > 1 + 12 * density / radius) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                break;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return true;
        }
        int sat = Light.saturationAt(x, y);
        listener.pick(sat == 0 ? hue : Light.hueAt(x, y), sat);
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
