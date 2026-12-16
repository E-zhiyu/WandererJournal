package com.wanderer.journal.helpers.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import androidx.annotation.NonNull;

public class TextHelper {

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
