package com.study.english;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** 纯 Java 闯关出题逻辑，保证一局不重复字母、选项不重复、答案唯一。 */
final class QuizEngine {
    private final Random random;

    QuizEngine(Random random) {
        this.random = random;
    }

    List<Integer> sampleLetters(int count) {
        if (count < 1 || count > 26) {
            throw new IllegalArgumentException("count");
        }
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < 26; i++) {
            indexes.add(i);
        }
        Collections.shuffle(indexes, random);
        return new ArrayList<>(indexes.subList(0, count));
    }

    List<String> choices(String answer, List<String> candidates) {
        Set<String> unique = new LinkedHashSet<>();
        for (String candidate : candidates) {
            if (!answer.equals(candidate)) {
                unique.add(candidate);
            }
        }
        if (unique.size() < 3) {
            throw new IllegalArgumentException("至少需要三个不同的干扰项");
        }
        List<String> distractors = new ArrayList<>(unique);
        Collections.shuffle(distractors, random);
        List<String> choices = new ArrayList<>();
        choices.add(answer);
        choices.add(distractors.get(0));
        choices.add(distractors.get(1));
        choices.add(distractors.get(2));
        Collections.shuffle(choices, random);
        return choices;
    }
}
