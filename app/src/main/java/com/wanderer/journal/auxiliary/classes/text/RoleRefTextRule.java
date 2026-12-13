package com.wanderer.journal.auxiliary.classes.text;

import androidx.annotation.NonNull;

import com.wanderer.journal.auxiliary.interfaces.RichTextRule;
import com.wanderer.journal.helpers.text.rich.RoleRichText;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 角色引用的富文本规则（Java 通道）。
 *
 * 正则、显示文本与类型标识都取自 {@link RoleRichText}，
 * 与 Compose 界面共用同一套规则；子类只需要补上点击后的跳转。
 */
public abstract class RoleRefTextRule implements RichTextRule {
    @Override
    public Pattern getPattern() {
        return RoleRichText.INSTANCE.getJavaPattern();
    }

    @Override
    public String getDisplayText(@NonNull Matcher matcher) {
        return RoleRichText.INSTANCE.displayName(matcher.group(1));
    }

    @Override
    public String getKey() {
        return RoleRichText.INSTANCE.getKey();
    }

    @Override
    public String getTextTagData(@NonNull Matcher matcher) {
        return matcher.group(2);
    }
}
