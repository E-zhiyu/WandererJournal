package com.wanderer.journal.ui.components.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import java.time.LocalDate
import java.time.LocalTime

/**
 * 日期选择对话框
 *
 * @param initialDate 初始选中的日期
 * @param selectableDates 判断哪些日期可以选择，形参为日期选择器中每天0点的时间戳，传递 null 则不限制日期范围
 * @param yearRange 日期选择器可选的年份范围
 * @param onDismiss 对话框消失回调
 * @param onConfirm 对话框确认回调
 * @param extraButtons 额外的按钮
 */
@Composable
fun DatePickerDialogWithFilter(
    initialDate: LocalDate?,
    selectableDates: ((Long) -> Boolean)? = null,
    yearRange: IntRange = DatePickerDefaults.YearRange,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    extraButtons: @Composable () -> Unit = {},
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.let {
            TypeConverter.fromLocalDate(it)
        },
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return selectableDates == null || selectableDates(utcTimeMillis)
            }
        },
        yearRange = yearRange
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let {
                    TypeConverter.toLocalDate(it)?.let { date -> onConfirm(date) }
                }
                onDismiss()
            }) { Text(text = stringResource(R.string.common_action_confirm)) }
        },
        dismissButton = {
            Row {
                extraButtons()
                TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.common_action_cancel)) }
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}

/** Material 只在创建状态时读取时制，系统时制改变后需要重新创建。 */
@Composable
internal fun rememberLocalizedTimePickerState(initialTime: LocalTime): TimePickerState {
    val is24Hour = LocalDateTimeFormats.current.is24Hour
    return key(is24Hour) {
        rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = is24Hour
        )
    }
}

/**
 * 时间选择对话框。
 *
 * @param initialTime 初始时间
 * @param onDismiss 对话框消失回调
 * @param onConfirm 确认回调
 * @param extraButtons 额外的按钮
 */
@Composable
fun TimePickerDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
    extraButtons: @Composable () -> Unit = {},
) {
    val timePickerState = rememberLocalizedTimePickerState(initialTime)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.common_select_time)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute))
                onDismiss()
            }) {
                Text(text = stringResource(R.string.common_action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.common_action_cancel)) }
            extraButtons()
        }
    )
}