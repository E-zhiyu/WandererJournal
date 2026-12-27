package com.wanderer.journal.ui.pages.emotion;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.wanderer.journal.R;
import com.wanderer.journal.auxiliary.enums.types.EmotionType;
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings;
import com.wanderer.journal.data.save.db.DiaryDb;
import com.wanderer.journal.data.save.db.daos.EmotionTagDao;
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity;
import com.wanderer.journal.databinding.ActivityEmotionTagInputBinding;
import com.wanderer.journal.helpers.ExceptionHelper;
import com.wanderer.journal.helpers.ImmHelper;
import com.wanderer.journal.helpers.appearance.AppearanceHelper;
import com.wanderer.journal.ui.others.adapters.NoFilteringArrayAdapter;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

// TODO:迁移情绪标签相关界面
public class EmotionTagInputActivity extends AppCompatActivity {
    private ActivityEmotionTagInputBinding binding;         //绑定的XML布局
    private final CompositeDisposable disposable = new CompositeDisposable();   //任务订阅列表
    private EmotionType emotionType = EmotionType.NEUTRAL;  //情绪种类

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEmotionTagInputBinding.inflate(getLayoutInflater());

        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);

            binding.linearLayout.setPadding(
                    AppearanceHelper.dpToPx(this, 10),
                    AppearanceHelper.dpToPx(this, 10),
                    AppearanceHelper.dpToPx(this, 10),
                    imeInsets.bottom + AppearanceHelper.dpToPx(this, 10)
            );

            return insets;
        });

        initViews();
        observeLiveData();

        //加载初始数据
        Bundle initBundle = getIntent().getExtras();
        if (initBundle != null) {
            EmotionTagInputViewModel inputViewModel = new ViewModelProvider(this).get(EmotionTagInputViewModel.class);
            if (inputViewModel.getEmotionTag() == null) {
                DiaryDb db = DiaryDb.getInstance(this);
                long emotionId = initBundle.getLong(KeyStrings.EMOTION_TAG_ID.v());
                disposable.add(db.emotionTagDao().getEmotionTagOptionalSingleById(emotionId)
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribeOn(Schedulers.io())
                        .subscribe(
                                optional -> {
                                    if (optional.isEmpty()) return;

                                    EmotionTagEntity emotionTag = optional.get();
                                    inputViewModel.setEmotionTag(emotionTag);
                                },
                                e -> ExceptionHelper.showExceptionDialog(this, e)
                        )
                );
            }
        }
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
        //初始化部分视图的内容
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        if (getIntent().getExtras() != null) {
            binding.toolbar.setTitle(R.string.modify_emotion_tag);
        } else {
            binding.toolbar.setTitle(R.string.add_emotion_tag);
        }

        //名称
        binding.nameInput.setOnFocusChangeListener((view, b) -> {
            if (b) {
                binding.nameLayout.setError(null);
            } else {
                String input = String.valueOf(binding.nameInput.getText());
                if (input.isEmpty()) {
                    binding.nameLayout.setError("名称不能为空");
                }
            }
        });
        ImmHelper.showImm(binding.nameInput);   //弹出输入法

        //情绪类型
        List<String> typeTitleList = Arrays.stream(EmotionType.values())
                .map(EmotionType::getTitle)
                .collect(Collectors.toList());
        NoFilteringArrayAdapter<String> typeAdapter = new NoFilteringArrayAdapter<>(this, typeTitleList);
        binding.typeInput.setAdapter(typeAdapter);
        binding.typeInput.setText(emotionType.getTitle());
        binding.typeInput.setOnItemClickListener(
                (adapterView, view, i, l) ->
                        emotionType = EmotionType.values()[i]
        );

        //确认按钮
        binding.confirmButton.setOnClickListener(view -> {
            String err = verifyInput();
            if (err != null) {
                Toast.makeText(this, err, Toast.LENGTH_SHORT).show();
                return;
            }

            onConfirm();
        });
    }

    /**
     * 观察 ViewModel 中的 LiveData
     */
    private void observeLiveData() {
        //输入框数据
        EmotionTagInputViewModel inputViewModel = new ViewModelProvider(this).get(EmotionTagInputViewModel.class);
        inputViewModel.getEmotionTagLiveData().observe(this, emotionTag -> {
            binding.nameInput.setText(emotionTag.getName());    //名称
            binding.descriptionInput.setText(emotionTag.getDescription());  //描述
            int typeOrdinal = emotionTag.getType();
            emotionType = EmotionType.values()[typeOrdinal];
            binding.typeInput.setText(emotionType.getTitle());  //种类
        });
    }

    /**
     * 校验输入的内容
     *
     * @return 错误提示，无错误则返回 null
     */
    @Nullable
    private String verifyInput() {
        String err = null;

        if (String.valueOf(binding.nameInput.getText()).isEmpty()) {
            err = "名称不能为空";
            binding.nameLayout.setError(err);
        }

        return err;
    }

    /**
     * 确认按钮回调
     */
    private void onConfirm() {
        //获取输入内容
        String name = String.valueOf(binding.nameInput.getText()).trim();
        String description = String.valueOf(binding.descriptionInput.getText()).trim();

        //保存到数据库
        EmotionTagDao dao = DiaryDb.getInstance(this).emotionTagDao();
        EmotionTagInputViewModel inputViewModel = new ViewModelProvider(this).get(EmotionTagInputViewModel.class);
        if (inputViewModel.getEmotionTag() != null) {
            EmotionTagEntity emotionTag = new EmotionTagEntity(inputViewModel.getEmotionTag().getEmotionId(), name, description, emotionType.ordinal());
            disposable.add(dao.updateEmotionTagCompletable(emotionTag)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribeOn(Schedulers.io())
                    .subscribe(
                            () -> {
                                Toast.makeText(this, "情绪标签修改成功", Toast.LENGTH_SHORT).show();
                                finish();
                            },
                            e -> ExceptionHelper.showExceptionDialog(this, e)
                    )
            );
        } else {
            EmotionTagEntity emotionTag = new EmotionTagEntity(0, name, description, emotionType.ordinal());
            disposable.add(dao.insertEmotionTagCompletable(emotionTag)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribeOn(Schedulers.io())
                    .subscribe(
                            () -> {
                                Toast.makeText(this, "成功添加情绪标签", Toast.LENGTH_SHORT).show();
                                finish();
                            },
                            e -> ExceptionHelper.showExceptionDialog(this, e)
                    )
            );
        }
    }
}