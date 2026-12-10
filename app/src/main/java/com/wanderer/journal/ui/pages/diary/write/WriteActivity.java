package com.wanderer.journal.ui.pages.diary.write;

import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.ActivityOptionsCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.util.Pair;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsAnimationCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.ViewModelProvider;
import androidx.paging.LoadState;
import androidx.recyclerview.selection.SelectionPredicates;
import androidx.recyclerview.selection.SelectionTracker;
import androidx.recyclerview.selection.StorageStrategy;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.hjq.permissions.XXPermissions;
import com.hjq.permissions.permission.PermissionLists;
import com.hjq.permissions.permission.base.IPermission;
import com.wanderer.journal.R;
import com.wanderer.journal.WandererJournal;
import com.wanderer.journal.auxiliary.classes.InfoShower;
import com.wanderer.journal.auxiliary.classes.text.RoleRefTextRule;
import com.wanderer.journal.auxiliary.enums.DirectoryPaths;
import com.wanderer.journal.auxiliary.enums.bottom_options.MediaAddOption;
import com.wanderer.journal.auxiliary.enums.text.RichTextRegex;
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType;
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings;
import com.wanderer.journal.auxiliary.enums.unique.LogTags;
import com.wanderer.journal.auxiliary.enums.unique.TagStrings;
import com.wanderer.journal.auxiliary.enums.unique.TransitionName;
import com.wanderer.journal.data.save.db.DiaryDb;
import com.wanderer.journal.data.save.db.TypeConverter;
import com.wanderer.journal.data.save.db.daos.ParagraphDao;
import com.wanderer.journal.data.save.db.entities.LocationEntity;
import com.wanderer.journal.data.save.db.entities.MediaEntity;
import com.wanderer.journal.data.save.db.entities.ParagraphEntity;
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel;
import com.wanderer.journal.data.save.db.services.DiaryService;
import com.wanderer.journal.data.save.db.services.EmotionTagService;
import com.wanderer.journal.data.save.db.services.ParagraphService;
import com.wanderer.journal.data.save.preference.DraftPreference;
import com.wanderer.journal.databinding.ActivityWriteBinding;
import com.wanderer.journal.databinding.ViewHolderSeparatorTextChipBinding;
import com.wanderer.journal.helpers.BackPressedCallbackHelper;
import com.wanderer.journal.helpers.BiometricHelper;
import com.wanderer.journal.helpers.ExceptionHelper;
import com.wanderer.journal.helpers.ImmHelper;
import com.wanderer.journal.helpers.LocationHelper;
import com.wanderer.journal.helpers.appearance.AppearanceHelper;
import com.wanderer.journal.helpers.appearance.ScrollHelper;
import com.wanderer.journal.helpers.appearance.VisibilityHelper;
import com.wanderer.journal.helpers.file.FileHelper;
import com.wanderer.journal.helpers.permission.PermissionHelper;
import com.wanderer.journal.helpers.text.ParagraphTextConverter;
import com.wanderer.journal.helpers.text.TextHelper;
import com.wanderer.journal.helpers.time.DateTimePickerHelper;
import com.wanderer.journal.ui.others.adapters.WriteMediaAdapter;
import com.wanderer.journal.ui.others.adapters.paragraph.ParagraphPagingAdapter;
import com.wanderer.journal.ui.others.bottom.EmotionTagSelectBottomSheet;
import com.wanderer.journal.ui.others.bottom.MediaAddBottomSheet;
import com.wanderer.journal.ui.others.bottom.role.RoleSelectBottomSheet;
import com.wanderer.journal.ui.others.decoration.sticky.StickyHeaderItemDecoration;
import com.wanderer.journal.ui.others.dialogs.ProgressDialogBuilder;
import com.wanderer.journal.ui.others.selections.media.MediaIdKeyProvider;
import com.wanderer.journal.ui.others.selections.media.MediaLookup;
import com.wanderer.journal.ui.others.viewmodel.EmotionTagSelectViewModel;
import com.wanderer.journal.ui.others.viewmodel.MediaAddOptionViewModel;
import com.wanderer.journal.ui.others.viewmodel.RoleSelectViewModel;
import com.wanderer.journal.ui.pages.media.FullScreenMediaActivity;
import com.wanderer.journal.ui.pages.share.SharePreviewActivity;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import kotlin.Unit;

public class WriteActivity extends AppCompatActivity {
    private ActivityWriteBinding binding;                   //绑定的XML布局
    private BackPressedCallbackHelper backHelper;           //返回逻辑管理器
    private BackPressedCallbackHelper.BackHandler selectionBackHandler; //媒体多选返回处理器
    private BackPressedCallbackHelper.BackHandler mediaBackHandler;     //媒体显示返回处理器
    private BackPressedCallbackHelper.BackHandler editBackHandler;      //内容编辑返回处理器
    @Nullable
    private Bundle initBundle = null;                       //传递初始化数据的数据包
    private final CompositeDisposable disposable = new CompositeDisposable();   //任务订阅列表
    private final AtomicInteger scrollPosition = new AtomicInteger(-1); //段落列表加载完毕后需要滚动到的位置
    private ActivityResultLauncher<PickVisualMediaRequest> albumLauncher;   //相册图片选择启动器
    private ActivityResultLauncher<Uri> takePictureLauncher;    //调用系统相机的启动器
    private WriteMediaAdapter mediaAdapter;                     //媒体文件列表适配器
    private SelectionTracker<Long> selectionTracker;        //图片列表选择追踪器
    private final Handler draftSavingHandler = new Handler(Looper.getMainLooper()); //保存草稿的执行器
    private final Runnable draftSavingRunnable = this::saveDraft;   //保存草稿的 Runnable 实例
    private boolean needCursorSkipToTail = false;           //输入框文本变化时需要让光标移动到末尾
    @Nullable
    private List<LocationListener> locationListenerList;        //位置监听器的列表

    {
        //初始化意图启动器
        initLaunchers();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWriteBinding.inflate(getLayoutInflater());

        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);

            //底部输入框卡片
            binding.contentInputLayout.setPadding(
                    AppearanceHelper.dpToPx(this, 20),
                    AppearanceHelper.dpToPx(this, 10),
                    AppearanceHelper.dpToPx(this, 10),
                    systemBars.bottom   //防止被小白条遮蔽
            );

            //失去焦点时监听键盘高度
            int imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            v.postDelayed(
                    () -> {
                        if (hasWindowFocus()) return;
                        changeEdittextHeight(imeHeight - systemBars.bottom, true);
                    },
                    10
            );

