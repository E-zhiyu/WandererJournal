package com.wanderer.journal.helpers.appearance

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * JS 交互桥梁
 */
class AndroidBridge(
    val backgroundWebView: WebView,
    private val jsonData: List<String>,
    private val listener: ImageGenerateListener,
) {
    private var currentPart = 0    // 当前所处的分段的下标

    /**
     * 注入下一个分段的 DOM 数据
     */
    fun processNextPart() {
        // 判空
        val webView = backgroundWebView

        // 使用 Base64 编码解决换行和引号问题
        val base64Data = Base64.encodeToString(
            jsonData[currentPart].toByteArray(),
            Base64.NO_WRAP
        )
        val javascript = "javascript:initDataFromBase64('$base64Data')"
        webView.evaluateJavascript(javascript, null)

        currentPart++
    }

    /**
     * WebView 渲染完毕回调（在 WebView 的 JS 代码中调用）
     */
    @JavascriptInterface
    fun onRenderFinished() {
        // 判断所有数据是否全部注入完毕
        if (currentPart >= jsonData.size) {
            Handler(Looper.getMainLooper()).post {
                listener.onDomFinished(this, jsonData.size)
            }
        } else {
            Handler(Looper.getMainLooper()).post {
                listener.onLoading(currentPart, jsonData.size)
            }
            Handler(Looper.getMainLooper()).postDelayed(
                { processNextPart() },
                50 // 延迟再注入，间隔期间用于更新 Android 端的 UI
            )
        }
    }

    /**
     * 销毁 WebView
     */
    suspend fun destroyWebView() = withContext(Dispatchers.Main) {
        backgroundWebView.let {
            it.loadUrl("about:blank")
            it.clearHistory()
            it.removeAllViews()
            it.destroy()
        }
    }
}

interface ImageGenerateListener {
    /** 开始生成图片回调 */
    fun onLoadingStart()

    /**
     * DOM 正在注入回调
     *
     * @param current 注入完成的分段数量
     * @param total   总共需要注入的分段数量
     */
    fun onLoading(current: Int, total: Int)

    /**
     * DOM 完全加载完毕回调
     *
     * @param bridge JS 桥梁
     * @param total  总共的段落数
     */
    fun onDomFinished(bridge: AndroidBridge, total: Int)

    /**
     * 图片生成错误回调
     *
     * @param message 错误信息
     */
    fun onError(message: String)
}

/**
 * 通过 [WebView] 生成图片
 *
 * @param jsonData 分好段的 JSON 字符串列表
 * @param context  上下文
 * @param listener 图片生成状态监听器
 */
@SuppressLint("SetJavaScriptEnabled")
fun generateWebViewImage(
    jsonData: List<String>,
    context: Context,
    listener: ImageGenerateListener
) : AndroidBridge? {
    if (jsonData.isEmpty()) {
        listener.onError("JSON数据为空")
        return null
    }
    listener.onLoadingStart()

    WebView.enableSlowWholeDocumentDraw()

    // 在内存中动态创建 WebView
    val backgroundWebView = WebView(context)

    // 配置 WebView 属性
    backgroundWebView.settings.apply {
        javaScriptEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(false)      // 禁用缩放
        allowFileAccess = true     // 允许加载本地文件
    }

    // 动态获取当前手机屏幕的真实物理像素宽度 (px)
    val screenWidthPx = AppearanceHelper.getScreenWidth(context)

    // 用动态算出的屏幕宽度去强行测绘 WebView
    backgroundWebView.measure(
        View.MeasureSpec.makeMeasureSpec(screenWidthPx, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
    )
    backgroundWebView.layout(0, 0, screenWidthPx, 20)

    // 注入 JS 桥梁
    val bridge = AndroidBridge(backgroundWebView, jsonData, listener)
    backgroundWebView.addJavascriptInterface(bridge, "AndroidShareBridge")

    // 监听加载完成
    backgroundWebView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String) {
            super.onPageFinished(view, url)
            val qrCode = JSONObject.quote(context.getString(R.string.a11y_share_qr_code))
            val diaryImage = JSONObject.quote(context.getString(R.string.a11y_share_diary_image))
            view.evaluateJavascript("setImageDescriptions($qrCode, $diaryImage)", null)
            bridge.processNextPart()
        }
    }

    // 打印 WebView 的日志
    backgroundWebView.webChromeClient = object : WebChromeClient() {
        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            Log.d(
                LogTags.SHARE_WEB_VIEW.n(),
                "${consoleMessage.message()} -- Line ${consoleMessage.lineNumber()} of ${consoleMessage.sourceId()}"
            )
            return true
        }
    }

    // 开始离线加载本地 HTML 模板
    backgroundWebView.loadUrl("file:///android_asset/share_template.html")

    return bridge
}
