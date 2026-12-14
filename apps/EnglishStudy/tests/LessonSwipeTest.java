package com.study.english;

/** Run with javac and java; no Android runtime or test dependencies are needed. */
public final class LessonSwipeTest {
    public static void main(String[] args) {
        LessonSwipe swipe = new LessonSwipe(8, 56);

        swipe.begin(200, 100);
        swipe.move(197, 97);
        check(!swipe.ownsTouch(), "A tap must stay with the tapped control");
        check(swipe.direction(197, 97) == 0, "A tap cannot change lessons");

        swipe.begin(200, 100);
        swipe.move(185, 103);
        check(swipe.ownsTouch(), "A clearly horizontal drag must cancel the pressed control");
        check(swipe.direction(180, 104) == 0, "A short drag is not a swipe");
        check(swipe.direction(130, 115) == 1, "Left swipe goes to the next lesson");
        check(swipe.direction(195, 103) == 0, "Returning near the touch origin cancels navigation");

        swipe.begin(100, 100);
        swipe.move(115, 103);
        check(swipe.direction(170, 110) == -1, "Right swipe goes to the previous lesson");
        check(swipe.direction(170, 180) == 0, "A release turned vertical cannot change lessons");

        swipe.begin(200, 100);
        swipe.move(195, 120);
        swipe.move(65, 125);
        check(!swipe.ownsTouch(), "A vertical scroll remains a scroll even if the finger drifts");
        check(swipe.direction(65, 125) == 0, "A scroll cannot change lessons");

        swipe.begin(200, 100);
        swipe.move(182, 118);
        check(!swipe.ownsTouch(), "An ambiguous diagonal should not interrupt scrolling");

        swipe.begin(200, 100);
        swipe.rejectMultiTouch();
        swipe.move(125, 100);
        check(!swipe.ownsTouch(), "Two fingers before direction lock stay with Android");

        swipe.begin(200, 100);
        swipe.move(178, 101);
        swipe.rejectMultiTouch();
        check(swipe.ownsTouch(), "Keep consuming after the child has already been cancelled");
        check(swipe.direction(125, 100) == 0, "Two fingers cancel navigation");

        swipe.reset();
        swipe.move(100, 100);
        check(!swipe.ownsTouch(), "A cancelled touch cannot be restarted by a MOVE");

        check(LessonSwipe.adjacentIndex(0, 26, -1) == 0, "No right swipe from A to Z");
        check(LessonSwipe.adjacentIndex(25, 26, 1) == 25, "No left swipe from Z to A or the menu");
        check(LessonSwipe.adjacentIndex(24, 26, 1) == 25, "Advance within a lesson set");
        check(LessonSwipe.adjacentIndex(2, 44, -1) == 1, "Go back within the phoneme set");
        System.out.println("LessonSwipeTest passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
