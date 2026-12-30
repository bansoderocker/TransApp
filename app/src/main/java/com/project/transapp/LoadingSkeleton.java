package com.project.transapp;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.RecyclerView;

/** Lightweight animated list placeholders with no additional library dependency. */
public final class LoadingSkeleton extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private float pulse = 0.35f;
    private ValueAnimator animator;

    private LoadingSkeleton(View view) {
        super(view.getContext());
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        animator = ValueAnimator.ofFloat(0.28f, 0.72f);
        animator.setDuration(850);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            pulse = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public static Controller wrap(RecyclerView list) {
        ViewGroup parent = (ViewGroup) list.getParent();
        int index = parent.indexOfChild(list);
        ViewGroup.LayoutParams parentParams = list.getLayoutParams();
        parent.removeViewAt(index);

        FrameLayout frame = new FrameLayout(list.getContext());
        frame.setLayoutParams(parentParams);
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LoadingSkeleton skeleton = new LoadingSkeleton(list);
        frame.addView(skeleton, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        parent.addView(frame, index, parentParams);
        list.setVisibility(View.INVISIBLE);
        return new Controller(list, skeleton);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = 12 * density;
        float width = getWidth() - pad * 2;
        float rowHeight = 94 * density;
        float gap = 12 * density;
        float top = 12 * density;
        int base = 0xFFD8DDE5;
        paint.setColor(base);
        paint.setAlpha((int) (255 * pulse));

        while (top + rowHeight < getHeight() + rowHeight) {
            rect.set(pad, top, pad + width, top + rowHeight);
            canvas.drawRoundRect(rect, 14 * density, 14 * density, paint);
            paint.setColor(0xFFF8FAFC);
            paint.setAlpha(220);
            roundBar(canvas, pad + 14 * density, top + 15 * density, width * 0.52f, 12 * density);
            roundBar(canvas, pad + 14 * density, top + 39 * density, width * 0.78f, 9 * density);
            roundBar(canvas, pad + 14 * density, top + 59 * density, width * 0.38f, 9 * density);
            paint.setColor(base);
            paint.setAlpha((int) (255 * pulse));
            top += rowHeight + gap;
        }
    }

    private void roundBar(Canvas canvas, float left, float top, float width, float height) {
        rect.set(left, top, left + width, top + height);
        canvas.drawRoundRect(rect, height / 2, height / 2, paint);
    }

    private void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    public static final class Controller {
        private final View list;
        private final LoadingSkeleton skeleton;
        private boolean hidden;

        private Controller(View list, LoadingSkeleton skeleton) {
            this.list = list;
            this.skeleton = skeleton;
        }

        public void hide() {
            if (hidden) return;
            hidden = true;
            skeleton.stop();
            skeleton.setVisibility(View.GONE);
            list.setVisibility(View.VISIBLE);
        }
    }
}
