package com.wanderer.journal.helpers.file.compress

import androidx.annotation.StringRes
import com.wanderer.journal.R
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException

/** 界面按当前语言解析提示，压缩逻辑不需要持有 Context。 */
internal class CompressionException(
    @StringRes val messageRes: Int,
    cause: Throwable? = null
) : IOException(cause)

@StringRes
internal fun Exception.compressionErrorRes(): Int = when (this) {
    is CompressionException -> messageRes
    is AtomicMoveNotSupportedException -> R.string.media_compress_error_replace
    else -> R.string.media_compress_error
}
