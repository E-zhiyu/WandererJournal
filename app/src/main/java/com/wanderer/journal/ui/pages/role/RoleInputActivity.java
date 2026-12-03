package com.wanderer.journal.ui.pages.role;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.wanderer.journal.R;
import com.wanderer.journal.auxiliary.enums.text.RichTextRegex;
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship;
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings;
import com.wanderer.journal.data.save.db.DiaryDb;
import com.wanderer.journal.data.save.db.entities.RoleAliaEntity;
import com.wanderer.journal.data.save.db.entities.RoleEntity;
import com.wanderer.journal.data.save.db.services.RoleService;
import com.wanderer.journal.data.save.preference.DraftPreference;
import com.wanderer.journal.data.save.preference.TipPreference;
import com.wanderer.journal.databinding.ActivityRoleInputBinding;
import com.wanderer.journal.helpers.ExceptionHelper;
import com.wanderer.journal.helpers.appearance.AppearanceHelper;
import com.wanderer.journal.ui.others.adapters.NoFilteringArrayAdapter;
import com.wanderer.journal.ui.others.dialogs.EditTextDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class RoleInputActivity extends AppCompatActivity {
    private ActivityRoleInputBinding binding;   //绑定的 XML 布局
    private RoleRelationship relationship = RoleRelationship.NORMAL;    //角色关系程度
    private RoleAliasAdapter aliasAdapter;      //别名列表适配器
    private final CompositeDisposable disposable = new CompositeDisposable();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRoleInputBinding.inflate(getLayoutInflater());

        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);

            //滚动布局中的线性布局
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
            RoleInputViewModel inputViewModel = new ViewModelProvider(this).get(RoleInputViewModel.class);
            if (inputViewModel.getRoleModel() == null) {
                DiaryDb db = DiaryDb.getInstance(this);
                long roleId = initBundle.getLong(KeyStrings.ROLE_ID.v());
                disposable.add(db.roleDao().getRoleAndAliasSingleById(roleId)
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribeOn(Schedulers.io())
                        .subscribe(
                                optional -> {
                                    if (optional.isEmpty()) return;
                                    inputViewModel.setRoleModel(optional.get());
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
        //别名列表
        aliasAdapter = new RoleAliasAdapter();
        binding.aliaRecycler.setAdapter(aliasAdapter);

        //工具栏
        if (getIntent().getExtras() != null) {
            binding.toolbar.setTitle(R.string.modify_role);
        } else {
            binding.toolbar.setTitle(R.string.add_role);
        }
        binding.toolbar.setNavigationOnClickListener(view -> finish());

        //名称
        binding.nameInput.setOnFocusChangeListener((view, b) -> {
            if (b) {
                binding.nameLayout.setError(null);
            } else {
                String input = String.valueOf(binding.nameInput.getText());
                if (input.trim().isEmpty()) {
                    binding.nameLayout.setError("名称不能为空");
                } else if (input.contains("[") || input.contains("]")) {
                    binding.nameLayout.setError("名称不能包含英文中括号");
                }
            }
        });

        //显示名称
        binding.displayNameInput.setOnFocusChangeListener((view, b) -> {
            if (b) {
                binding.displayNameLayout.setError(null);
            } else {
                String input = String.valueOf(binding.displayNameInput.getText());
                if (input.contains("[") || input.contains("]")) {
                    binding.displayNameLayout.setError("显示名称不能包含英文中括号");
                }
            }
        });

        //关系
        binding.relationshipInput.setText(relationship.getTitle());
        String[] relationships = Arrays.stream(RoleRelationship.values())
                .map(RoleRelationship::getTitle)
                .toArray(String[]::new);
        NoFilteringArrayAdapter<String> adapter = new NoFilteringArrayAdapter<>(this, relationships);
        binding.relationshipInput.setAdapter(adapter);
        binding.relationshipInput.setOnItemClickListener((adapterView, view, i, l) -> {
            if (i >= 0 && i < RoleRelationship.values().length) {
                relationship = RoleRelationship.values()[i];
            }
        });

        //添加别名
        binding.aliaAddBtn.setOnClickListener(view -> new EditTextDialogBuilder(this, "别名")
                .setTitle("输入别名")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", inputStr -> {
                    if (inputStr.trim().isEmpty()) {
                        Toast.makeText(this, "输入的内容不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (binding.aliaRecycler.getAdapter() instanceof RoleAliasAdapter) {
                        RoleAliasAdapter aliaRecyclerAdapter = (RoleAliasAdapter) binding.aliaRecycler.getAdapter();
                        List<String> aliaList = new ArrayList<>(aliaRecyclerAdapter.getCurrentList());
                        if (!aliaList.contains(inputStr.trim())) {
                            aliaList.add(inputStr.trim());
                            aliaRecyclerAdapter.submitList(aliaList);
                            Toast.makeText(this, "别名添加成功", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "无法添加相同的别名", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(this, "别名添加失败", Toast.LENGTH_SHORT).show();
                    }
                })
                .show()
        );

        //别名文本帮助按钮
        binding.roleAliaExplainBtn.setOnClickListener(view -> {
            final String EXPLANATION = "添加任何属于该角色的称呼";
            TipPreference.showTipWithoutKey(view, Gravity.START, EXPLANATION);
        });

        //确认按钮
        binding.confirmButton.setOnClickListener(view -> {
            String err = verifyInput();
            if (err != null) {
                Toast.makeText(this, err, Toast.LENGTH_SHORT).show();
                return;
            }

            saveData();
        });
    }

    /**
     * 观察 ViewModel 中的 LiveData
     */
    private void observeLiveData() {
        RoleInputViewModel inputViewModel = new ViewModelProvider(this).get(RoleInputViewModel.class);
        inputViewModel.getRoleModelLiveData().observe(this, model -> {
            RoleEntity role = model.getRole();
            List<String> aliaList = model.getRoleAliaList().stream()
                    .map(RoleAliaEntity::getAlia)
                    .collect(Collectors.toList());

            binding.nameInput.setText(role.getName());                  //名称
            binding.displayNameInput.setText(role.getDisplayName());    //显示名称
            binding.identityInput.setText(role.getIdentity());          //身份
            binding.impressionInput.setText(role.getImpression());      //印象
            relationship = RoleRelationship.values()[role.getRelationship()];
            binding.relationshipInput.setText(relationship.getTitle()); //关系程度
            aliasAdapter.submitList(aliaList);                          //别名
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

        String name = String.valueOf(binding.nameInput.getText()).trim();
        String displayName = String.valueOf(binding.displayNameInput.getText()).trim();

        if (name.isEmpty()) {
            err = "名称不能为空";
            binding.nameLayout.setError(err);
        } else if (name.contains("[") || name.contains("]")) {
            err = "名称不能包含英文中括号";
            binding.nameInput.setError(err);
        } else if (displayName.contains("[") || displayName.contains("]")) {
            err = "显示名称不能包含英文中括号";
            binding.displayNameLayout.setError(err);
        }

        return err;
    }

    /**
     * 确认按钮点击回调
     */
    private void saveData() {
        //获取输入内容
        String name = String.valueOf(binding.nameInput.getText()).trim();
        String displayName = String.valueOf(binding.displayNameInput.getText()).trim();
        String identity = String.valueOf(binding.identityInput.getText()).trim();
        String impression = String.valueOf(binding.impressionInput.getText()).trim();
        int relationship = this.relationship.ordinal();
        List<String> aliaList;
        if (binding.aliaRecycler.getAdapter() instanceof RoleAliasAdapter) {
            RoleAliasAdapter aliasAdapter = (RoleAliasAdapter) binding.aliaRecycler.getAdapter();
            aliaList = new ArrayList<>(aliasAdapter.getCurrentList());
        } else {
            aliaList = new ArrayList<>();
        }

        //插入数据
        RoleEntity role = new RoleEntity(0, name, displayName, identity, impression, relationship);
        RoleInputViewModel inputViewModel = new ViewModelProvider(this).get(RoleInputViewModel.class);

        role.setRoleId(
                inputViewModel.getRoleModel() == null ? 0 : inputViewModel.getRoleModel().getRole().getRoleId()
        );  //设置传递过来的角色 ID
        DiaryDb db = DiaryDb.getInstance(this);
        disposable.add(db.roleDao().getRoleCountWithSameNameSingle(name, role.getRoleId())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeOn(Schedulers.io())
                .subscribe(
                        count -> {
                            if (count != 0) {
                                String message = String.format(
                                        Locale.getDefault(),
                                        "已有%d个同名角色，确认继续吗？",
                                        count
                                );
                                new MaterialAlertDialogBuilder(this)
                                        .setTitle("角色重名")
                                        .setMessage(message)
                                        .setPositiveButton("确认", (dialogInterface, i) ->
                                                doConfirmAction(role, aliaList)
                                        )
                                        .setNegativeButton("取消", null)
                                        .show();
                            } else {
                                doConfirmAction(role, aliaList);
                            }
                        },
                        e -> ExceptionHelper.showExceptionDialog(this, e)
                )
        );
    }

    /**
     * 执行数据写入操作
     *
     * @param role     需要写入的角色数据
     * @param aliaList 需要写入的别名数据
     */
    private void doConfirmAction(RoleEntity role, List<String> aliaList) {
        DiaryDb db = DiaryDb.getInstance(this);
        RoleInputViewModel inputViewModel = new ViewModelProvider(this).get(RoleInputViewModel.class);
        if (inputViewModel.getRoleModel() == null) {
            //添加角色
            disposable.add(RoleService.addRole(db, role, aliaList)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribeOn(Schedulers.io())
                    .subscribe(
                            () -> {
                                Toast.makeText(this, "角色新建成功", Toast.LENGTH_SHORT).show();
                                finish();
                            },
                            e -> ExceptionHelper.showExceptionDialog(this, e)
                    )
            );
        } else {
            //修改角色
            disposable.add(RoleService.updateRole(db, role, aliaList)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribeOn(Schedulers.io())
                    .subscribe(
                            () -> {
                                //更新草稿中的引用文本
                                String replaceRegex = RichTextRegex.ROLE_REF.getRegexStr();
                                String draft = DraftPreference.getDraft(this);
                                String replacement = String.format(
                                        Locale.getDefault(),
                                        "[role_ref:@%s](%d)",
                                        role.getDisplayName().isEmpty() ? role.getName() : role.getDisplayName(),
                                        role.getRoleId()
                                );
                                String replacedDraft = draft.replaceAll(replaceRegex, replacement);
                                DraftPreference.setDraft(this, replacedDraft);

                                Toast.makeText(this, "角色修改成功", Toast.LENGTH_SHORT).show();
                                finish();
                            },
                            e -> ExceptionHelper.showExceptionDialog(this, e)
                    )
            );
        }
    }
}