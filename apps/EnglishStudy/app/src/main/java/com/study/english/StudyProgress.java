package com.study.english;

import android.content.Context;
import android.content.SharedPreferences;

/** 本机学习记录：已自主完成、闯关答对和最近课程分别保存。 */
final class StudyProgress {
    private final SharedPreferences preferences;

    StudyProgress(Context context) {
        preferences = context.getSharedPreferences("english_study_v1", Context.MODE_PRIVATE);
    }

    boolean learned(int stage, int index) {
        return preferences.getBoolean("learned_" + stage + "_" + index, false);
    }

    void markLearned(int stage, int index) {
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("learned_" + stage + "_" + index, true);
        editor.apply();
    }

    boolean practiced(int stage, int index) {
        return preferences.getBoolean("practiced_" + stage + "_" + index, false);
    }

    void markCorrect(int stage, int index) {
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("practiced_" + stage + "_" + index, true);
        editor.apply();
    }

    int learnedCount(int stage) {
        int count = 0;
        for (int index = 0; index < 26; index++) {
            if (learned(stage, index)) {
                count++;
            }
        }
        return count;
    }

    int practicedCount(int stage) {
        int count = 0;
        for (int index = 0; index < 26; index++) {
            if (practiced(stage, index)) {
                count++;
            }
        }
        return count;
    }

    int resumeIndex(int stage) {
        int index = preferences.getInt("last_" + stage, 0);
        for (int offset = 0; offset < 26; offset++) {
            int next = (index + offset) % 26;
            if (!learned(stage, next)) {
                return next;
            }
        }
        return index;
    }

    void setLast(int stage, int index) {
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("last_" + stage, index);
        editor.apply();
    }
}
