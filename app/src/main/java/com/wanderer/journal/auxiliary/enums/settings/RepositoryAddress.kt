package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

enum class RepositoryAddress(
    @param:StringRes val titleRes: Int,
    val address: String,
) {
    GITEE(titleRes = R.string.about_repository_gitee, address = "https://gitee.com/e-zhiyu/wanderer-journal"),
    GITHUB(titleRes = R.string.about_repository_github, address = "https://github.com/E-zhiyu/WandererJournal");
}