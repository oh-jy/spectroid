package org.intoorbit.spectrum.input;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

public final class ScaleGestureDetector {
    private final Listener listener;
    private final float touchSlopSquared;
    private final float spanSlopSquared;
    private boolean inProgress;
    private float initialFocusX;
    private float initialFocusY;
    private float initialSpanX;
    private float initialSpanY;
    private float gestureStartFocusX;
    private float gestureStartFocusY;
    private float gestureStartSpanX;
    private float gestureStartSpanY;
    private float currentFocusX;
    private float currentFocusY;
    private float currentSpanX;
    private float currentSpanY;

    public interface Listener {
        void onScaleCancel(ScaleGestureDetector detector);

        boolean onScaleBegin(ScaleGestureDetector detector);

        void onScaleEnd(ScaleGestureDetector detector);

        boolean onScale(ScaleGestureDetector detector);
    }

    public ScaleGestureDetector(Context context, Listener listener) {
        this.listener = listener;
        int scaledTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        touchSlopSquared = scaledTouchSlop * scaledTouchSlop;
        spanSlopSquared = scaledTouchSlop * 2 * scaledTouchSlop * 2;
    }

    public float getCurrentFocusX() {
        return currentFocusX;
    }

    public float getCurrentFocusY() {
        return currentFocusY;
    }

    public float getCurrentSpanX() {
        return currentSpanX;
    }

    public float getCurrentSpanY() {
        return currentSpanY;
    }

    public float getInitialFocusX() {
        return initialFocusX;
    }

    public float getInitialFocusY() {
        return initialFocusY;
    }

    public float getInitialSpanX() {
        return initialSpanX;
    }

    public float getInitialSpanY() {
        return initialSpanY;
    }

    public float getGestureStartFocusX() {
        return gestureStartFocusX;
    }

    public float getGestureStartFocusY() {
        return gestureStartFocusY;
    }

    public float getGestureStartSpanX() {
        return gestureStartSpanX;
    }

    public float getGestureStartSpanY() {
        return gestureStartSpanY;
    }

    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        boolean cancelled = action == MotionEvent.ACTION_CANCEL;
        if (cancelled || action == MotionEvent.ACTION_UP) {
            if (inProgress) {
                if (cancelled) {
                    listener.onScaleCancel(this);
                } else {
                    listener.onScaleEnd(this);
                }
                inProgress = false;
            }
            return true;
        }
        int pointerCount = event.getPointerCount();
        boolean pointerUp = action == MotionEvent.ACTION_POINTER_UP;
        int excludedPointer = pointerUp ? event.getActionIndex() : -1;
        int activePointerCount = pointerUp ? pointerCount - 1 : pointerCount;
        float focusX = 0.0f;
        float focusY = 0.0f;
        for (int pointer = 0; pointer < pointerCount; pointer++) {
            if (excludedPointer != pointer) {
                focusX += event.getX(pointer);
                focusY += event.getY(pointer);
            }
        }
        float activePointerCountValue = activePointerCount;
        float centroidX = focusX / activePointerCountValue;
        float centroidY = focusY / activePointerCountValue;
        float spanX = 0.0f;
        float spanY = 0.0f;
        for (int pointer = 0; pointer < pointerCount; pointer++) {
            if (excludedPointer != pointer) {
                spanX += Math.abs(event.getX(pointer) - centroidX);
                spanY += Math.abs(event.getY(pointer) - centroidY);
            }
        }
        float currentSpanX = (spanX / activePointerCountValue) * 2.0f;
        float currentSpanY = (spanY / activePointerCountValue) * 2.0f;
        if (action == MotionEvent.ACTION_DOWN
                || action == MotionEvent.ACTION_POINTER_DOWN
                || action == MotionEvent.ACTION_POINTER_UP) {
            if (inProgress) {
                listener.onScaleEnd(this);
                inProgress = false;
            }
            gestureStartFocusX = centroidX;
            gestureStartFocusY = centroidY;
            gestureStartSpanX = currentSpanX;
            gestureStartSpanY = currentSpanY;
        }
        this.currentFocusX = centroidX;
        this.currentFocusY = centroidY;
        this.currentSpanX = currentSpanX;
        this.currentSpanY = currentSpanY;
        if (!inProgress) {
            float focusDeltaX = centroidX - gestureStartFocusX;
            float focusDeltaY = centroidY - gestureStartFocusY;
            float spanDeltaX = currentSpanX - gestureStartSpanX;
            float spanDeltaY = currentSpanY - gestureStartSpanY;
            boolean exceedSlop = pointerCount > 1
                    && ((focusDeltaX * focusDeltaX) + (focusDeltaY * focusDeltaY) > touchSlopSquared
                    || (spanDeltaX * spanDeltaX) + (spanDeltaY * spanDeltaY) > spanSlopSquared);
            if (exceedSlop) {
                initialFocusX = gestureStartFocusX;
                initialFocusY = gestureStartFocusY;
                initialSpanX = gestureStartSpanX;
                initialSpanY = gestureStartSpanY;
                inProgress = listener.onScaleBegin(this);
            }
        }
        if (action == MotionEvent.ACTION_MOVE && inProgress && listener.onScale(this)) {
            gestureStartFocusX = centroidX;
            gestureStartFocusY = centroidY;
            gestureStartSpanX = currentSpanX;
            gestureStartSpanY = currentSpanY;
        }
        return true;
    }
}
