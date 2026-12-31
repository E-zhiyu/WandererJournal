package com.wanderer.journal.ui.pages.main.settings.sub

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.theme.MaterialAppTheme

@Composable
fun TroubleshootingScreen(
    onNavigateBack: () -> Unit = {}
) {
    LazyLargeTopAppBarScaffold(
        onNavigateBack = onNavigateBack,
        title = stringResource(R.string.faq_title),
        useDefaultTopPadding = false
    ) {
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_floating_notification_question,
                answerResId = R.string.faq_floating_notification_answer
            )
        }
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_power_consumption_question,
                answerResId = R.string.faq_power_consumption_answer
            )
        }
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_privacy_data_question,
                answerResId = R.string.faq_privacy_data_answer
            )
        }
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_data_save_question,
                answerResId = R.string.faq_data_save_answer
            )
        }
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_ad_integration_question,
                answerResId = R.string.faq_ad_integration_answer
            )
        }
        item {
            TroubleshootingItem(
                questionResId = R.string.faq_update_question,
                answerResId = R.string.faq_update_answer
            )
        }
    }
}

/**
 * 封装的问答条目组件，避免代码重复
 */
@Composable
fun TroubleshootingItem(
    questionResId: Int,
    answerResId: Int
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Spacer(modifier = Modifier.height(Interval.DefaultPadding))
        Text(
            text = stringResource(id = questionResId),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(id = answerResId),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun TroubleshootingScreenPreview() {
    MaterialAppTheme {
        TroubleshootingScreen()
    }
}