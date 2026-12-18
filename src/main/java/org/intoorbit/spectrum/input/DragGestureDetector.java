package org.intoorbit.spectrum.input;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

public final class DragGestureDetector {
    private final Listener listener;
    private final int tapTimeout;
    private final int touchSlopSquared;
    private boolean tapPending;
    private boolean dragging;
    private float tapX;
    private float tapY;
    private float touchStartX;
    private float touchStartY;
    private float currentX;
    private float currentY;

    public interface Listener {
        void onTap(DragGestureDetector detector);

        boolean onDrag(DragGestureDetector detector);

        boolean onDragBegin(DragGestureDetector detector);

        void onDragCancel(DragGestureDetector detector);

        void onDragEnd(DragGestureDetector detector);
    }

    public DragGestureDetector(Context context, Listener listener) {
        this.listener = listener;
        int scaledTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        tapTimeout = ViewConfiguration.getTapTimeout();
        touchSlopSquared = scaledTouchSlop * scaledTouchSlop;
    }

    public float getCurrentX() {
        return currentX;
    }

    public float getTouchStartX() {
        return touchStartX;
    }

    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int pointerCount = event.getPointerCount();
        boolean cancelled = action == MotionEvent.ACTION_CANCEL;
        if (cancelled || action == MotionEvent.ACTION_UP) {
            if (tapPending) {
                if (!cancelled && event.getEventTime() - event.getDownTime() < tapTimeout) {
                    tapX = touchStartX;
                    tapY = touchStartY;
                    listener.onTap(this);
                }
                tapPending = false;
            }
            if (dragging) {
                if (cancelled) {
                    listener.onDragCancel(this);
                } else {
                    listener.onDragEnd(this);
                }
                dragging = false;
            }
            return true;
        }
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
        if (action == MotionEvent.ACTION_DOWN
                || action == MotionEvent.ACTION_POINTER_DOWN
                || action == MotionEvent.ACTION_POINTER_UP) {
            if (pointerCount > 1) {
                tapPending = false;
                dragging = false;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                tapPending = true;
                if (dragging) {
                    listener.onDragEnd(this);
                    dragging = false;
                }
            }
            touchStartX = centroidX;
            touchStartY = centroidY;
        }
        currentX = centroidX;
        currentY = centroidY;
        if (!dragging) {
            float deltaX = centroidX - touchStartX;
            float deltaY = centroidY - touchStartY;
            if (pointerCount == 1 && (deltaX * deltaX) + (deltaY * deltaY) > touchSlopSquared) {
                tapPending = false;
                tapX = touchStartX;
                tapY = touchStartY;
                dragging = listener.onDragBegin(this);
            }
        }
        if (action == MotionEvent.ACTION_MOVE && dragging && listener.onDrag(this)) {
            touchStartX = centroidX;
            touchStartY = centroidY;
        }
        return true;
    }
}
