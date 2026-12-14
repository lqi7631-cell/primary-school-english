package com.study.english;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 从本地课程数据读取与教程一致的字母、音素和例词，不依赖网络。 */
final class LessonData {
    final List<Letter> letters = new ArrayList<>();
    final List<Phoneme> phonemes = new ArrayList<>();

    static LessonData load(Context context) throws IOException, JSONException {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (InputStream input = context.getAssets().open("lessons.json")) {
            byte[] buffer = new byte[4096];
            int length;
            while ((length = input.read(buffer)) != -1) {
                content.write(buffer, 0, length);
            }
        }
        String text = new String(content.toByteArray(), StandardCharsets.UTF_8);
        JSONObject root = new JSONObject(text);
        LessonData result = new LessonData();
        JSONArray letterArray = root.getJSONArray("letters");
        for (int i = 0; i < letterArray.length(); i++) {
            JSONObject item = letterArray.getJSONObject(i);
            Letter letter = new Letter(item);
            result.letters.add(letter);
        }
        JSONArray phonemeArray = root.getJSONArray("phonemes");
        for (int i = 0; i < phonemeArray.length(); i++) {
            JSONObject item = phonemeArray.getJSONObject(i);
            Phoneme phoneme = new Phoneme(item);
            result.phonemes.add(phoneme);
        }
        if (result.letters.size() != 26 || result.phonemes.size() != 44) {
            throw new JSONException("课程字母或音标数量不正确");
        }
        return result;
    }

    static final class Word {
        final String text;
        final String ipa;
        final String meaning;
        final String audio;
        Word(JSONObject object) throws JSONException {
            text = object.getString("text");
            ipa = object.getString("ipa");
            meaning = object.getString("meaning");
            audio = object.getString("audio");
        }
    }

    static List<Word> readWords(JSONArray array) throws JSONException {
        List<Word> words = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            Word word = new Word(item);
            words.add(word);
        }
        return words;
    }

    static final class Variant {
        final String ipa;
        final boolean primary;
        final boolean silent;
        final String audio;
        final String note;
        final List<Word> words;
        Variant(JSONObject object) throws JSONException {
            ipa = object.getString("ipa");
            primary = object.getBoolean("primary");
            silent = object.getBoolean("silent");
            audio = object.getString("audio");
            note = object.getString("note");
            JSONArray wordArray = object.getJSONArray("words");
            words = readWords(wordArray);
        }
    }

    static final class Letter {
        final String upper;
        final String lower;
        final String nameIpa;
        final String nameAudio;
        final List<Variant> variants = new ArrayList<>();
        Letter(JSONObject object) throws JSONException {
            upper = object.getString("upper");
            lower = object.getString("lower");
            nameIpa = object.getString("nameIpa");
            nameAudio = object.getString("nameAudio");
            JSONArray array = object.getJSONArray("variants");
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                Variant variant = new Variant(item);
                variants.add(variant);
            }
            if (variants.isEmpty() || !variants.get(0).primary) {
                throw new JSONException("缺少基础读音 " + upper);
            }
        }
        Variant primary() {
            return variants.get(0);
        }
    }

    static final class Phoneme {
        final String ipa;
        final String group;
        final String tip;
        final String audio;
        final List<Word> words;
        Phoneme(JSONObject object) throws JSONException {
            ipa = object.getString("ipa");
            group = object.getString("group");
            tip = object.getString("tip");
            audio = object.getString("audio");
            JSONArray array = object.getJSONArray("words");
            words = readWords(array);
        }
    }
}
