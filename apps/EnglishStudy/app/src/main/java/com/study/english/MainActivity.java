package com.study.english;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 学生端：两个阶段独立学习，点读、认读闯关、发音闯关与本地进度。 */
public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(247, 245, 238);
    private static final int WHITE = Color.WHITE;
    private static final int INK = Color.rgb(34, 54, 61);
    private static final int MUTED = Color.rgb(89, 108, 113);
    private static final int TEAL = Color.rgb(22, 120, 109);
    private static final int PALE_TEAL = Color.rgb(222, 243, 237);
    private static final int PURPLE = Color.rgb(99, 76, 164);
    private static final int PALE_LILAC = Color.rgb(237, 230, 251);
    private static final int YELLOW = Color.rgb(255, 215, 145);
    private static final int RED = Color.rgb(164, 47, 48);
    private static final int PALE_RED = Color.rgb(253, 230, 229);
    private static final int LINE = Color.rgb(225, 229, 224);

    private enum Screen { HOME, GRID, LETTER, IPA_GRID, IPA_DETAIL, QUIZ, RESULT }
    private enum Action { HOME, GRID, LETTER, RESUME, IPA_GRID, IPA_DETAIL, IPA_FILTER, MARK, MORE, START_QUIZ, ANSWER, NEXT, RETRY, BACK }
    private static final int QUIZ_MATCH = 1;
    private static final int QUIZ_LISTEN = 2;
    private static final int QUIZ_BASIC = 3;
    private static final int QUIZ_EXTRA = 4;

    private LessonData data;
    private StudyProgress progress;
    private OfflineAudio audio;
    private QuizEngine engine;
    private final Random random = new Random();
    private LinearLayout page;
    private Screen screen = Screen.HOME;
    private LessonSwipe lessonSwipe;
    private Screen swipeScreen;
    private int stage = 1;
    private int letterIndex = 0;
    private int phonemeIndex = 0;
    private int ipaFilter = 0;
    private boolean extraVisible = false;
    private int quizType;
    private int position;
    private int score;
    private List<Integer> quizLetters;
    private Question question;
    private String selected;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        lessonSwipe = new LessonSwipe(touchSlop, Math.max(dp(56), touchSlop * 3));
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        progress = new StudyProgress(this);
        audio = new OfflineAudio(this);
        engine = new QuizEngine(random);
        try {
            data = LessonData.load(this);
        } catch (Exception error) {
            startPage("课程加载失败", "请重新安装完整的 APK。", false);
            text(page, error.getClass().getSimpleName(), 15, MUTED, false);
            return;
        }
        showHome();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (audio != null) {
            audio.stop();
        }
    }

    @Override
    protected void onDestroy() {
        if (audio != null) {
            audio.stop();
        }
        super.onDestroy();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (lessonSwipe == null) {
            return super.dispatchTouchEvent(event);
        }

        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            lessonSwipe.reset();
            if (screen == Screen.LETTER || screen == Screen.IPA_DETAIL) {
                swipeScreen = screen;
                lessonSwipe.begin(event.getX(), event.getY());
            } else {
                swipeScreen = null;
            }
            return super.dispatchTouchEvent(event);
        }
        if (swipeScreen == null) {
            return super.dispatchTouchEvent(event);
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            boolean consumed = lessonSwipe.ownsTouch();
            lessonSwipe.reset();
            swipeScreen = null;
            return consumed || super.dispatchTouchEvent(event);
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN || event.getPointerCount() > 1) {
            lessonSwipe.rejectMultiTouch();
            return lessonSwipe.ownsTouch() || super.dispatchTouchEvent(event);
        }

        if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            boolean previouslyOwned = lessonSwipe.ownsTouch();
            if (!previouslyOwned) {
                for (int i = 0; i < event.getHistorySize(); i++) {
                    lessonSwipe.move(event.getHistoricalX(i), event.getHistoricalY(i));
                }
                lessonSwipe.move(event.getX(), event.getY());
            }
            boolean captured = lessonSwipe.ownsTouch();
            if (captured && !previouslyOwned) {
                // End the child's pressed/scroll gesture before swallowing the horizontal stream.
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try {
                    super.dispatchTouchEvent(cancel);
                } finally {
                    cancel.recycle();
                }
            }
            if (action == MotionEvent.ACTION_UP) {
                Screen startedOn = swipeScreen;
                int direction = lessonSwipe.direction(event.getX(), event.getY());
                lessonSwipe.reset();
                swipeScreen = null;
                if (startedOn == screen && direction != 0) {
                    changeLessonBySwipe(direction);
                }
            }
            if (captured) {
                return true;
            }
        }
        return super.dispatchTouchEvent(event);
    }

    private void changeLessonBySwipe(int direction) {
        if (screen == Screen.LETTER) {
            int destination = LessonSwipe.adjacentIndex(letterIndex, data.letters.size(), direction);
            if (destination != letterIndex) {
                audio.stop();
                showLetter(destination, false);
            }
        } else if (screen == Screen.IPA_DETAIL) {
            int destination = LessonSwipe.adjacentIndex(phonemeIndex, data.phonemes.size(), direction);
            if (destination != phonemeIndex) {
                audio.stop();
                showPhonemeDetail(destination);
            }
        }
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    private void goBack() {
        audio.stop();
        if (screen == Screen.LETTER) {
            showGrid(stage);
        } else if (screen == Screen.IPA_DETAIL) {
            showIpaGrid(ipaFilter);
        } else if (screen == Screen.QUIZ || screen == Screen.RESULT) {
            showGrid(quizType <= QUIZ_LISTEN ? 1 : 2);
        } else if (screen != Screen.HOME) {
            showHome();
        } else {
            super.onBackPressed();
        }
    }

    /** 每个页面使用统一的可滚动布局，适应小屏手机和较大的字体。 */
    private void startPage(String title, String subtitle, boolean back) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener(new SafeInsets());
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(12), dp(18), dp(34));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
        if (back) {
            Button button = button("‹ 返回", WHITE, INK, Action.BACK, 0);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(92), dp(48));
            size.bottomMargin = dp(9);
            page.addView(button, size);
        }
        text(page, title, 30, INK, true);
        text(page, subtitle, 15, MUTED, false);
        space(page, 16);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            root.requestApplyInsets();
        }
    }

    private final class SafeInsets implements View.OnApplyWindowInsetsListener {
        @Override
        public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    private GradientDrawable outlined(int color, int border) {
        GradientDrawable background = shape(color, 18);
        background.setStroke(dp(1), border);
        return background;
    }

    private TextView text(LinearLayout parent, String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(dp(3), 1.0f);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    private void centered(LinearLayout parent, String value, float size, int color, boolean bold) {
        TextView view = text(parent, value, size, color, bold);
        view.setGravity(Gravity.CENTER);
    }

    private void space(LinearLayout parent, int height) {
        View view = new View(this);
        parent.addView(view, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private LinearLayout card(LinearLayout parent, int color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(outlined(color, color == WHITE ? LINE : color));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(card, params);
        return card;
    }

    private Button baseButton(String label, int color, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setTextColor(foreground);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        button.setBackground(shape(color, 14));
        return button;
    }

    private Button button(String label, int color, int foreground, Action action, int index) {
        Button button = baseButton(label, color, foreground);
        button.setOnClickListener(new NavigationClick(action, index));
        return button;
    }

    private Button audioButton(String label, int color, int foreground, String key) {
        Button button = baseButton(label, color, foreground);
        button.setOnClickListener(new AudioClick(key));
        return button;
    }

    private void addButton(LinearLayout parent, Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(9);
        parent.addView(button, params);
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    private void weighted(LinearLayout row, View view, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, height > 0 ? dp(height) : -2, 1f);
        params.leftMargin = dp(3);
        params.rightMargin = dp(3);
        params.topMargin = dp(4);
        params.bottomMargin = dp(4);
        row.addView(view, params);
    }

    private void section(String title) {
        space(page, 3);
        text(page, title, 20, INK, true);
        space(page, 8);
    }

    private void showHome() {
        screen = Screen.HOME;
        startPage("英语小冒险", "Hello!  每天学一点，收集你的学习星星。", false);
        LinearLayout hero = card(page, YELLOW);
        text(hero, "A  B  C   •   Let's go!", 27, INK, true);
        space(hero, 4);
        text(hero, "先认识字母，再发现单词里的声音。\n在手机上就能点读、练习和查看进度。", 15, INK, false);
        homeStage(1, "01", "认识 26 个字母", "大写、小写、字母名称和听音认读", TEAL, PALE_TEAL);
        homeStage(2, "02", "字母发音与音标", "常见读音、例词、44 个音标和拼读", PURPLE, PALE_LILAC);
        addButton(page, button("音标小字典 · 44 音", WHITE, INK, Action.IPA_GRID, 0));
        space(page, 8);
        text(page, "英式教学发音 · 本地合成语音 · 离线学习\n无广告、无账户、无联网权限。", 13, MUTED, false);
    }

    private void homeStage(int level, String number, String title, String desc, int accent, int pale) {
        LinearLayout block = card(page, WHITE);
        text(block, number + "   " + title, 22, accent, true);
        text(block, desc, 15, MUTED, false);
        space(block, 10);
        int learned = progress.learnedCount(level);
        int practiced = progress.practicedCount(level);
        progressBar(block, learned, 26);
        text(block, "已学 " + learned + "/26   •   闯关答对 " + practiced + "/26", 13, MUTED, false);
        LinearLayout actions = row(block);
        weighted(actions, button("开始 / 继续", accent, WHITE, Action.RESUME, level), 50);
        weighted(actions, button("课程目录", pale, accent, Action.GRID, level), 50);
    }

    private void progressBar(LinearLayout parent, int count, int max) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(max);
        bar.setProgress(count);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(TEAL));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(LINE));
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(9)));
        space(parent, 4);
    }

    private void showGrid(int level) {
        stage = level;
        screen = Screen.GRID;
        int accent = level == 1 ? TEAL : PURPLE;
        String title = level == 1 ? "第一步 · 字母认识" : "第二步 · 发音与音标";
        String subtitle = level == 1 ? "点击字母开始，认清大写、小写和名称。" : "先学基础音，再展开其他常见读法。";
        startPage(title, subtitle, true);
        LinearLayout summary = card(page, level == 1 ? PALE_TEAL : PALE_LILAC);
        text(summary, "已学 " + progress.learnedCount(level) + "/26", 21, accent, true);
        progressBar(summary, progress.learnedCount(level), 26);
        addButton(summary, button("继续学习", accent, WHITE, Action.RESUME, level));
        for (int i = 0; i < 26; i += 4) {
            LinearLayout line = row(page);
            for (int j = 0; j < 4; j++) {
                int index = i + j;
                if (index < 26) {
                    LessonData.Letter letter = data.letters.get(index);
                    boolean learned = progress.learned(level, index);
                    boolean practiced = progress.practiced(level, index);
                    String badge = practiced ? " ★" : learned ? " ✓" : "";
                    String label = letter.upper + " " + letter.lower + badge;
                    if (level == 2) {
                        label += "\n" + letter.primary().ipa;
                    }
                    Button tile = button(label, learned ? (level == 1 ? PALE_TEAL : PALE_LILAC) : WHITE,
                            learned ? accent : INK, Action.LETTER, index);
                    tile.setTextSize(17);
                    tile.setContentDescription(letter.upper + " " + letter.lower + (learned ? " 已学" : " 未学"));
                    weighted(line, tile, 67);
                } else {
                    View blank = new View(this);
                    weighted(line, blank, 67);
                }
            }
        }
        section("来闯关");
        if (level == 1) {
            addButton(page, button("大小写配对 · 10 题", TEAL, WHITE, Action.START_QUIZ, QUIZ_MATCH));
            addButton(page, button("听字母名选字母 · 10 题", PALE_TEAL, TEAL, Action.START_QUIZ, QUIZ_LISTEN));
        } else {
            addButton(page, button("基础读音闯关 · 10 题", PURPLE, WHITE, Action.START_QUIZ, QUIZ_BASIC));
            addButton(page, button("其他常用读音挑战 · 10 题", PALE_LILAC, PURPLE, Action.START_QUIZ, QUIZ_EXTRA));
            addButton(page, button("44 音标小字典", WHITE, INK, Action.IPA_GRID, 0));
        }
        space(page, 6);
        text(page, "✓ 自主学习完成   ★ 闯关曾答对", 13, MUTED, false);
    }

    private void showLetter(int index, boolean expanded) {
        stage = Math.max(1, Math.min(stage, 2));
        letterIndex = index;
        extraVisible = expanded;
        screen = Screen.LETTER;
        progress.setLast(stage, index);
        LessonData.Letter letter = data.letters.get(index);
        int accent = stage == 1 ? TEAL : PURPLE;
        startPage("第 " + (index + 1) + "/26 课", stage == 1 ? "看、听、认字母。左滑下一课，右滑上一课。" : "听音读单词。左滑下一课，右滑上一课。", true);
        LinearLayout hero = card(page, stage == 1 ? PALE_TEAL : PALE_LILAC);
        LinearLayout letters = row(hero);
        letterTile(letters, letter.upper, "大写", letter.nameAudio, accent);
        letterTile(letters, letter.lower, "小写", letter.nameAudio, accent);
        space(hero, 9);
        centered(hero, "字母名称  " + letter.nameIpa, 22, INK, true);
        addButton(hero, audioButton("▶ 听字母名", accent, WHITE, letter.nameAudio));
        if (stage == 1) {
            LinearLayout hint = card(page, WHITE);
            text(hint, "它们是一对好朋友", 20, INK, true);
            text(hint, letter.upper + " 是大写，" + letter.lower + " 是小写。两个形状对应同一个字母名称。", 16, MUTED, false);
            text(hint, "试一试：指着大写和小写，各说一次字母名称。", 16, INK, false);
        } else {
            variantCard(page, letter.primary(), "基础读音 · 先学这个");
            if (letter.variants.size() > 1) {
                String label = extraVisible ? "收起其他常见读音  ▴" : "展开其他常见读音（" + (letter.variants.size() - 1) + "）  ▾";
                addButton(page, button(label, WHITE, PURPLE, Action.MORE, 0));
                space(page, 10);
                if (extraVisible) {
                    for (int i = 1; i < letter.variants.size(); i++) {
                        LessonData.Variant variant = letter.variants.get(i);
                        variantCard(page, variant, "拓展读音");
                    }
                }
            }
            text(page, "注意：字母名称和单词里的读音不是一回事。", 14, MUTED, false);
        }
        boolean known = progress.learned(stage, index);
        addButton(page, button(known ? "✓ 已学会 · 继续复习" : "我认识了！完成本课", known ? PALE_TEAL : accent, known ? TEAL : WHITE, Action.MARK, index));
        LinearLayout nav = row(page);
        Button previous = button("‹ 上一课", WHITE, INK, Action.LETTER, Math.max(0, index - 1));
        previous.setEnabled(index > 0);
        weighted(nav, previous, 52);
        String nextLabel = index == 25 ? "回到课程目录" : "下一课 ›";
        Action nextAction = index == 25 ? Action.GRID : Action.LETTER;
        int nextArg = index == 25 ? stage : index + 1;
        weighted(nav, button(nextLabel, accent, WHITE, nextAction, nextArg), 52);
    }

    private void letterTile(LinearLayout parent, String letter, String label, String key, int accent) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(8), dp(4), dp(8));
        tile.setBackground(shape(WHITE, 20));
        TextView symbol = text(tile, letter, 68, accent, true);
        symbol.setGravity(Gravity.CENTER);
        centered(tile, label + "  ▶", 15, MUTED, false);
        tile.setOnClickListener(new AudioClick(key));
        tile.setContentDescription(label + " " + letter + "，点击播放字母名称");
        weighted(parent, tile, 151);
    }

    private String contextualWord(String key) {
        // 浊塞音/浊塞擦音脱离元音时，合成器的孤立发音可能无声；
        // 此处明确播放例词中的该音，而不是额外添加一个元音冒充单个音标。
        switch (key) {
            case "sound_21": return "bag";
            case "sound_23": return "dog";
            case "sound_25": return "goat";
            case "sound_35": return "jam";
            default: return "";
        }
    }

    private void addSoundButton(LinearLayout parent, String ipa, String key) {
        String contextual = contextualWord(key);
        String label = contextual.isEmpty() ? "▶ 听音标 " + ipa : "▶ 听 " + contextual + " 中的 " + ipa;
        addButton(parent, audioButton(label, PALE_LILAC, PURPLE, key));
        if (!contextual.isEmpty()) {
            text(parent, "这个音用例词示范，不单独添加元音。", 13, MUTED, false);
        }
    }

    private void variantCard(LinearLayout parent, LessonData.Variant variant, String label) {
        LinearLayout block = card(parent, WHITE);
        text(block, label, 15, PURPLE, true);
        text(block, variant.ipa, 35, INK, true);
        if (!variant.note.isEmpty()) {
            text(block, variant.note, 14, MUTED, false);
        }
        if (!variant.silent) {
            addSoundButton(block, variant.ipa, variant.audio);
        }
        for (LessonData.Word word : variant.words) {
            wordCard(block, word);
        }
    }

    private void wordCard(LinearLayout parent, LessonData.Word word) {
        space(parent, 8);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(12), dp(9), dp(8), dp(9));
        line.setBackground(shape(BG, 13));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        line.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        text(left, word.text, 26, INK, true);
        text(left, word.ipa + "   " + word.meaning, 15, MUTED, false);
        Button say = audioButton("▶", PALE_TEAL, TEAL, word.audio);
        say.setContentDescription("播放单词 " + word.text);
        line.addView(say, new LinearLayout.LayoutParams(dp(58), dp(50)));
        parent.addView(line, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showIpaGrid(int filter) {
        screen = Screen.IPA_GRID;
        ipaFilter = filter;
        startPage("音标小字典", "44 个传统英式音标 · 点一个，听一听并学例词。", true);
        LinearLayout selectors = row(page);
        String[] filters = {"全部", "单元音", "双元音", "辅音"};
        for (int i = 0; i < filters.length; i++) {
            Button choice = button(filters[i], i == filter ? PURPLE : WHITE, i == filter ? WHITE : INK, Action.IPA_FILTER, i);
            choice.setTextSize(14);
            weighted(selectors, choice, 48);
        }
        for (int group = 1; group <= 3; group++) {
            if (filter != 0 && filter != group) {
                continue;
            }
            section(filters[group]);
            List<Integer> indexes = new ArrayList<>();
            for (int i = 0; i < data.phonemes.size(); i++) {
                LessonData.Phoneme item = data.phonemes.get(i);
                if (item.group.equals(filters[group])) {
                    indexes.add(i);
                }
            }
            for (int i = 0; i < indexes.size(); i += 4) {
                LinearLayout line = row(page);
                for (int j = 0; j < 4; j++) {
                    if (i + j < indexes.size()) {
                        int index = indexes.get(i + j);
                        LessonData.Phoneme item = data.phonemes.get(index);
                        Button itemButton = button(item.ipa + "\n▶", WHITE, PURPLE, Action.IPA_DETAIL, index);
                        itemButton.setTextSize(19);
                        weighted(line, itemButton, 66);
                    } else {
                        weighted(line, new View(this), 66);
                    }
                }
            }
        }
        space(page, 8);
        text(page, "不同英式口音对少数音素的读法会有差别。/ʊə/ 常见于传统音标教材。", 14, MUTED, false);
    }

    private void showPhonemeDetail(int index) {
        phonemeIndex = index;
        screen = Screen.IPA_DETAIL;
        LessonData.Phoneme phoneme = data.phonemes.get(index);
        startPage("音标 · " + phoneme.group, "观察口型并听例词。左右滑动切换音标。", true);
        LinearLayout hero = card(page, PALE_LILAC);
        centered(hero, phoneme.ipa, 70, PURPLE, true);
        text(hero, phoneme.tip, 17, INK, false);
        addSoundButton(hero, phoneme.ipa, phoneme.audio);
        LinearLayout words = card(page, WHITE);
        text(words, "把声音放进单词", 21, INK, true);
        for (LessonData.Word word : phoneme.words) {
            wordCard(words, word);
        }
        LinearLayout navigation = row(page);
        Button prev = button("‹ 上一个", WHITE, INK, Action.IPA_DETAIL, Math.max(0,index - 1));
        prev.setEnabled(index > 0);
        weighted(navigation, prev, 50);
        Button next = button("下一个 ›", PURPLE, WHITE, Action.IPA_DETAIL, Math.min(data.phonemes.size() - 1, index + 1));
        next.setEnabled(index < data.phonemes.size() - 1);
        weighted(navigation, next, 50);
    }

    private void startQuiz(int type) {
        quizType = type;
        quizLetters = engine.sampleLetters(10);
        position = 0;
        score = 0;
        createQuestion();
        showQuestion();
    }

    private void createQuestion() {
        int index = quizLetters.get(position);
        LessonData.Letter target = data.letters.get(index);
        Question next = new Question();
        next.letterIndex = index;
        next.primary = true;
        List<String> pool = new ArrayList<>();
        if (quizType == QUIZ_MATCH) {
            boolean upperPrompt = position % 2 == 0;
            next.prompt = upperPrompt ? "找到它的小写字母" : "找到它的大写字母";
            next.display = upperPrompt ? target.upper : target.lower;
            next.answer = upperPrompt ? target.lower : target.upper;
            next.audio = target.nameAudio;
            for (LessonData.Letter letter : data.letters) {
                pool.add(upperPrompt ? letter.lower : letter.upper);
            }
        } else if (quizType == QUIZ_LISTEN) {
            next.prompt = "听字母名称，选出对应字母";
            next.display = "?";
            next.answer = target.upper;
            next.audio = target.nameAudio;
            for (LessonData.Letter letter : data.letters) {
                pool.add(letter.upper);
            }
        } else {
            LessonData.Variant variant = target.primary();
            if (quizType == QUIZ_EXTRA) {
                List<LessonData.Variant> alternatives = new ArrayList<>();
                for (LessonData.Variant item : target.variants) {
                    if (!item.primary && !item.silent) {
                        alternatives.add(item);
                    }
                }
                if (!alternatives.isEmpty()) {
                    int choice = random.nextInt(alternatives.size());
                    variant = alternatives.get(choice);
                }
            }
            LessonData.Word word = variant.words.get(0);
            next.prompt = "听单词，选出其中 " + (target.upper.equals("Q") ? "qu" : target.lower) + " 的读音";
            next.display = word.text;
            next.meaning = word.meaning;
            next.answer = variant.ipa;
            next.audio = word.audio;
            next.primary = variant.primary;
            for (LessonData.Letter letter : data.letters) {
                for (LessonData.Variant item : letter.variants) {
                    if (!item.silent) {
                        pool.add(item.ipa);
                    }
                }
            }
        }
        next.options = engine.choices(next.answer, pool);
        question = next;
        selected = null;
    }

    private void showQuestion() {
        screen = Screen.QUIZ;
        startPage("学习闯关", "第 " + (position + 1) + "/10 题   •   答对 " + score + " 题", true);
        progressBar(page, position + (selected == null ? 0 : 1), 10);
        LinearLayout block = card(page, YELLOW);
        centered(block, question.prompt, 18, INK, true);
        space(block, 8);
        centered(block, question.display, quizType <= QUIZ_LISTEN ? 70 : 41, INK, true);
        if (question.meaning != null && selected != null) {
            centered(block, question.meaning, 16, MUTED, false);
        }
        addButton(block, audioButton(quizType == QUIZ_LISTEN ? "▶ 听字母名" : quizType == QUIZ_MATCH ? "▶ 听名称" : "▶ 听单词", TEAL, WHITE, question.audio));
        for (int i = 0; i < question.options.size(); i += 2) {
            LinearLayout answers = row(page);
            for (int j = 0; j < 2; j++) {
                int index = i + j;
                String option = question.options.get(index);
                int color = WHITE;
                int foreground = INK;
                if (selected != null && option.equals(question.answer)) {
                    color = PALE_TEAL;
                    foreground = TEAL;
                } else if (selected != null && option.equals(selected)) {
                    color = PALE_RED;
                    foreground = RED;
                }
                Button optionButton = button(option, color, foreground, Action.ANSWER, index);
                optionButton.setTextSize(28);
                optionButton.setEnabled(selected == null);
                weighted(answers, optionButton, 83);
            }
        }
        if (selected != null) {
            boolean right = selected.equals(question.answer);
            LinearLayout feedback = card(page, right ? PALE_TEAL : PALE_RED);
            centered(feedback, right ? "★ 太棒了，答对啦！" : "差一点，正确答案是 " + question.answer, 19, right ? TEAL : RED, true);
            if (quizType >= QUIZ_BASIC) {
                centered(feedback, "再听一下单词，注意这个声音。", 14, INK, false);
            }
            addButton(page, button(position == 9 ? "查看闯关结果" : "下一题 ›", TEAL, WHITE, Action.NEXT, 0));
        } else {
            space(page, 9);
            centered(page, "慢慢想，选一个答案。", 15, MUTED, false);
        }
    }

    private void answer(int index) {
        if (selected != null) {
            return;
        }
        selected = question.options.get(index);
        if (selected.equals(question.answer)) {
            score++;
            if (quizType <= QUIZ_LISTEN) {
                progress.markCorrect(1, question.letterIndex);
            } else if (question.primary) {
                progress.markCorrect(2, question.letterIndex);
            }
        }
        showQuestion();
    }

    private void nextQuestion() {
        if (selected == null) {
            return;
        }
        position++;
        if (position >= quizLetters.size()) {
            showResult();
        } else {
            createQuestion();
            showQuestion();
        }
    }

    private void showResult() {
        screen = Screen.RESULT;
        startPage("闯关完成！", "每一次练习，都是一点进步。", true);
        LinearLayout result = card(page, YELLOW);
        centered(result, score >= 9 ? "★★★" : score >= 6 ? "★★" : "★", 42, PURPLE, true);
        centered(result, score + " / 10", 58, INK, true);
        centered(result, score >= 8 ? "太棒了！继续挑战新内容。" : "再练一次就会更熟悉。", 18, INK, false);
        addButton(page, button("再玩一次", TEAL, WHITE, Action.RETRY, 0));
        addButton(page, button("返回课程", WHITE, INK, Action.GRID, quizType <= QUIZ_LISTEN ? 1 : 2));
        addButton(page, button("回首页", WHITE, INK, Action.HOME, 0));
    }

    private static final class Question {
        int letterIndex;
        boolean primary;
        String prompt;
        String display;
        String answer;
        String audio;
        String meaning;
        List<String> options;
    }

    private final class AudioClick implements View.OnClickListener {
        private final String key;
        AudioClick(String key) {
            this.key = key;
        }
        @Override
        public void onClick(View view) {
            audio.play(key);
        }
    }

    private final class NavigationClick implements View.OnClickListener {
        private final Action action;
        private final int index;
        NavigationClick(Action action, int index) {
            this.action = action;
            this.index = index;
        }
        @Override
        public void onClick(View view) {
            audio.stop();
            switch (action) {
                case HOME: showHome(); break;
                case GRID: showGrid(index); break;
                case RESUME:
                    stage = index;
                    int nextIndex = progress.resumeIndex(stage);
                    showLetter(nextIndex, false);
                    break;
                case LETTER: showLetter(index, false); break;
                case IPA_GRID: showIpaGrid(0); break;
                case IPA_FILTER: showIpaGrid(index); break;
                case IPA_DETAIL: showPhonemeDetail(index); break;
                case MORE: showLetter(letterIndex, !extraVisible); break;
                case MARK:
                    progress.markLearned(stage, index);
                    Toast.makeText(MainActivity.this, "太棒了！本课已完成。", Toast.LENGTH_SHORT).show();
                    showLetter(index, extraVisible);
                    break;
                case START_QUIZ: startQuiz(index); break;
                case ANSWER: answer(index); break;
                case NEXT: nextQuestion(); break;
                case RETRY: startQuiz(quizType); break;
                case BACK: goBack(); break;
            }
        }
    }
}
