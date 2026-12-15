package com.wanderer.journal.helpers.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.text.Annotation;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.ReplacementSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.textfield.TextInputEditText;
import com.wanderer.journal.R;
import com.wanderer.journal.auxiliary.interfaces.RichTextRule;

import java.text.DecimalFormat;
import java.util.List;
import java.util.regex.Matcher;

public class TextHelper {
    //文件大小符号
    private static final String[] FILE_SIZE_CHAR = {
            "", "K", "M", "G", "T"
    };

    /**
     * 将单位为 B 的文件大小简写为字符串
     *
     * @param fileSize 要转换的Double值
     * @return 简写后的字符串
     */
    @NonNull
    public static String shortenFileSize(long fileSize) {
        double absValue = Math.abs(fileSize);
        int divisor = 1000;

        // 计算应该使用哪个单位
        int index = 0;
        double scaledValue = absValue;

        while (scaledValue >= divisor && index < FILE_SIZE_CHAR.length - 1) {
            scaledValue /= divisor;
            index++;
        }

        // 有后缀：使用普通格式（# 表示可选，不强制显示小数）
        String pattern = "#0." + "#".repeat(1);
        DecimalFormat df = new DecimalFormat(pattern);
        String formatted = df.format(scaledValue);

        // 组装结果
        return formatted + FILE_SIZE_CHAR[index];
    }

    /**
     * 将整型转换为罗马数字
     *
     * @param number 整型数据
     * @return 罗马数字字符串
     */
    public static String toRoman(int number) {
        if (number < 1 || number > 3999) return String.valueOf(number);

        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] romanLetters = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

