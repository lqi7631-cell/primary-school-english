package com.study.english;

/** Determines whether a single touch is a lesson swipe without taking over vertical scrolling. */
final class LessonSwipe {
    private static final float HORIZONTAL_DOMINANCE = 1.35f;

    private enum State { IDLE, UNDECIDED, VERTICAL, HORIZONTAL, CANCELLED_HORIZONTAL }

    private final float touchSlop;
    private final float minimumDistance;
    private State state = State.IDLE;
    private float startX;
    private float startY;

    LessonSwipe(float touchSlop, float minimumDistance) {
        this.touchSlop = touchSlop;
        this.minimumDistance = minimumDistance;
    }

    void begin(float x, float y) {
        startX = x;
        startY = y;
        state = State.UNDECIDED;
    }

    void move(float x, float y) {
        if (state != State.UNDECIDED) {
            return;
        }
        float dx = Math.abs(x - startX);
        float dy = Math.abs(y - startY);
        if (dx > touchSlop && dx >= dy * HORIZONTAL_DOMINANCE) {
            state = State.HORIZONTAL;
        } else if (dy > touchSlop) {
            state = State.VERTICAL;
        }
    }

    boolean ownsTouch() {
        return state == State.HORIZONTAL || state == State.CANCELLED_HORIZONTAL;
    }

    void rejectMultiTouch() {
        if (ownsTouch()) {
            state = State.CANCELLED_HORIZONTAL;
        } else if (state != State.IDLE) {
            state = State.VERTICAL;
        }
    }

    int direction(float x, float y) {
        if (state != State.HORIZONTAL) {
            return 0;
        }
        float dx = x - startX;
        float distance = Math.abs(dx);
        float dy = Math.abs(y - startY);
        if (distance < minimumDistance || distance < dy * HORIZONTAL_DOMINANCE) {
            return 0;
        }
        return dx < 0 ? 1 : -1;
    }

    void reset() {
        state = State.IDLE;
    }

    /** Stay on the current lesson when a swipe points past either end. */
    static int adjacentIndex(int current, int count, int direction) {
        int candidate = current + direction;
        return candidate >= 0 && candidate < count ? candidate : current;
    }
}