            return insets;
        });

        //设置键盘动画监听器
        ViewCompat.setWindowInsetsAnimationCallback(binding.getRoot(), new WindowInsetsAnimationCompat.Callback(
                WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP
        ) {
            @Override
            public void onPrepare(@NonNull WindowInsetsAnimationCompat animation) {
                binding.bottomLayout.clearAnimation();
                binding.emptyText.clearAnimation();
            }

            @NonNull
            @Override
            public WindowInsetsCompat onProgress(@NonNull WindowInsetsCompat insets, @NonNull List<WindowInsetsAnimationCompat> runningAnimations) {
                Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                changeEdittextHeight(imeInsets.bottom - systemBars.bottom, false);
                return insets;
            }

            @Override
            public void onEnd(@NonNull WindowInsetsAnimationCompat animation) {
                WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(binding.getRoot());
                if (insets != null) {
                    Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
                    Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    changeEdittextHeight(imeInsets.bottom - systemBars.bottom, false);
                }
            }
        });

        receiveIntent();
        initViews();
        observeLiveData();
        initOnBackPressedHandlers();

        //第一次加载界面时显示草稿恢复对话框
        if (savedInstanceState == null) {
            String draft = DraftPreference.getDraft(this);
            if (!draft.trim().isEmpty()) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("草稿恢复")
                        .setMessage("您有一篇段落草稿未发送，是否恢复该草稿？")
                        .setPositiveButton("恢复", (dialogInterface, i) -> {
                            needCursorSkipToTail = true;
                            binding.contentTextInput.setText(draft);
                            ImmHelper.showImm(binding.contentTextInput);
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        //清理位置监听器
        requestLocation(false);

        //清空草稿保存任务并直接保存一次草稿
        draftSavingHandler.removeCallbacks(draftSavingRunnable);
        saveDraft();

        disposable.dispose();

        //清空临时媒体目录
        FileHelper.clearMediaTempDir(this);
    }

    /**
     * 更改输入框的高度
     *
     * @param keyboardHeight 键盘高度
     * @param withAnimation  高度变化时是否有平移动画
     */
    private void changeEdittextHeight(int keyboardHeight, boolean withAnimation) {
        //清理旧动画
        binding.bottomLayout.clearAnimation();
        binding.emptyText.clearAnimation();

        //应用新高度
        int height = Math.max(keyboardHeight, 0);
        if (withAnimation) {
            binding.bottomLayout
                    .animate()
                    .translationY(-height)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .setDuration(250)
                    .start();
            binding.emptyText
                    .animate()
                    .translationY(-height * .4f)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .setDuration(250)
                    .start();
        } else {
            binding.bottomLayout.setTranslationY(-height);
            binding.emptyText.setTranslationY(-height * .4f);
        }

        //列表视图修改内边距
        binding.contentRecycler.setPadding(
                0,
                0,
                0,
                height + AppearanceHelper.dpToPx(WriteActivity.this, 5)
        );
    }

    /**
     * 获取由父界面传递的参数
     */
    private void receiveIntent() {
        Intent intent = getIntent();
        initBundle = intent.getExtras();
        if (initBundle == null) {
            return;
        }

        //待编辑的段落的 ID
        long modifyParagraphId = initBundle.getLong(KeyStrings.WRITE_MODIFY_PARAGRAPH_ID.v());
        ParagraphDao paragraphDao = DiaryDb.getInstance(this).paragraphDao();
        disposable.add(paragraphDao.getParagraphOptionalSingleById(modifyParagraphId)
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        paragraphOptional -> {
                            if (paragraphOptional.isEmpty()) {
                                return;
                            }

                            //启用编辑模式
                            WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                            ParagraphUnionModel model = paragraphOptional.get();
                            List<MediaEntity> mediaList = model.getMediaList();
                            viewModel.updateModifying(new Pair<>(model, mediaList));
                        }
                )
        );
    }

    /**
     * 获取段落所属的日记的日期
     *
     * @return 段落所属日记的日期
     */
    private LocalDate getParentDiaryDate() {
        if (initBundle == null) return LocalDate.now();

        long initDateTimestamp = initBundle.getLong(KeyStrings.INIT_DATE.v(), -1);
        return initDateTimestamp == -1 ? LocalDate.now() : TypeConverter.toLocalDate(initDateTimestamp);
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        //工具栏
        binding.toolbar.setNavigationOnClickListener(view -> finish());

        //日期选择按钮
        binding.dateSelectBtn.setOnClickListener(view -> DateTimePickerHelper.selectDate(
                getParentDiaryDate(),
                new Pair<>(null, LocalDate.now()),
                getSupportFragmentManager(),
                selection -> {
                    //更新段落列表内容
                    LocalDate selectedDate = DateTimePickerHelper.getLocalDateFromTimeMilli(selection);
                    WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                    viewModel.updateDate(selectedDate);

                    //更新 Bundle 中的数据
                    if (initBundle != null) {
                        initBundle.putLong(KeyStrings.INIT_DATE.v(), selection);
                    } else {
                        initBundle = new Bundle();
                        initBundle.putLong(KeyStrings.INIT_DATE.v(), selection);
                    }
                }
        ));

        //隐私段落可见性切换按钮
        binding.visibilityToggleBtn.setOnClickListener(view -> {
            WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
            if (viewModel.isNotAuthed() && !viewModel.isHiddenParagraphShown()) {
                BiometricHelper.showBiometricPrompt(this, "隐私保护", "您正试图查看受保护的段落", new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.@org.jspecify.annotations.NonNull AuthenticationResult result) {
                        viewModel.showHiddenParagraph(true);
                        Toast.makeText(WriteActivity.this, "已显示受保护的段落", Toast.LENGTH_SHORT).show();
                        viewModel.setIsAuthed(true);
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @org.jspecify.annotations.NonNull CharSequence errString) {
                        if (errorCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                            viewModel.showHiddenParagraph(true);
                            Toast.makeText(WriteActivity.this, "请设置锁屏验证方式以保护隐私段落", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(WriteActivity.this, errString, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            } else {
                boolean currentStat = viewModel.isHiddenParagraphShown();
                viewModel.showHiddenParagraph(!currentStat);

                String tip = currentStat ? "已隐藏受保护的段落" : "已显示受保护的段落";
                Toast.makeText(this, tip, Toast.LENGTH_SHORT).show();
            }
        });

        //定位按钮
        binding.locationBtn.setOnClickListener(v -> {
            LocationViewModel viewModel = new ViewModelProvider(this).get(LocationViewModel.class);
            boolean isLocationOn = viewModel.isLocationOn();

            if (isLocationOn) {
                requestLocation(false);
            } else {
                PermissionHelper.requestLocationPermission(
                        this,
                        permissionList -> {
                            StringBuilder builder = new StringBuilder();

                            if (XXPermissions.containsPermission(permissionList, PermissionLists.getAccessFineLocationPermission()) ||
                                    XXPermissions.containsPermission(permissionList, PermissionLists.getAccessCoarseLocationPermission())) {
                                builder.append("该功能需要使用定位权限，请授予定位权限以允许APP获取保存段落时所处的位置。\n");
                            }

                            return builder.toString();
                        },
                        new PermissionHelper.LocationPermissionCallback() {
                            @Override
                            public void hasFineLocation() {
                                requestLocation(true);
                            }

                            @Override
                            public void justCoarseLocation() {
                                requestLocation(true);
                            }

                            @Override
                            public void requested(List<IPermission> grantedList, List<IPermission> deniedList, @Nullable Function<List<IPermission>, String> descriptionFun) {
                                if (!grantedList.isEmpty()) {
                                    requestLocation(true);
                                } else {
                                    String message;
                                    if (descriptionFun == null) {
                                        message = "权限申请被拒绝，是否跳转至权限设置界面授予权限？";
                                    } else {
                                        message = descriptionFun.apply(deniedList);
                                    }
                                    new MaterialAlertDialogBuilder(WriteActivity.this)
                                            .setTitle("请求被拒绝")
                                            .setMessage(message)
                                            .setPositiveButton("前往设置", (dialog, which) ->
                                                    XXPermissions.startPermissionActivity(WriteActivity.this, deniedList)
                                            )
                                            .setNegativeButton("取消", null)
                                            .show();
                                }
                            }
                        }
                );
            }
        });

        //初始化RecyclerView
        initParagraphRecycler();

        //媒体添加按钮
        binding.mediaAddBtn.setOnClickListener(view -> {
            MediaAddBottomSheet bottomSheet = new MediaAddBottomSheet();
            bottomSheet.show(getSupportFragmentManager(), TagStrings.MEDIA_ADD_BOTTOM_SHEET.t());
        });

        //媒体删除按钮
        binding.mediaDeleteBtn.setOnClickListener(view -> {
                    //获取需要被删除的媒体
                    List<MediaEntity> mediaListToBeDeleted = new ArrayList<>();
                    for (long id : selectionTracker.getSelection()) {
                        MediaEntity media = mediaAdapter.getItemById(id);
                        if (media != null) {
                            mediaListToBeDeleted.add(media);
                        }
                    }

                    //退出多选
                    selectionTracker.clearSelection();

                    //更新适配器列表
                    List<MediaEntity> mediaList = new ArrayList<>(mediaAdapter.getCurrentList());
                    mediaList.removeAll(mediaListToBeDeleted);
                    mediaAdapter.submitList(mediaList);
                }
        );

        //媒体Recycler
        initMediaRecycler();

        //发送按钮
        binding.sendBtn.setOnClickListener(view -> {
            //获取输入内容
            String content = ParagraphTextConverter.flatten(binding.contentTextInput.getEditableText());
            if (content.trim().isEmpty()) {
                return;
            }

            //获取定位
            LocationViewModel locationViewModel = new ViewModelProvider(this).get(LocationViewModel.class);
            if (locationViewModel.isLocationOn() && locationViewModel.getLocation() == null) {
                Toast.makeText(this, "暂未获取到位置，请稍后重试……", Toast.LENGTH_SHORT).show();
                return;
            }

            //判断是否在编辑并且未开启位置记录
            WriteViewModel writeViewModel = new ViewModelProvider(this).get(WriteViewModel.class);
            Pair<ParagraphUnionModel, List<MediaEntity>> modifyPair = writeViewModel.getModifyingLiveData().getValue();
            if (modifyPair != null &&
                    modifyPair.first != null &&
                    modifyPair.first.getLocation() != null &&
                    !locationViewModel.isLocationOn()) {
                LocationEntity oldLocationEntity = modifyPair.first.getLocation();
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.paragraph_location)
                        .setMessage("原段落带有位置信息，且目前并未开启位置记录功能，请您选择是否保留原有的位置信息。")
                        .setPositiveButton("保留", (dialog, which) -> {
                            Location tempLocation = new Location(oldLocationEntity.getProvider());
                            tempLocation.setLatitude(oldLocationEntity.getLatitude());
                            tempLocation.setLongitude(oldLocationEntity.getLongitude());
                            // 海拔可能为空，此时不设置，避免拆箱空指针，也避免把「无海拔」写成 0
                            Double oldAltitude = oldLocationEntity.getAltitude();
                            if (oldAltitude != null) {
                                tempLocation.setAltitude(oldAltitude);
                            }
                            moveMediaFiles(content, tempLocation);
                        })
                        .setNegativeButton("移除", (dialog, which) ->
                                moveMediaFiles(content, locationViewModel.getLocation())
                        )
                        .show();
            } else {
                moveMediaFiles(
                        content,
                        locationViewModel.isLocationOn() ? locationViewModel.getLocation() : null
                );
            }
        });

        //文本输入框
        binding.contentTextInput.addTextChangedListener(new TextWatcher() {
            private boolean isChanging = false; // 防止死循环

            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {
                if (isChanging) return;

                //处理草稿保存任务
                final int DRAFT_SAVING_DELAY = 3000;    //3s没有修改文本则保存草稿
                draftSavingHandler.removeCallbacks(draftSavingRunnable);
                draftSavingHandler.postDelayed(draftSavingRunnable, DRAFT_SAVING_DELAY);

                //当输入“@”时弹出角色选择对话框
                if (i2 == 1 && charSequence.charAt(i) == '@') {
                    RoleSelectBottomSheet bottomSheet = new RoleSelectBottomSheet();
                    bottomSheet.show(getSupportFragmentManager(), TagStrings.ROLE_SELECT_BOTTOM_SHEET.t());
                } else if (i2 >= RichTextRegex.getShortestPatternLength()) {    //只有新增的文本大于最短正则表达式长度才富文本化
                    //计算光标与文本末尾的距离
                    Editable editable = binding.contentTextInput.getEditableText();
                    int currentSelect = binding.contentTextInput.getSelectionStart();
                    int toTail = editable.length() - currentSelect;

                    //开始富文本化
                    isChanging = true;
                    CharSequence richText = TextHelper.hierarchicFromEditable(
                            WriteActivity.this,
                            editable,
                            new RoleRefTextRule() {
                                @Override
                                public void onClick(String clickData) {
                                }
                            }
                    );
                    binding.contentTextInput.setText(richText);
                    isChanging = false;

                    //重定位光标位置
                    int finalSelection = binding.contentTextInput.getEditableText().length() - toTail;
                    if (finalSelection < 0) finalSelection = 0;
                    else if (finalSelection > binding.contentTextInput.getEditableText().length())
                        finalSelection = binding.contentTextInput.getEditableText().length();
                    binding.contentTextInput.setSelection(finalSelection);
                }

                //需要时光标滚动到末尾
                if (needCursorSkipToTail) {
                    needCursorSkipToTail = false;
                    binding.contentTextInput.setSelection(binding.contentTextInput.getEditableText().length());
                }
            }
        });

        //内容编辑关闭按钮
        binding.modifyCloseBtn.setOnClickListener(view -> {
            WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
            viewModel.updateModifying(null);
        });
    }

    /**
     * 观察 ViewModel 的 LiveData
     */
    private void observeLiveData() {
        //段落编辑状态
        WriteViewModel writeViewModel = new ViewModelProvider(this).get(WriteViewModel.class);
        writeViewModel.getModifyingLiveData().observe(this, pair -> {
            if (pair != null) {
                setEditMode(pair.first.getParagraph(), pair.second);
            } else {
                setEditMode(null, null);
            }
        });

        //角色选择情况
        RoleSelectViewModel roleSelectViewModel = new ViewModelProvider(this).get(RoleSelectViewModel.class);
        roleSelectViewModel.getSelectedRoleEvent().observe(this, role -> {
            String roleName = role.getName();
            String roleDisplayName = role.getDisplayName();
            long roleId = role.getRoleId();

            //生成包装好的富文本标签块
            String display = "@" + (roleDisplayName.isEmpty() ? roleName : roleDisplayName);
            String value = String.valueOf(roleId);
            SpannableString roleTag = TextHelper.createTextTag(
                    WriteActivity.this,
                    null,
                    display,
                    KeyStrings.ROLE_ID.v(),
                    value
            );

            //把刚才打出"@"替换成高亮的标签块
            Editable editable = binding.contentTextInput.getText();
            int selectionStart = binding.contentTextInput.getSelectionStart();
            if (editable != null) {
                editable.replace(selectionStart - 1, selectionStart, roleTag);
            }

            //让光标跳到这个标签块的后面
            binding.contentTextInput.setSelection(selectionStart - 1 + roleTag.length());
        });

        //媒体添加选项
        MediaAddOptionViewModel mediaAddOptionViewModel = new ViewModelProvider(this).get(MediaAddOptionViewModel.class);
        mediaAddOptionViewModel.getClickEvent().observe(this, integer -> {
            MediaAddOption option = MediaAddOption.values()[integer];

            if (option == MediaAddOption.TAKE_PICTURE) {
                PermissionHelper.requestPermission(
                        this,
                        permissionList -> {
                            StringBuilder builder = new StringBuilder();
                            if (XXPermissions.containsPermission(permissionList, PermissionLists.getCameraPermission())) {
                                builder.append("请授予相机权限以用于拍摄图片。");
                            }
                            return builder.toString();
                        },
                        new PermissionHelper.PermissionCallback() {
                            @Override
                            public void allGranted(List<IPermission> permissionList) {
                                launchSystemCamera();
                            }

                            @Override
                            public void requested(List<IPermission> grantedList, List<IPermission> deniedList, @Nullable Function<List<IPermission>, String> descriptionFun) {
                                boolean noDenied = deniedList.isEmpty();
                                boolean noGranted = grantedList.isEmpty();
                                if (noDenied && !noGranted) {
                                    launchSystemCamera();
                                } else {
                                    String message;
                                    if (descriptionFun == null) {
                                        message = noGranted ? "权限申请被拒绝，是否跳转至权限设置界面授予权限？" :
                                                "有权限没有授予，是否跳转至权限设置界面授予权限？";
                                    } else {
                                        message = descriptionFun.apply(deniedList);
                                    }
                                    new MaterialAlertDialogBuilder(WriteActivity.this)
                                            .setTitle("请求被拒绝")
                                            .setMessage(message)
                                            .setPositiveButton("前往设置", (dialog, which) ->
                                                    XXPermissions.startPermissionActivity(WriteActivity.this, deniedList)
                                            )
                                            .setNegativeButton("取消", null)
                                            .show();
                                }
                            }
                        },
                        PermissionLists.getCameraPermission()
                );
            } else if (option == MediaAddOption.OPEN_ALBUM) {
                albumLauncher.launch(
                        new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build()
                );
            }
        });

        //情绪标签选择状态
        EmotionTagSelectViewModel emotionTagSelectViewModel = new ViewModelProvider(this).get(EmotionTagSelectViewModel.class);
        emotionTagSelectViewModel.getEmotionTagSelectLiveData().observe(this, emotionTagSelectMap -> {
            Long paragraphId = emotionTagSelectViewModel.getParagraphId();
            if (paragraphId == null) return;

            DiaryDb db = DiaryDb.getInstance(this);
            disposable.add(EmotionTagService.updateEmotionTagRef(emotionTagSelectMap, paragraphId, db)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribeOn(Schedulers.io())
                    .subscribe(
                            () -> {
                                String log = String.format(
                                        Locale.getDefault(),
                                        "段落：%d\n情绪标签更新成功",
                                        paragraphId
                                );
                                Log.i(LogTags.WRITE_ACTIVITY.n(), log);
                            },
                            e -> {
                                String log = String.format(
                                        Locale.getDefault(),
                                        "段落：%d\n情绪标签更新出错",
                                        paragraphId
                                );
                                Log.e(LogTags.WRITE_ACTIVITY.n(), log);
                            }
                    )
            );
        });

        //位置记录开关
        LocationViewModel locationViewModel = new ViewModelProvider(this).get(LocationViewModel.class);
        locationViewModel.getIsLocationOnLiveData().observe(this, isLocationOn ->
                binding.locationBtn.setImageResource(isLocationOn ? R.drawable.outline_location_on_24 : R.drawable.outline_location_off_24)
        );

        //隐藏段落可见性开关
        writeViewModel.getShowHiddenParagraphLiveData().observe(this, isShown -> {
            if (isShown) {
                binding.visibilityToggleBtn.setImageResource(R.drawable.outline_visibility_24);
            } else {
                binding.visibilityToggleBtn.setImageResource(R.drawable.outline_visibility_off_24);
            }
        });
    }

    /**
     * 初始化 RecyclerView
     */
    private void initParagraphRecycler() {
        //设置适配器
        WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
        ParagraphPagingAdapter adapter = new ParagraphPagingAdapter(
                viewModel.contentDisplayIdSet,
                this::showParagraphModifyMenu,
                (position, mediaView, mediaList) -> {
                    String[] uriStrArray = mediaList.stream()
                            .map(MediaEntity::getFileUri)
                            .map(Uri::toString)
                            .toArray(String[]::new);

                    //实例化 Intent 并放入数据
                    Intent skip2FullScreen = new Intent(this, FullScreenMediaActivity.class);
                    Bundle bundle = new Bundle();
                    bundle.putStringArray(KeyStrings.FILE_URIS.v(), uriStrArray);
                    bundle.putInt(KeyStrings.VIEW_HOLDER_POSITION.v(), position);
                    skip2FullScreen.putExtras(bundle);

                    ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                            this,
                            mediaView,
                            TransitionName.FULLSCREEN_MEDIA.getS()
                    );

                    startActivity(skip2FullScreen, options.toBundle());
                },
                (roleId, view) -> InfoShower.showRole(this, disposable, roleId)
        );

        //添加粘性头部适配器
        StickyHeaderItemDecoration<ViewHolderSeparatorTextChipBinding> decoration = new StickyHeaderItemDecoration<>(
                adapter,
                ViewHolderSeparatorTextChipBinding::inflate,
                (binding, data) -> binding.separatorText.setText(data)
        );
        binding.contentRecycler.addItemDecoration(decoration);

        //适配器添加加载状态监听器
        adapter.addLoadStateListener(loadStates -> {
            boolean isNotLoading = loadStates.getRefresh() instanceof LoadState.NotLoading;
            boolean endOfPaginationReached = loadStates.getAppend().getEndOfPaginationReached();

            //滚动到底部
            if (isNotLoading && scrollPosition.get() != -1) {
                //折叠标题栏
                binding.appBarLayout.setExpanded(false);

                int itemCount = adapter.getItemCount();
                if (itemCount > 0) {
                    if (binding.contentRecycler.getLayoutManager() != null) {
                        ScrollHelper.scrollPagingRecycler(
                                binding.contentRecycler,
                                (LinearLayoutManager) binding.contentRecycler.getLayoutManager(),
                                adapter,
                                scrollPosition.get(),
                                63,
                                10,
                                new ScrollHelper.PagingRecyclerScrollListener() {
                                    @Override
                                    public void onSucceed(int successPosition) {
                                        scrollPosition.set(-1);
                                    }

                                    @Override
                                    public void onRetry(int failCount) {
                                    }

                                    @Override
                                    public void onFailed() {
                                        scrollPosition.set(-1);
                                    }
                                }
                        );
                    }
                }
            }

            if (isNotLoading && endOfPaginationReached) {
                if (adapter.getItemCount() == 0) {
                    binding.emptyText.setVisibility(View.VISIBLE);
                } else {
                    binding.emptyText.setVisibility(View.GONE);
                }
            } else {
                binding.emptyText.setVisibility(View.GONE);
            }
            return Unit.INSTANCE;
        });
        binding.contentRecycler.setAdapter(adapter);

        //监听数据库的响应
        DiaryDb db = DiaryDb.getInstance(this);
        LocalDate diaryDate = getParentDiaryDate();
        viewModel.updateDate(diaryDate);
        disposable.add(viewModel.getPagingDataFlow(db)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(pagingData ->
                                adapter.submitData(getLifecycle(), pagingData),
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );
    }

    /**
     * 初始化媒体文件列表
     */
    private void initMediaRecycler() {
        //实例化媒体适配器并分配给 RecyclerView
        mediaAdapter = new WriteMediaAdapter(
                this,
                (position, mediaView, mediaList) -> {
                    //生成 Uri 数组
                    String[] uriStrArray = mediaList.stream()
                            .map(MediaEntity::getFileUri)
                            .map(Uri::toString)
                            .toArray(String[]::new);

                    //生成数据包
                    Bundle bundle = new Bundle();
                    bundle.putStringArray(KeyStrings.FILE_URIS.v(), uriStrArray);
                    bundle.putInt(KeyStrings.VIEW_HOLDER_POSITION.v(), position);

                    //生成动画效果
                    ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                            this,
                            mediaView,
                            TransitionName.FULLSCREEN_MEDIA.getS()
                    );

                    //跳转界面
                    Intent intent = new Intent(this, FullScreenMediaActivity.class);
                    intent.putExtras(bundle);
                    startActivity(intent, options.toBundle());
                }
        );
        binding.mediaRecycler.setAdapter(mediaAdapter);

        //构建选择追踪器
        selectionTracker = new SelectionTracker.Builder<>(
                TagStrings.MEDIA_SELECTION.t(),
                binding.mediaRecycler,
                new MediaIdKeyProvider(mediaAdapter),
                new MediaLookup(binding.mediaRecycler),
                StorageStrategy.createLongStorage()
        ).withSelectionPredicate(
                SelectionPredicates.createSelectAnything() // 允许多选
        ).build();
        mediaAdapter.setSelectionTracker(selectionTracker);

        //追踪选择状态
        selectionTracker.addObserver(new SelectionTracker.SelectionObserver<>() {
            @Override
            public void onSelectionChanged() {
                super.onSelectionChanged();
                if (selectionTracker.hasSelection()) {
                    new Handler(Looper.getMainLooper()).post(   //必须主线程更新 UI
                            () -> setSelectMode(true)
                    );

                    int size = selectionTracker.getSelection().size();
                    Log.d(LogTags.WRITE_ACTIVITY.n(), "已选择：" + size);
                } else {
                    new Handler(Looper.getMainLooper()).post(   //必须主线程更新 UI
                            () -> setSelectMode(false)
                    );
                    Log.d(LogTags.WRITE_ACTIVITY.n(), "选择已清除");
                }
            }
        });
    }

    /**
     * 初始化启动器
     */
    private void initLaunchers() {
        //从相册选择图片启动器
        albumLauncher = registerForActivityResult(
                new ActivityResultContracts.PickMultipleVisualMedia(),
                this::onAlbumPictureUrisReceived
        );

        //系统相机拍照启动器
        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                result -> {
                    if (result) {
                        MediaAddOptionViewModel viewModel = new ViewModelProvider(this)
                                .get(MediaAddOptionViewModel.class);
                        onCameraPictureUriReceived(viewModel.getCameraFileUri());
                    } else {
                        Toast.makeText(this, "拍照已取消", Toast.LENGTH_SHORT).show();

                        //删除刚刚创建的照片文件
                        MediaAddOptionViewModel viewModel = new ViewModelProvider(this).get(MediaAddOptionViewModel.class);
                        FileHelper.deleteFile(viewModel.getCameraFileUri(), this);
                    }
                }
        );
    }

    /**
     * 初始化返回拦截逻辑
     */
    private void initOnBackPressedHandlers() {
        OnBackPressedCallback backPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                backHelper.dispatchBackPressed();
            }
        };
        backHelper = new BackPressedCallbackHelper(backPressedCallback);
        getOnBackPressedDispatcher().addCallback(backPressedCallback);

        //媒体多选处理器
        selectionBackHandler = new BackPressedCallbackHelper.BackHandler() {
            @Override
            public boolean handleBack() {
                selectionTracker.clearSelection();

                backHelper.unregisterHandler(this);
                return true;
            }

            @Override
            public int getPriority() {
                return 3;
            }
        };

        //媒体显示处理器
        mediaBackHandler = new BackPressedCallbackHelper.BackHandler() {
            @Override
            public boolean handleBack() {
                new MaterialAlertDialogBuilder(WriteActivity.this)
                        .setTitle("清除媒体")
                        .setMessage("确认要舍弃所有未保存的媒体文件吗？")
                        .setPositiveButton("确认", (dialogInterface, i) -> {
                            selectionTracker.clearSelection();          //清除选择
                            mediaAdapter.submitList(new ArrayList<>()); //清空适配器中的 UI
                            setMediaRecyclerVisible(false);          //隐藏图片列表

                            backHelper.unregisterHandler(this);
                        })
                        .setNegativeButton("取消", null)
                        .show();

                return true;
            }

            @Override
            public int getPriority() {
                return 1;
            }
        };

        //内容编辑模式处理器
        editBackHandler = new BackPressedCallbackHelper.BackHandler() {
            @Override
            public boolean handleBack() {
                WriteViewModel viewModel = new ViewModelProvider(WriteActivity.this).get(WriteViewModel.class);
                viewModel.updateModifying(null);
                backHelper.unregisterHandler(this);

                //一并清除媒体列表
                selectionTracker.clearSelection();          //清除选择
                mediaAdapter.submitList(new ArrayList<>()); //清空适配器中的 UI
                setMediaRecyclerVisible(false);          //隐藏图片列表
                backHelper.unregisterHandler(mediaBackHandler);

                return true;
            }

            @Override
            public int getPriority() {
                return 2;
            }
        };
    }

    /**
     * 启动系统相机进行拍照
     */
    private void launchSystemCamera() {
        try {
            //在缓存目录下创建一个临时文件
            File photoFile = File.createTempFile(
                    "IMG_",
                    ".jpg",
                    DirectoryPaths.MEDIA_TEMP.getDir(this)
            );
            MediaAddOptionViewModel viewModel = new ViewModelProvider(this).get(MediaAddOptionViewModel.class);
            viewModel.setCameraFileUri(Uri.fromFile(photoFile));    //保存 File 类型的 Uri

            //通过 FileProvider 获取 Content URI
            Uri contentUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );

            //启动相机
            WandererJournal.lockLifecycleObserver(true);
            takePictureLauncher.launch(contentUri);
        } catch (IOException e) {
            Toast.makeText(this, "无法创建相片文件", Toast.LENGTH_SHORT).show();
        } catch (SecurityException e) {
            Toast.makeText(this, "请授予相机权限后再拍照", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 相机拍照成功的回调
     *
     * @param tempPictureUri 系统相机拍照后的临时图片 Uri
     */
    private void onCameraPictureUriReceived(Uri tempPictureUri) {
        //获取现有的列表
        List<MediaEntity> mediaList = new ArrayList<>(mediaAdapter.getCurrentList());

        //展开图片列表视图
        setMediaRecyclerVisible(true);

        //更新列表
        WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
        long paragraphId = viewModel.getModifyingParagraphId();
        mediaList.add(new MediaEntity(0, tempPictureUri, paragraphId));
        mediaAdapter.submitList(mediaList);
    }

    /**
     * 相册图片的 Uri 接收回调
     *
     * @param uriList 用户选择的相册图片 Uri
     */
    private void onAlbumPictureUrisReceived(@NonNull List<Uri> uriList) {
        //判断是否为空
        if (uriList.isEmpty()) {
            Toast.makeText(this, "未选择媒体文件", Toast.LENGTH_SHORT).show();
            return;
        }

        //显示进度条对话框
        ProgressDialogBuilder builder = new ProgressDialogBuilder(this, "正在复制媒体文件");
        AlertDialog progressDialog = builder
                .setTitle("导入媒体")
                .setNegativeButton("取消", (dialogInterface, i) -> {
                    Toast.makeText(this, "已取消媒体导入", Toast.LENGTH_SHORT).show();
                    disposable.clear();
                })
                .show();

        //创建复制任务
        List<MediaEntity> mediaList = new ArrayList<>(mediaAdapter.getCurrentList());
        Observable<Integer> task = Observable.create(emitter -> {
            File mediaDir = DirectoryPaths.MEDIA_TEMP.getDir(this);
            byte[] sharedBuffer = new byte[1024 * 32];  //共享32KB缓存

            //复制文件并保存引用
            for (Uri uri : uriList) {
                File resultFile = null;
                try {
                    resultFile = FileHelper.copyFile(this, uri, mediaDir, sharedBuffer);
                } catch (IOException e) {
                    emitter.onError(e);
                }
                if (resultFile == null) {
                    continue;
                }

                //保存到列表中
                WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                long paragraphId = viewModel.getModifyingParagraphId();
                Uri successfulUri = Uri.fromFile(resultFile);
                MediaEntity media = new MediaEntity(0, successfulUri, paragraphId);
                mediaList.add(media);

                //更新进度
                emitter.onNext(mediaList.size());
            }

            //完成任务
            emitter.onComplete();
        });

        //执行复制操作
        disposable.add(task
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        progress -> {
                            builder.setIndeterminate(false);
                            builder.updateProgress(progress, uriList.size(), "正在导入媒体……");
                        },
                        e -> {
                            ExceptionHelper.showExceptionDialog(this, e);
                            progressDialog.dismiss();
                        },
                        () -> {
                            //媒体文件显示在列表中
                            mediaAdapter.submitList(mediaList);
                            setMediaRecyclerVisible(true);   //展开媒体列表

                            progressDialog.dismiss();
                            Toast.makeText(this, "已导入" + mediaList.size() + "个媒体文件", Toast.LENGTH_SHORT).show();
                        }
                )
        );
    }

    /**
     * 移动媒体文件到永久目录
     *
     * @param content  段落内容文本（扁平化后）
     * @param location 段落位置信息
     */
    private void moveMediaFiles(String content, @Nullable Location location) {
        //显示进度条对话框
        ProgressDialogBuilder dialogBuilder = new ProgressDialogBuilder(this, "正在移动媒体文件……");
        AlertDialog dialog = dialogBuilder
                .setTitle("保存媒体文件")
                .setNegativeButton("取消", (dialogInterface, i) -> {
                    disposable.clear();
                    Toast.makeText(this, "已取消媒体文件保存", Toast.LENGTH_SHORT).show();
                })
                .create();

        //如果有新媒体，则显示对话框
        List<MediaEntity> currentMediaList = mediaAdapter.getCurrentList();
        Set<MediaEntity> newMediaSet = currentMediaList.stream()    //获取新添加的媒体
                .filter(mediaEntity -> mediaEntity.getMediaId() == 0)
                .collect(Collectors.toSet());
        if (!newMediaSet.isEmpty()) {
            dialog.show();
        }

        //创建移动任务，并逐个返回移动成功的 File 型 Uri
        Observable<MediaEntity> moveTask = Observable.create(emitter -> {
            File targetDir = DirectoryPaths.MEDIA.getDir(this);

            for (MediaEntity originMedia : currentMediaList) {
                WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                long paragraphId = viewModel.getModifyingParagraphId();
                if (newMediaSet.contains(originMedia)) {
                    File originFile = new File(Objects.requireNonNull(originMedia.getFileUri().getPath()));
                    File movedFile = FileHelper.moveFile(originFile, targetDir);
                    emitter.onNext(new MediaEntity(0, Uri.fromFile(movedFile), paragraphId));  //不论是否成功都返回
                } else {
                    emitter.onNext(originMedia);
                }
            }

            emitter.onComplete();
        });

        //多线程执行任务并调用段落添加/更新方法
        List<MediaEntity> resultList = new ArrayList<>();   //移动结果列表（可能包含 null）
        disposable.add(moveTask
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        media -> {
                            resultList.add(media);
                            dialogBuilder.updateProgress(resultList.size(), currentMediaList.size(), "正在移动媒体文件……");
                        },
                        e -> {
                            ExceptionHelper.showExceptionDialog(this, e);
                            dialog.dismiss();
                        },
                        () -> {
                            dialog.dismiss();

                            //排除移动失败的文件
                            List<MediaEntity> succeedMediaList = new ArrayList<>(resultList);

                            saveData(content, succeedMediaList, location);
                        }
                )
        );

        //清理图片列表并隐藏
        mediaAdapter.submitList(new ArrayList<>());
        setMediaRecyclerVisible(false);
        backHelper.unregisterHandler(mediaBackHandler);
    }

    /**
     * 保存段落数据
     *
     * @param content         最终的段落文本内容
     * @param mediaEntityList 最终处于永久目录下的媒体实体列表
     * @param location        段落的定位数据
     */
    private void saveData(String content, List<MediaEntity> mediaEntityList, @Nullable Location location) {
//        //生成段落各属性
//        LocalDate diaryDate = getParentDiaryDate();
//        LocalTime paragraphTime = LocalTime.now();
//
//        //保存数据
//        WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
//        Pair<ParagraphUnionModel, List<MediaEntity>> modifyingPair = viewModel.getModifyingLiveData().getValue();
//        if (modifyingPair == null || modifyingPair.first == null) {
//            disposable.add(DiaryService.getOrCreateDiaryIdByDate(diaryDate, this)
//                    .flatMap(diaryId -> {
//                        //实例化新段落对象
//                        ParagraphEntity paragraph = new ParagraphEntity(
//                                0,  //主键由数据库自动分配
//                                diaryId,
//                                content.trim(),
//                                paragraphTime,
//                                0
//                        );
//
//                        //获取传递的起始日期
//                        LocalDate startDate;
//                        if (initBundle == null || initBundle.getLong(KeyStrings.INIT_DATE.v(), -1) == -1) {
//                            startDate = LocalDate.now();
//                        } else {
//                            long initDateTimeMillis = initBundle.getLong(KeyStrings.INIT_DATE.v());
//                            startDate = TypeConverter.toLocalDate(initDateTimeMillis);
//                        }
//
//                        //返回查询到的下标
//                        List<Uri> uriList = mediaEntityList.stream()
//                                .map(MediaEntity::getFileUri)
//                                .collect(Collectors.toList());
//                        return ParagraphService.addParagraph(
//                                startDate,
//                                paragraph,
//                                uriList,
//                                location,
//                                viewModel.isHiddenParagraphShown(),
//                                this
//                        );
//                    })
//                    .subscribeOn(Schedulers.io())
//                    .observeOn(AndroidSchedulers.mainThread())
//                    .subscribe(
//                            position -> {
//                                binding.contentTextInput.setText(null);
//
//                                //修改滚动位置标识符
//                                scrollPosition.set(position);
//                            },
//                            e -> {
//                                for (MediaEntity mediaEntity : mediaEntityList) {
//                                    //删除新添加的媒体文件
//                                    if (mediaEntity.getMediaId() == 0) {
//                                        FileHelper.deleteFile(mediaEntity.getFileUri(), this);
//                                    }
//                                }
//                                ExceptionHelper.showExceptionDialog(this, e);
//                            }
//                    )
//            );
//        } else {
//            //生成更新后的段落实例
//            ParagraphEntity oldParagraph = modifyingPair.first.getParagraph();
//            ParagraphEntity paragraph = new ParagraphEntity(
//                    oldParagraph.getParagraphId(),
//                    oldParagraph.getParentDiaryId(),
//                    content,
//                    oldParagraph.getCreateTime(),
//                    0
//            );
//
//            //保存数据
//            disposable.add(ParagraphService.modifyParagraph(paragraph, mediaEntityList, location, this)
//                    .observeOn(AndroidSchedulers.mainThread())
//                    .subscribeOn(Schedulers.io())
//                    .subscribe(
//                            () -> viewModel.updateModifying(null),
//                            throwable -> {
//                                viewModel.updateModifying(null);
//                                ExceptionHelper.showExceptionDialog(this, throwable);
//
//                                for (MediaEntity mediaEntity : mediaEntityList) {
//                                    //删除新添加的媒体文件
//                                    if (mediaEntity.getMediaId() == 0) {
//                                        FileHelper.deleteFile(mediaEntity.getFileUri(), this);
//                                    }
//                                }
//                            }
//                    )
//            );
//        }
    }

    /**
     * 显示段落修改菜单
     *
     * @param model 需要修改的段落的模型
     * @param view  下拉菜单锚点
     */
    private void showParagraphModifyMenu(@NonNull ParagraphUnionModel model, View view) {
        ParagraphEntity paragraph = model.getParagraph();
        PopupMenu menu = new PopupMenu(this, view, Gravity.END);
        menu.getMenuInflater().inflate(R.menu.menu_paragraph_edit, menu.getMenu());

        menu.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_modify_content) {
                WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                viewModel.updateModifying(new Pair<>(model, model.getMediaList()));
                return true;
            } else if (id == R.id.action_modify_time) {
                modifyCreateTime(paragraph);
                return true;
            } else if (id == R.id.action_modify_emotion) {
                modifyEmotion(model);
                return true;
            } else if (id == R.id.action_change_privacy_type) {
                switchParagraphPrivacyType(paragraph);
                return true;
            } else if (id == R.id.action_copy_paragraph) {
                TextHelper.copyToClipBoard(this, "日记段落", paragraph.getContent());
                Toast.makeText(this, "段落内容已复制", Toast.LENGTH_SHORT).show();
                return true;
            } else if (id == R.id.action_share_paragraph) {
                long[] sharedParagraphIds = new long[]{model.getParagraph().getParagraphId()};
                Bundle bundle = new Bundle();
                bundle.putLongArray(KeyStrings.PARAGRAPH_ID.v(), sharedParagraphIds);

                Intent intent = new Intent(this, SharePreviewActivity.class);
                intent.putExtras(bundle);
                startActivity(intent);
                return true;
            } else if (id == R.id.action_delete_paragraph) {
                deleteParagraph(paragraph);
                return true;
            } else {
                return false;
            }
        });

        menu.show();
        ImmHelper.hideImm(binding.contentTextInput, false); //收起键盘
    }

    /**
     * 切换段落的隐私类别
     *
     * @param paragraph 需要修改隐私类别的段落
     */
    private void switchParagraphPrivacyType(@NonNull ParagraphEntity paragraph) {
        //获取种类和标题数组
        ParagraphPrivacyType[] types = ParagraphPrivacyType.values();
        String[] titles = Arrays.stream(types)
                .map(ParagraphPrivacyType::getTitle)
                .toArray(String[]::new);

        //显示对话框
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.switch_privacy_type)
                .setSingleChoiceItems(titles, paragraph.getPrivacyType(), (dialogInterface, i) -> {
                    dialogInterface.dismiss();

                    WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                    if ((i == ParagraphPrivacyType.HIDE_FROM_LIST.ordinal() ||
                            paragraph.getPrivacyType() == ParagraphPrivacyType.HIDE_FROM_LIST.ordinal()) &&
                            viewModel.isNotAuthed()) {
                        BiometricHelper.showBiometricPrompt(this, "隐私段落保护", "您正试图查看受保护的段落", new BiometricPrompt.AuthenticationCallback() {
                            @Override
                            public void onAuthenticationSucceeded(BiometricPrompt.@org.jspecify.annotations.NonNull AuthenticationResult result) {
                                DiaryDb db = DiaryDb.getInstance(WriteActivity.this);
                                disposable.add(db.paragraphDao().updatePrivacyTypeCompletable(paragraph.getParagraphId(), i)
                                        .observeOn(AndroidSchedulers.mainThread())
                                        .subscribeOn(Schedulers.io())
                                        .subscribe(
                                                () -> Toast.makeText(WriteActivity.this, "隐私类别修改成功", Toast.LENGTH_SHORT).show(),
                                                e -> ExceptionHelper.showExceptionDialog(WriteActivity.this, e)
                                        )
                                );
                                viewModel.setIsAuthed(true);
                            }

                            @Override
                            public void onAuthenticationError(int errorCode, @org.jspecify.annotations.NonNull CharSequence errString) {
                                Toast.makeText(WriteActivity.this, errString, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } else {
                        //从隐藏内容切换为别的类型时取消显示其内容
                        if (paragraph.getPrivacyType() == ParagraphPrivacyType.HIDE_CONTENT.ordinal() &&
                                i != ParagraphPrivacyType.HIDE_CONTENT.ordinal()) {
                            viewModel.contentDisplayIdSet.remove(paragraph.getParagraphId());
                        }

                        DiaryDb db = DiaryDb.getInstance(this);
                        disposable.add(db.paragraphDao().updatePrivacyTypeCompletable(paragraph.getParagraphId(), i)
                                .observeOn(AndroidSchedulers.mainThread())
                                .subscribeOn(Schedulers.io())
                                .subscribe(
                                        () -> Toast.makeText(this, "隐私类别修改成功", Toast.LENGTH_SHORT).show(),
                                        e -> ExceptionHelper.showExceptionDialog(this, e)
                                )
                        );
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 更新段落创建日期
     *
     * @param paragraph 原来的段落实例
     */
    private void modifyCreateTime(@NonNull ParagraphEntity paragraph) {
        DateTimePickerHelper.selectTime(
                paragraph.getCreateTime(),
                getSupportFragmentManager(),
                timePicker -> {
                    //获取选择的时间
                    int hour = timePicker.getHour();
                    int minute = timePicker.getMinute();
                    LocalTime newTime = LocalTime.of(hour, minute);

                    //获取传递的起始日期
                    LocalDate startDate;
                    if (initBundle == null || initBundle.getLong(KeyStrings.INIT_DATE.v(), -1) == -1) {
                        startDate = LocalDate.now();
                    } else {
                        long initDateTimeMillis = initBundle.getLong(KeyStrings.INIT_DATE.v());
                        startDate = TypeConverter.toLocalDate(initDateTimeMillis);
                    }

                    //更新数据
                    WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                    DiaryDb db = DiaryDb.getInstance(this);
//                    disposable.add(ParagraphService.modifyCreateTime(
//                                            paragraph.getParagraphId(),
//                                            startDate,
//                                            newTime,
//                                            viewModel.isHiddenParagraphShown(),
//                                            db
//                                    )
//                                    .observeOn(AndroidSchedulers.mainThread())
//                                    .subscribeOn(Schedulers.io())
//                                    .subscribe(
//                                            pos -> {
//                                                Log.i(LogTags.WRITE_ACTIVITY.n(), "段落创建时间修改成功");
//                                                Toast.makeText(
//                                                        this,
//                                                        "段落创建时间修改成功",
//                                                        Toast.LENGTH_SHORT
//                                                ).show();
//
//                                                scrollPosition.set(pos);
//                                            },
//                                            throwable -> {
//                                                ExceptionHelper.showExceptionDialog(this, throwable);
//                                                Log.e(LogTags.WRITE_ACTIVITY.n(), "段落创建时间修改失败");
//                                            }
//                                    )
//                    );
                }
        );
    }

    /**
     * 修改情绪标签
     *
     * @param model 需要修改情绪标签的段落数据模型
     */
    private void modifyEmotion(@NonNull ParagraphUnionModel model) {
        //获取已有的情绪标签编号与等级的对应关系
        Map<Long, Integer> emotionMap = model.getEmotionModelList().stream()
                .collect(Collectors.toMap(
                        emotionModel -> emotionModel.getRef().getEmotionId(),
                        emotionModel -> emotionModel.getRef().getDegree()
                ));

        //将数据填充到 ViewModel 中
        EmotionTagSelectViewModel viewModel = new ViewModelProvider(this).get(EmotionTagSelectViewModel.class);
        viewModel.setParagraphId(null);
        viewModel.setEmotionTagSelectMap(emotionMap);
        viewModel.setParagraphId(model.getParagraph().getParagraphId());

        //实例化底部对话框并显示
        EmotionTagSelectBottomSheet bottomSheet = new EmotionTagSelectBottomSheet();
        bottomSheet.show(getSupportFragmentManager(), TagStrings.EMOTION_SELECT_BOTTOM_SHEET.t());
    }

    /**
     * 删除段落
     *
     * @param paragraph 待删除的段落实例
     */
    private void deleteParagraph(ParagraphEntity paragraph) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_paragraph)
                .setMessage("此操作将删除该段落，确定继续吗？")
                .setPositiveButton("确定", (dialogInterface, i) -> {
                    //退出编辑
                    WriteViewModel viewModel = new ViewModelProvider(this).get(WriteViewModel.class);
                    viewModel.updateModifying(null);

                    //多线程删除段落
//                    disposable.add(ParagraphService.deleteParagraphAndMedia(paragraph, this)
//                            .observeOn(AndroidSchedulers.mainThread())
//                            .subscribeOn(Schedulers.io())
//                            .subscribe(() -> {
//                                Log.i(LogTags.WRITE_ACTIVITY.n(), "段落删除成功");
//                                Toast.makeText(this, "段落删除成功", Toast.LENGTH_SHORT).show();
//                            }, throwable -> {
//                                Log.e(LogTags.WRITE_ACTIVITY.n(), "段落删除失败");
//                                ExceptionHelper.showExceptionDialog(this, throwable);
//                            })
//                    );
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 设置编辑模式
     *
     * @param modifyingParagraph 需要编辑的段落，传递 null 表示退出编辑
     * @param mediaList          正在编辑的段落的媒体列表
     */
    private void setEditMode(@Nullable ParagraphEntity modifyingParagraph, @Nullable List<MediaEntity> mediaList) {
        //如果启用则注册返回处理器
        if (modifyingParagraph != null) {
            backHelper.registerHandler(editBackHandler);
        } else {
            backHelper.unregisterHandler(editBackHandler);
        }

        //执行状态改变
        if (modifyingParagraph != null) {
            //自动显示输入法
            ImmHelper.showImm(binding.contentTextInput);

            VisibilityHelper.toggleViewExpansion(
                    binding.bottomLayout,
                    true,
                    null,
                    binding.contentEditCard
            );
            CharSequence richText = TextHelper.hierarchicFromString(
                    this,
                    null,
                    modifyingParagraph.getContent(),
                    new RoleRefTextRule() {
                        @Override
                        public void onClick(String clickData) {
                        }
                    }
            );
            binding.originText.setText(richText);                                   //显示原始文本的富文本
            needCursorSkipToTail = true;
            binding.contentEditCard.post(() -> {
                binding.contentTextInput.setText(modifyingParagraph.getContent());  //填充原始文本到输入框
            });
        } else {
            VisibilityHelper.toggleViewExpansion(
                    binding.bottomLayout,
                    false,
                    null,
                    binding.contentEditCard
            );
            binding.contentTextInput.setText(null);
        }

        //如果带有媒体，则显示媒体列表，否则关闭
        if (mediaList != null && !mediaList.isEmpty()) {
            mediaAdapter.submitList(new ArrayList<>(mediaList));
            setMediaRecyclerVisible(true);
        } else {
            mediaAdapter.submitList(new ArrayList<>());
            setMediaRecyclerVisible(false);
        }
    }

    /**
     * 设置临时媒体列表可见性
     *
     * @param isVisible 是否可见
     */
    private void setMediaRecyclerVisible(boolean isVisible) {
        if (isVisible && binding.mediaCard.getVisibility() == View.VISIBLE ||
                !isVisible && binding.mediaCard.getVisibility() == View.GONE) {
            return;
        }

        //如果显示则注册返回处理器
        if (isVisible) {
            backHelper.registerHandler(mediaBackHandler);
        } else {
            backHelper.unregisterHandler(mediaBackHandler);
        }

        //切换视图可见性
        VisibilityHelper.toggleViewExpansion(
                binding.bottomLayout,
                isVisible,
                null,
                binding.mediaCard
        );
    }

    /**
     * 设置媒体多选模式是否启用
     *
     * @param isSelectMode 是否在媒体多选模式
     */
    private void setSelectMode(boolean isSelectMode) {
        if (isSelectMode && binding.mediaDeleteBtn.getVisibility() == View.VISIBLE ||
                !isSelectMode && binding.mediaDeleteBtn.getVisibility() == View.GONE) {
            return;
        }

        if (isSelectMode) {
            backHelper.registerHandler(selectionBackHandler);
        } else {
            backHelper.unregisterHandler(selectionBackHandler);
        }

        //定义过渡动画
        TransitionSet set = new TransitionSet()
                .addTransition(new Fade())
                .addTarget(binding.mediaDeleteBtn)
                .addTarget(binding.mediaAddBtn)
                .setInterpolator(new FastOutSlowInInterpolator())
                .setDuration(250);

        //通知布局即将发生变化
        TransitionManager.beginDelayedTransition(binding.contentInputCard, set);

        //切换视图可见性
        if (isSelectMode) {
            binding.mediaDeleteBtn.setVisibility(View.VISIBLE);
            binding.mediaAddBtn.setVisibility(View.GONE);
        } else {
            binding.mediaDeleteBtn.setVisibility(View.GONE);
            binding.mediaAddBtn.setVisibility(View.VISIBLE);
        }

        mediaAdapter.setSelectMode(isSelectMode);  //切换适配器选择模式
    }

    /**
     * 监听当前位置
     *
     * @param open 是否监听
     */
    private void requestLocation(boolean open) {
        LocationViewModel viewModel = new ViewModelProvider(this).get(LocationViewModel.class);

        if (open && !viewModel.isLocationOn()) {
            //监听位置
            LocationHelper.removeLocationListeners(this, locationListenerList);  //清理旧的监听器
            LocationHelper.LocationRequestResult result = LocationHelper.requestCurrentLocation(this, new LocationHelper.CurrentLocationListener() {
                @Override
                public void onUpdated(Location location) {
                    viewModel.setLocation(location);
                }

                @Override
                public void onProviderDisabled(String provider) {
                    requestLocation(false);
                }
            });

            if (result.isStarted()) {
                locationListenerList = result.getListeners();

                //弹出提示
                IPermission fineLocation = PermissionLists.getAccessFineLocationPermission();
                IPermission coarseLocation = PermissionLists.getAccessCoarseLocationPermission();
                boolean isFineGranted = XXPermissions.isGrantedPermission(WriteActivity.this, fineLocation);
                boolean isCoarseGranted = XXPermissions.isGrantedPermission(WriteActivity.this, coarseLocation);
                if (isFineGranted && isCoarseGranted) {
                    Toast.makeText(WriteActivity.this, "编写段落时将记录地理位置", Toast.LENGTH_SHORT).show();
                } else if (isCoarseGranted) {
                    Toast.makeText(WriteActivity.this, "编写段落时将记录粗略的地理位置", Toast.LENGTH_SHORT).show();
                }

                viewModel.setLocationOn(true);
            } else {
                Toast.makeText(this, result.message(this), Toast.LENGTH_SHORT).show();
                Integer messageRes = result.getMessageRes();
                if (messageRes != null && messageRes == R.string.location_service_disabled) {
                    //定位服务未启用时跳到系统开关界面
                    LocationHelper.openLocationServiceSettings(this);
                }
                requestLocation(false);
            }
        } else if (!open) {
            if (viewModel.isLocationOn()) {
                Toast.makeText(this, "已关闭位置记录", Toast.LENGTH_SHORT).show();
            }

            LocationHelper.removeLocationListeners(this, locationListenerList); //清理旧的监听器
            locationListenerList = null;
            viewModel.setLocationOn(false);
            viewModel.setLocation(null);
        }
    }

    /**
     * 保存草稿到 SharedPreference
     */
    private void saveDraft() {
        String content = ParagraphTextConverter.flatten(binding.contentTextInput.getEditableText());
        DraftPreference.setDraft(this, content);
    }
}