package com.wanderer.journal.helpers.appearance;

import android.content.Context;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

/**
 * 视图显示和动画帮助器
 */
public class AppearanceHelper {

    /**
     * 获取屏幕宽度
     *
     * @param context 上下文
     * @return 屏幕像素宽度
     */
    public static int getScreenWidth(@NonNull Context context) {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        return dm.widthPixels;
    }

}
