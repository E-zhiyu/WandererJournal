package com.wanderer.journal.ui.pages.role;

import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.wanderer.journal.data.save.db.entities.composite.union.RoleWithAliaUnionModel;

public class RoleInputViewModel extends ViewModel {
    private final MutableLiveData<RoleWithAliaUnionModel> roleModelLiveData = new MutableLiveData<>();

    public MutableLiveData<RoleWithAliaUnionModel> getRoleModelLiveData() {
        return roleModelLiveData;
    }

    @Nullable
    public RoleWithAliaUnionModel getRoleModel() {
        return roleModelLiveData.getValue();
    }

    public void setRoleModel(RoleWithAliaUnionModel model) {
        roleModelLiveData.setValue(model);
    }
}