        StringBuilder roman = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            while (number >= values[i]) {
                number -= values[i];
                roman.append(romanLetters[i]);
            }
        }
        return roman.toString();
    }

    /**
     * 为特定区域的文本添加点击事件
     *
     * @param context   上下文
     * @param start     开始下标
     * @param end       结束下标
     * @param clickData 点击后需要传递的字符串数据
     * @param builder   富文本构建器
     * @param rule      文本立体化规则
     */
    public static void addClickListener(
            Context context,
            int start,
            int end,
            String clickData,
            @NonNull SpannableStringBuilder builder,
            @NonNull RichTextRule rule
    ) {
        if (start < 0) start = 0;
        if (end > builder.length()) end = builder.length();

        int clickableColor = MaterialColors.getColor(
                context,
                android.R.attr.colorPrimary,
                context.getColor(R.color.color_primary)
        );

        builder.setSpan(
                new ClickableSpan() {
                    @Override
                    public void onClick(@NonNull View view) {
                        rule.onClick(clickData);
                    }

                    @Override
                    public void updateDrawState(@NonNull TextPaint ds) {
                        super.updateDrawState(ds);
                        ds.setColor(clickableColor);    //设置颜色
                        ds.setUnderlineText(false);     //无需下划线
                        ds.setFakeBoldText(true);       //加粗
                    }
                },
                start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        );
    }

    /**
     * 渲染高亮文本
     *
     * @param highlightedKeywords 高亮文本的正则表达式
     * @param raw                 原始文本（支持富文本）
     * @param context             上下文
     * @return 高亮后的文本
     */
    @NonNull
    public static CharSequence renderHighLightedText(
            List<String> highlightedKeywords,
            CharSequence raw,
            Context context
    ) {
        if (raw == null || raw.length() == 0) return "";
        if (highlightedKeywords == null || highlightedKeywords.isEmpty()) return raw;

        SpannableStringBuilder builder = new SpannableStringBuilder(raw);
        String rawStr = String.valueOf(raw);

        int heightLightedColor = MaterialColors.getColor(
                context,
                android.R.attr.colorFocusedHighlight,
                Color.parseColor("#FF5722")
        );

        //循环高亮文本
        for (String currentKeyWord : highlightedKeywords) {
            if (currentKeyWord.isEmpty()) continue;

            int startIndex = rawStr.toLowerCase().indexOf(currentKeyWord.toLowerCase());    //转换为小写再匹配
            while (startIndex >= 0) {
                int endIndex = startIndex + currentKeyWord.length();
                // 设置文字颜色为橘红色
                builder.setSpan(
                        new ForegroundColorSpan(heightLightedColor),
                        startIndex, endIndex, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                );

                // 循环查找，防止一句话里有多个相同的关键词
                startIndex = rawStr.indexOf(currentKeyWord, endIndex);
            }
        }

        return builder;
    }

    /**
     * 生成文本块
     *
     * @param context             上下文
     * @param highlightedKeywords 需要高亮的文本
     * @param display             文本块显示的文本
     * @param key                 文本块保存数据的关键字
     * @param value               文本块保存的数据
     */
    @NonNull
    public static SpannableString createTextTag(Context context, List<String> highlightedKeywords, String display, String key, String value) {
        SpannableString spannable = new SpannableString(display);

        //贴纸元数据绑定
        Annotation annotation = new Annotation(key, String.valueOf(value));
        spannable.setSpan(annotation, 0, display.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

        //绘制展示样式
        int defaultColor = MaterialColors.getColor(
                context,
                android.R.attr.colorPrimary,
                context.getColor(R.color.color_primary)
        );
        int highlightedColor = MaterialColors.getColor(
                context,
                android.R.attr.colorFocusedHighlight,
                Color.parseColor("#FF5722")
        );
        ReplacementSpan roundedBackgroundSpan = new HighLightableReplacementSpan(defaultColor, highlightedColor, highlightedKeywords);

        spannable.setSpan(roundedBackgroundSpan, 0, display.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

        return spannable;
    }

    /**
     * 将普通文本立体化
     *
     * @param context             上下文
     * @param highlightedKeywords 高亮文本
     * @param raw                 原始文本
     * @param rules               用于立体化的转换规则
     * @return 能够直接显示在{@link TextInputEditText}中的富文本，已将特定格式的文本转换为文本块
     */
    @NonNull
    public static CharSequence hierarchicFromString(Context context, @Nullable List<String> highlightedKeywords, String raw, RichTextRule... rules) {
        if (raw == null || raw.isEmpty() || rules == null || rules.length == 0)
            return raw == null ? "" : raw;

        SpannableStringBuilder builder = new SpannableStringBuilder();
        int cursor = 0; // 当前流水线扫描到的字符指针位置

        while (cursor < raw.length()) {
            MatchResultSnapshot closestMatch = null;

            // 遍历所有规则，看看在当前光标往后的文本里，谁留在最前面（start最小）
            for (RichTextRule rule : rules) {
                Matcher matcher = rule.getPattern().matcher(raw);

                // 从当前指针位置往后探测
                if (matcher.find(cursor)) {
                    // 如果这是第一个找到的，或者它比之前其他正则找到的更靠前
                    if (closestMatch == null || matcher.start() < closestMatch.start) {
                        closestMatch = new MatchResultSnapshot(matcher.start(), matcher.end(), rule, matcher);
                    }
                }
            }

            // 情况 A：后面再也没有任何规则能匹配上了，把剩下的文本作为普通文本追加，直接结束
            if (closestMatch == null) {
                builder.append(raw.substring(cursor));
                break;
            }

            // 情况 B：在后面找到了匹配项，但匹配项前面有一段普通文本（如 "今天和"）
            if (closestMatch.start > cursor) {
                builder.append(raw.substring(cursor, closestMatch.start));
            }

            // 情况 C：精准命中规则，开始调用该规则的自定义立体化包装
            RichTextRule matchedRule = closestMatch.rule;
            Matcher matchedMatcher = closestMatch.matcher;

            // 提取 UI 显示文案和绑定的数据
            String displayText = matchedRule.getDisplayText(matchedMatcher);
            String tagData = matchedRule.getTextTagData(matchedMatcher);

            // 立体化组装：生成带有输入框专用的 Annotation 和 ReplacementSpan 的标签
            // 这里我们需要动态识别不同的 Key，确保保存时能够区分出谁是谁
            String key = matchedRule.getKey();
            SpannableString richTag = createTextTag(context, highlightedKeywords, displayText, key, tagData);
            builder.append(richTag);

            //添加点击事件
            addClickListener(
                    context,
                    builder.length() - richTag.length(),
                    builder.length(),
                    tagData,
                    builder,
                    matchedRule
            );

            // 将光标指针强行推进到当前匹配完的暗号末尾，准备下一轮轮巡
            cursor = closestMatch.end;
        }

        return renderHighLightedText(highlightedKeywords, builder, context);
    }

    /**
     * 将扁平化的文本立体化，但是仍然返回普通文本
     *
     * @param raw   原始文本
     * @param rules 立体化的规则
     * @return 立体化后的普通文本
     */
    @NonNull
    public static String hierarchicButNormalText(String raw, RichTextRule... rules) {
        if (raw == null || raw.isEmpty() || rules == null || rules.length == 0) return "";

        StringBuilder builder = new StringBuilder();
        int cursor = 0; // 当前流水线扫描到的字符指针位置
        while (cursor < raw.length()) {
            MatchResultSnapshot closestMatch = null;

            // 遍历所有规则，看看在当前光标往后的文本里，谁留在最前面（start最小）
            for (RichTextRule rule : rules) {
                Matcher matcher = rule.getPattern().matcher(raw);

                // 从当前指针位置往后探测
                if (matcher.find(cursor)) {
                    // 如果这是第一个找到的，或者它比之前其他正则找到的更靠前
                    if (closestMatch == null || matcher.start() < closestMatch.start) {
                        closestMatch = new MatchResultSnapshot(matcher.start(), matcher.end(), rule, matcher);
                    }
                }
            }

            // 情况 A：后面再也没有任何规则能匹配上了，把剩下的文本作为普通文本追加，直接结束
            if (closestMatch == null) {
                builder.append(raw.substring(cursor));
                break;
            }

            // 情况 B：在后面找到了匹配项，但匹配项前面有一段普通文本（如 "今天和"）
            if (closestMatch.start > cursor) {
                builder.append(raw.substring(cursor, closestMatch.start));
            }

            // 情况 C：精准命中规则，开始调用该规则的自定义立体化包装
            RichTextRule matchedRule = closestMatch.rule;
            Matcher matchedMatcher = closestMatch.matcher;

            // 提取显示文案
            String displayText = matchedRule.getDisplayText(matchedMatcher);
            builder.append(displayText);

            // 将光标指针强行推进到当前匹配完的暗号末尾，准备下一轮轮巡
            cursor = closestMatch.end;
        }

        return builder.toString();
    }

    //内部类：用于记录某一次精准匹配的结果快照
    private static class MatchResultSnapshot {
        int start;              //匹配成功的起始下标
        int end;                //匹配成功的结束下标
        RichTextRule rule;   //富文本转换规则
        Matcher matcher;        //正则表达式匹配对象

        public MatchResultSnapshot(int start, int end, RichTextRule rule, Matcher matcher) {
            this.start = start;
            this.end = end;
            this.rule = rule;
            this.matcher = matcher;
        }
    }

    /**
     * 复制文本到剪贴板
     *
     * @param context 上下文
     * @param label   复制内容的标题
     * @param value   复制的内容
     */
    public static void copyToClipBoard(@NonNull Context context, String label, String value) {
        ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
        ClipData clipData = ClipData.newPlainText(label, value);
        if (clipboard != null) {
            clipboard.setPrimaryClip(clipData);
        }
    }
}
