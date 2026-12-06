package com.wanderer.journal.auxiliary.enums.settings

enum class RepositoryAddress(
    val title: String,
    val address: String,
) {
    GITEE(title = "前往Gitee", address = "https://gitee.com/e-zhiyu/wanderer-journal"),
    GITHUB(title = "前往GitHub", address = "https://github.com/E-zhiyu/WandererJournal");
}