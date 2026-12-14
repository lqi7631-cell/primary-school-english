package com.study.english;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public final class QuizEngineTest {
    public static void main(String[] args) {
        List<String> candidates = new ArrayList<>();
        candidates.add("/s/");
        candidates.add("/s/");
        candidates.add("/k/");
        candidates.add("/z/");
        candidates.add("/æ/");
        candidates.add("/æ/");
        candidates.add("/b/");
        for (int iteration = 0; iteration < 500; iteration++) {
            QuizEngine engine = new QuizEngine(new Random(iteration));
            List<Integer> indexes = engine.sampleLetters(10);
            if (indexes.size() != 10 || new HashSet<>(indexes).size() != 10) {
                throw new AssertionError("Duplicate or wrong count");
            }
            for (int index : indexes) {
                if (index < 0 || index >= 26) {
                    throw new AssertionError("Invalid letter index");
                }
            }
            List<String> options = engine.choices("/s/", candidates);
            if (options.size() != 4 || new HashSet<>(options).size() != 4 || !options.contains("/s/")) {
                throw new AssertionError("Invalid options");
            }
        }
        System.out.println("QuizEngine: 500 seeds, all unique question indexes and answer choices verified.");
    }
}
