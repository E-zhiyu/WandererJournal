package com.wanderer.journal.ui.pages.statistics;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupWindow;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;

import com.google.android.material.chip.Chip;
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter;
import com.wanderer.journal.auxiliary.classes.statistics.EmotionTagStatistics;
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphEmotionTagStatistics;
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics;
import com.wanderer.journal.auxiliary.enums.text.EmotionType;
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship;
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings;
import com.wanderer.journal.data.save.db.DiaryDb;
import com.wanderer.journal.data.save.db.TypeConverter;
import com.wanderer.journal.data.save.db.daos.DiaryDao;
import com.wanderer.journal.data.save.db.entities.RoleEntity;
import com.wanderer.journal.data.save.db.entities.composite.union.UsedEmotionTagUnionModel;
import com.wanderer.journal.data.save.db.services.DiaryService;
import com.wanderer.journal.data.save.db.services.ParagraphService;
import com.wanderer.journal.data.save.preference.TipPreference;
import com.wanderer.journal.databinding.ActivityStatisticsBinding;
import com.wanderer.journal.databinding.PopupWindowMemeryPixelBinding;
import com.wanderer.journal.helpers.ExceptionHelper;
import com.wanderer.journal.helpers.appearance.AppearanceHelper;
import com.wanderer.journal.ui.others.decoration.MonthHeaderDecoration;
import com.wanderer.journal.ui.pages.diary.read.ReadActivity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.noties.markwon.Markwon;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class StatisticsActivity extends AppCompatActivity {
    private ActivityStatisticsBinding binding;  //绑定的XML布局
    private final CompositeDisposable disposable = new CompositeDisposable();   //订阅列表
    private MonthHeaderDecoration headerDecoration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityStatisticsBinding.inflate(getLayoutInflater());

        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);
            binding.scrollView.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        initGuide();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        disposable.dispose();
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        //工具栏
        binding.toolbar.setNavigationOnClickListener(view -> finish());

        //两个连续日期卡片
        AppearanceHelper.setRadius(
                this,
                binding.continuousCountCard,
                AppearanceHelper.MEDIUM_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS
        );
        AppearanceHelper.setRadius(
                this,
                binding.maxContinuousCard,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.MEDIUM_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS
        );

        //连续日期数据
        DiaryDao dao = DiaryDb.getInstance(this).diaryDao();
        disposable.add(dao.getDiaryDateSingle(LocalDate.now())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        this::initDateContinuous,
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );

        //最大和平均段落字符数量
        DiaryDb db = DiaryDb.getInstance(this);
        AppearanceHelper.setRadius(
                this,
                binding.maxCharacterCountCard,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.MEDIUM_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS
        );
        AppearanceHelper.setRadius(
                this,
                binding.averageCharacterCountCard,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.SMALL_CARD_RADIUS,
                AppearanceHelper.MEDIUM_CARD_RADIUS
        );
//        disposable.add(db.diaryDao().getDiaryLengthStatisticFlow(db)
//                .observeOn(AndroidSchedulers.mainThread())
//                .subscribeOn(Schedulers.io())
//                .subscribe(
//                        diaryLength -> {
//                            int max = diaryLength.getMax();
//                            int avg = diaryLength.getAvg();
//
//                            String maxStr = max + "字";
//                            String avgStr = avg + "字";
//                            binding.maxCharacterCountText.setText(maxStr);
//                            binding.averageCharacterCountText.setText(avgStr);
//                        },
//                        e -> ExceptionHelper.showExceptionDialog(this, e)
//                )
//        );

        //记忆像素
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lastYear = now.plusYears(-1);
        disposable.add(db.paragraphDao().getAverageDiaryLengthSingleInTimeRange(lastYear, now)
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        this::initMemeryPixelRecycler,
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );

        //角色统计
        initRoleStatisticsCard();

        //情绪标签统计
        initEmotionStatisticsCard();

        //段落统计
        initParagraphStatisticsCard();
    }

    /**
     * 初始化用户引导
     */
    private void initGuide() {
        //角色引用的方法
        TipPreference.showTip(
                binding.weekLayout,
                Gravity.END,
                "点击记忆像素可查看当天日记",
                TipPreference.KEY_MEMERY_PIXEL_CHECK,
                1
        );
    }

    /**
     * 初始化连续日期数据
     *
     * @param existedDateList 所有日记的日期
     */
    private void initDateContinuous(@NonNull List<LocalDate> existedDateList) {
        int currentContinuous = 0;  //当前连续天数
        int maxContinuous = 0;      //最大连续天数

        //遍历获取数据
        for (int i = 0; i < existedDateList.size() - 1; i++) {
            LocalDate current = existedDateList.get(i);
            LocalDate next = existedDateList.get(i + 1);

            //判断是否到了末尾，防止一直不写日记仍然有连续计数的情况
            if (i == existedDateList.size() - 2) {
                LocalDate now = LocalDate.now();
                long differenceToNow = ChronoUnit.DAYS.between(next, now);
                if (differenceToNow > 1) {
                    currentContinuous = 0;  //归零
                    continue;
                }
            }

            //计算两个日期间隔天数
            long difference = ChronoUnit.DAYS.between(current, next);
            if (difference == 1) {          //日期连续
                currentContinuous = currentContinuous == 0 ? 2 : currentContinuous + 1;
                maxContinuous = Math.max(maxContinuous, currentContinuous); //如果有更大值则更新
            } else if (difference > 1) {    //日期不连续
                currentContinuous = 0;      //归零当前连续值
            }
        }

        //更新连续天数文本
        binding.continuousCountText.setText(String.valueOf(currentContinuous));
        binding.maxContinuousText.setText(String.valueOf(maxContinuous));
    }

    /**
     * 初始化记忆像素
     *
     * @param avgDiaryLength 平均日记长度，作为长度分级的依据
     */
    private void initMemeryPixelRecycler(int avgDiaryLength) {
        //实例化一个7行的网格布局并应用于Recycler
        GridLayoutManager layoutManager = new GridLayoutManager(
                this,
                7, // 7行，代表周一到周日
                GridLayoutManager.HORIZONTAL, // 横向滚动，这样左边是旧日期，右边是新日期
                false
        );
        binding.memeryPixelRecycler.setLayoutManager(layoutManager);

        MemeryPixelAdapter adapter = new MemeryPixelAdapter(
                avgDiaryLength,
                (model, view) -> {
                    if (model == null) {
                        return;
                    }

                    //构建悬浮视图
                    PopupWindowMemeryPixelBinding windowBinding = PopupWindowMemeryPixelBinding.inflate(
                            LayoutInflater.from(this)
                    );
                    PopupWindow popupWindow = new PopupWindow(
                            windowBinding.getRoot(),
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            true
                    );

                    //设置文本和按钮可见性
                    windowBinding.dateText.setText(model.getDiaryDate().format(CustomDateTimeFormatter.LocalDate));
                    String lenStr;
                    if (model.getDiaryLength() == 0) {
                        lenStr = "无日记";
                        windowBinding.checkDiaryBtn.setVisibility(View.GONE);
                    } else {
                        lenStr = model.getDiaryLength() + "字符";
                        windowBinding.checkDiaryBtn.setVisibility(View.VISIBLE);
                    }
                    windowBinding.diaryLengthText.setText(lenStr);

                    //设置查看日记按钮点击监听
                    windowBinding.checkDiaryBtn.setOnClickListener(view1 -> {
                        Intent skip2DiaryRead = new Intent(this, ReadActivity.class);
                        Bundle bundle = new Bundle();

                        Long initDate = TypeConverter.fromLocalDate(model.getDiaryDate());
                        if (initDate != null) {
                            bundle.putLong(KeyStrings.INIT_DATE.v(), initDate);
                        }

                        skip2DiaryRead.putExtras(bundle);
                        startActivity(skip2DiaryRead);

                        //让浮窗消失
                        popupWindow.dismiss();
                    });

                    //设置背景以允许点击外部消失
                    popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                    popupWindow.setOutsideTouchable(true);

                    //测量并计算位置，将悬浮窗精确显示在 Chip 的正上方
                    windowBinding.getRoot().measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                    int popupHeight = windowBinding.getRoot().getMeasuredHeight();
                    int popupWidth = windowBinding.getRoot().getMeasuredWidth();

                    //xOff: 居中对齐, yOff: 放在上方
                    int xOffset = (view.getWidth() - popupWidth) / 2;
                    int yOffset = -(view.getHeight() + popupHeight) - AppearanceHelper.dpToPx(this, 5);

                    popupWindow.showAsDropDown(view, xOffset, yOffset);
                }
        );
        binding.memeryPixelRecycler.setAdapter(adapter);

        //查询数据
        LocalDate end = LocalDate.now();    //直到今天
        LocalDate start = end.plusYears(-1).plusDays(1);    //从去年的今天的第二天开始
        DiaryDb db = DiaryDb.getInstance(this);
//        disposable.add(DiaryService.getMemeryPixelData(start, end, db)
//                .observeOn(AndroidSchedulers.mainThread())
//                .subscribeOn(Schedulers.io())
//                .subscribe(
//                        modelList -> {
//                            adapter.submitList(modelList, () ->
//                                    layoutManager.scrollToPositionWithOffset(adapter.getItemCount() - 1, 0)
//                            );
//
//                            //处理装饰器以绘制月份标签
//                            if (headerDecoration != null) {
//                                binding.memeryPixelRecycler.removeItemDecoration(headerDecoration);
//                            }
//                            headerDecoration = new MonthHeaderDecoration(modelList, this);
//                            binding.memeryPixelRecycler.addItemDecoration(headerDecoration);
//                        },
//                        e -> ExceptionHelper.showExceptionDialog(this, e)
//                )
//        );
    }

    /**
     * 初始化角色统计卡片
     */
    private void initRoleStatisticsCard() {
        DiaryDb db = DiaryDb.getInstance(this);
        disposable.add(db.roleDao().getAllRoleFlowable()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        roleList -> {
                            //设置卡片可见性
                            int cardVisibility = roleList.isEmpty() ? View.GONE : View.VISIBLE;
                            binding.roleStatisticsCard.setVisibility(cardVisibility);

                            if (roleList.isEmpty()) return;

                            //获取常用角色
                            List<RoleEntity> commonRoleList = roleList.stream()
                                    .filter(role -> role.getUseCount() > 0)
                                    .sorted(Comparator.comparing(RoleEntity::getUseCount).reversed())
                                    .limit(5)
                                    .collect(Collectors.toList());
                            int commonRoleVisibility = commonRoleList.isEmpty() ? View.GONE : View.VISIBLE;
                            binding.commonRoleTitle.setVisibility(commonRoleVisibility);
                            binding.commonRoleChipGroup.setVisibility(commonRoleVisibility);

                            //将常用角色添加到 ChipGroup 中
                            binding.commonRoleChipGroup.removeAllViews();
                            for (RoleEntity role : commonRoleList) {
                                Chip chip = new Chip(this);
                                chip.setClickable(false);
                                chip.setText(String.format(
                                        Locale.getDefault(),
                                        "%s ×%d",
                                        role.generateDisplayName(),
                                        role.getUseCount()
                                ));

                                binding.commonRoleChipGroup.addView(chip);
                            }

                            //获取角色关系数据
                            Map<Integer, Long> roleRelationshipMap = roleList.stream()
                                    .collect(Collectors.groupingBy(
                                            RoleEntity::getRelationship,
                                            LinkedHashMap::new,
                                            Collectors.counting()
                                    ));

                            //显示角色关系数据
                            RoleRelationship[] relationships = RoleRelationship.values();
                            binding.roleRelationshipGroup.removeAllViews();
                            for (Map.Entry<Integer, Long> entry : roleRelationshipMap.entrySet()) {
                                String relationship = relationships[entry.getKey()].getTitle();
                                long count = entry.getValue();

                                Chip chip = new Chip(this);
                                chip.setClickable(false);
                                chip.setText(String.format(
                                        Locale.getDefault(),
                                        "%s ×%d",
                                        relationship,
                                        count
                                ));

                                binding.roleRelationshipGroup.addView(chip);
                            }
                        },
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );
    }

    /**
     * 初始化情绪标签统计数据
     */
    private void initEmotionStatisticsCard() {
        DiaryDb db = DiaryDb.getInstance(this);
        disposable.add(Flowable.combineLatest(
                                db.emotionTagDao().getUsedEmotionTagFlowable(),
                                db.emotionTagDao().getParagraphEmotionTagStatisticsFlowable(),
                                EmotionTagStatistics::new
                        )
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribeOn(Schedulers.io())
                        .subscribe(
                                statistics -> {
                                    List<UsedEmotionTagUnionModel> usedModelList = statistics.getTagUseCountModelList();
                                    if (usedModelList.isEmpty()) {
                                        binding.emotionStatisticsCard.setVisibility(View.GONE);
                                        return;
                                    }

                                    //添加使用的标签到 ChipGroup
                                    List<UsedEmotionTagUnionModel> commonEmotionTagList = usedModelList.stream()
                                            .limit(5)
                                            .sorted(Comparator.comparing(UsedEmotionTagUnionModel::getUseCount).reversed())
                                            .collect(Collectors.toList());
                                    binding.commonEmotionChipGroup.removeAllViews();
                                    for (UsedEmotionTagUnionModel model : commonEmotionTagList) {
                                        Chip chip = new Chip(this);
                                        chip.setClickable(false);
                                        chip.setText(String.format(
                                                Locale.getDefault(),
                                                "%s ×%d",
                                                model.getEmotionTag().getName(),
                                                model.getUseCount()
                                        ));

                                        binding.commonEmotionChipGroup.addView(chip);
                                    }

                                    //获取不同种类标签的数量
                                    Map<Integer, List<UsedEmotionTagUnionModel>> typeMap = usedModelList.stream()
                                            .collect(Collectors.groupingBy(
                                                    model -> model.getEmotionTag().getType(),
                                                    LinkedHashMap::new,
                                                    Collectors.toList()
                                            ));

                                    //将种类计数数据添加到 ChipGroup 中
                                    EmotionType[] types = EmotionType.values();
                                    binding.emotionTypeChipGroup.removeAllViews();
                                    for (Map.Entry<Integer, List<UsedEmotionTagUnionModel>> entry : typeMap.entrySet()) {
                                        String typeTitle = types[entry.getKey()].getTitle();
                                        int typeCount = entry.getValue().stream()
                                                .map(UsedEmotionTagUnionModel::getUseCount)
                                                .reduce(0, Integer::sum);

                                        Chip chip = new Chip(this);
                                        chip.setClickable(false);
                                        chip.setText(String.format(
                                                Locale.getDefault(),
                                                "%s ×%d",
                                                typeTitle,
                                                typeCount
                                        ));

                                        binding.emotionTypeChipGroup.addView(chip);

                                        //标签数量文本
                                        ParagraphEmotionTagStatistics peStatistics = statistics.getParagraphEmotionTagStatistics();
                                        if (peStatistics.getMaxTagCountInOneParagraph() > 0) {
                                            String emotionStatistics = String.format(
                                                    Locale.getDefault(),
                                                    "在使用情绪标签标记的段落中，平均每个段落使用`%.1f`个标签，情绪标签最多的段落一次性使用了`%d`个标签。  \n段落的平均情绪等级之和为`%.1f`，最高情绪等级之和为`%d`，一共有`%d`条段落的情绪等级之和超过平均值。",
                                                    peStatistics.getAvgTagCountInOneParagraph(),
                                                    peStatistics.getMaxTagCountInOneParagraph(),
                                                    peStatistics.getAvgEmotionDegreeInOneParagraph(),
                                                    peStatistics.getMaxEmotionDegreeInOneParagraph(),
                                                    peStatistics.getStrongEmotionDegreeParagraphCount()
                                            );
                                            Markwon markwon = Markwon.create(this);
                                            markwon.setMarkdown(binding.emotionTagStatisticText, emotionStatistics);
                                        } else {
                                            binding.emotionTagStatisticText.setText("您还未使用情绪标签。");
                                        }
                                    }
                                },
                                e -> ExceptionHelper.showExceptionDialog(this, e)
                        )
        );
    }

    /**
     * 初始化段落统计卡片
     */
    private void initParagraphStatisticsCard() {
        DiaryDb db = DiaryDb.getInstance(this);
        disposable.add(db.paragraphDao().getParagraphStatisticsFlowable()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                        statistic -> {
                            //字数
                            Function<Integer, String> charCountFun = count ->
                                    String.format(Locale.getDefault(), "%d字", count);
                            binding.maxParagraphLengthText.setText(charCountFun.apply(statistic.getMaxLength()));
                            binding.minParagraphLengthText.setText(charCountFun.apply(statistic.getMinLength()));
                            binding.avgParagraphLengthText.setText(charCountFun.apply(statistic.getAvgLength()));

                            //段落时间统计
                            if (statistic.getTotalCount() > 0) {
                                Markwon markwon = Markwon.create(this);
                                markwon.setMarkdown(binding.paragraphTimeStatisticsText, getParagraphTimeStatistic(statistic));
                            } else {
                                binding.paragraphTimeStatisticsText.setText("截至目前还没有写任何日记……");
                            }
                        },
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );
    }

    /**
     * 获取段落时间总结
     *
     * @param statistic 段落总结数据
     * @return 段落时间总结字符串
     */
    @NonNull
    private static String getParagraphTimeStatistic(@NonNull ParagraphStatistics statistic) {
        String start = String.format(
                Locale.getDefault(),
                "在共计`%d`条段落中",
                statistic.getTotalCount()
        );
        StringBuilder builder = new StringBuilder(start);

        if (statistic.getWeeHoursCount() > 0) {
            builder.append("，  \n有`").append(statistic.getWeeHoursCount()).append("`条段落在**凌晨**编写");
        }
        if (statistic.getForenoonCount() > 0) {
            builder.append("，  \n有`").append(statistic.getForenoonCount()).append("`条段落在**上午**编写");
        }
        if (statistic.getNoonCount() > 0) {
            builder.append("，  \n有`").append(statistic.getNoonCount()).append("`条段落在**中午**编写");
        }
        if (statistic.getAfternoonCount() > 0) {
            builder.append("，  \n有`").append(statistic.getAfternoonCount()).append("`条段落在**下午**编写");
        }
        if (statistic.getNightCount() > 0) {
            builder.append("，  \n有`").append(statistic.getNightCount()).append("`条段落在**晚上**编写");
        }
        if (statistic.getMidnightCount() > 0) {
            builder.append("，  \n有`").append(statistic.getMidnightCount()).append("`条段落在**半夜**编写");
        }
        if (statistic.getTimeUnknownCount() > 0) {
            builder.append("，  \n还有`").append(statistic.getTimeUnknownCount()).append("`条段落的编写时间**未知**");
        }
        builder.append("。");
        return builder.toString();
    }
}