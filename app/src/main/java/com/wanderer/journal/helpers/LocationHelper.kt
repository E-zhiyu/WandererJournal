package com.wanderer.journal.helpers

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import java.util.Locale

/**
 * 地理位置辅助类。
 *
 * 负责开始与停止位置监听，并把经纬度格式化成便于阅读的度分秒文本。
 */
object LocationHelper {
    /** 位置更新的最小时间间隔（毫秒） */
    private const val UPDATE_INTERVAL_MILLIS = 1500L

    /** 位置更新的最小距离（米） */
    private const val UPDATE_MIN_DISTANCE = 1.0f

    /**
     * 当前位置监听器。
     */
    interface CurrentLocationListener {
        /**
         * 位置更新回调
         *
         * @param location 更新后的位置
         */
        fun onUpdated(location: Location)

        /**
         * 定位服务关闭回调
         *
         * @param provider 关闭的位置 Provider
         */
        fun onProviderDisabled(provider: String)

        /**
         * 开始监听的回调
         */
        fun onListenStarted()

        /**
         * 请求失败回调
         *
         * @param message 失败提示
         */
        fun onRequestFailed(message: String)
    }

    /**
     * [LocationListener] 的适配实现：把系统的回调转交给上层的 [CurrentLocationListener]。
     *
     * @param onUpdate 位置更新回调
     * @param onDisabled Provider 被关闭的回调
     * @param clearAction 清理监听器的动作，在 Provider 被关闭时先执行，避免重复回调
     */
    private class LocationRequestListener(
        private val onUpdate: (Location) -> Unit,
        private val onDisabled: (String) -> Unit,
        private val clearAction: () -> Unit
    ) : LocationListener {

        override fun onLocationChanged(location: Location) {
            onUpdate(location)
        }

        override fun onProviderDisabled(provider: String) {
            clearAction()
            onDisabled(provider)
        }
    }

    /**
     * 持续监听当前位置。
     *
     * GPS 与网络定位会同时注册，谁先拿到位置就回调谁。
     *
     * @param context 上下文
     * @param listener 位置监听器
     * @return 用于取消监听的 [LocationListener] 列表；初始化失败时返回 null
     */
    @JvmStatic
    fun requestCurrentLocation(
        context: Context,
        listener: CurrentLocationListener
    ): MutableList<LocationListener?>? {
        // 获取定位服务
        Log.d(LogTags.LOCATION_HELPER.n(), "开始获取当前位置")
        val locationManager = context.getSystemService(LocationManager::class.java)
        if (locationManager == null) {
            Log.e(LogTags.LOCATION_HELPER.n(), "无法获取LocationManager")
            listener.onRequestFailed(context.getString(R.string.location_service_unavailable))
            return null
        }

        // 检查权限
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFineLocation && !hasCoarseLocation) {
            Log.e(LogTags.LOCATION_HELPER.n(), "没有定位权限")
            listener.onRequestFailed(context.getString(R.string.location_permission_required))
            return null
        }

        // 检查 GPS 或网络定位开关是否开启
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        if (!isGpsEnabled && !isNetworkEnabled) {
            Log.e(LogTags.LOCATION_HELPER.n(), "定位服务开关未启用")
            listener.onRequestFailed(context.getString(R.string.location_service_disabled))

            // 跳转到定位服务开关界面
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)

            return null
        }

        // 实例化位置更新监听，任一 Provider 关闭时都要把全部监听器清掉
        val listenerList = mutableListOf<LocationListener?>()
        val gpsListener = LocationRequestListener(
            onUpdate = { location ->
                Log.i(LogTags.LOCATION_HELPER.n(), "位置成功更新$location")
                listener.onUpdated(location)
            },
            onDisabled = { provider ->
                Log.w(LogTags.LOCATION_HELPER.n(), "${provider}关闭")
                listener.onProviderDisabled(provider)
            },
            clearAction = { removeLocationListeners(context, listenerList) }
        )
        listenerList.add(gpsListener)

        val networkListener = LocationRequestListener(
            onUpdate = { location ->
                Log.i(LogTags.LOCATION_HELPER.n(), "位置成功更新$location")
                listener.onUpdated(location)
            },
            onDisabled = { provider ->
                Log.w(LogTags.LOCATION_HELPER.n(), "${provider}关闭")
                listener.onProviderDisabled(provider)
            },
            clearAction = { removeLocationListeners(context, listenerList) }
        )
        listenerList.add(networkListener)

        // 同时监听 GPS 和网络的位置
        listener.onListenStarted()
        try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                UPDATE_INTERVAL_MILLIS,
                UPDATE_MIN_DISTANCE,
                gpsListener
            )
            locationManager.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                UPDATE_INTERVAL_MILLIS,
                UPDATE_MIN_DISTANCE,
                networkListener
            )
        } catch (e: SecurityException) {
            // 权限在校验之后被撤销时系统会抛这个异常，按权限不足处理
            Log.e(LogTags.LOCATION_HELPER.n(), "注册位置监听时权限不足", e)
            removeLocationListeners(context, listenerList)
            listener.onRequestFailed(context.getString(R.string.location_permission_required))
            return null
        }

        return listenerList
    }

    /**
     * 取消位置监听。
     *
     * @param context 上下文
     * @param listenerList 需要取消监听的监听器
     */
    @JvmStatic
    fun removeLocationListeners(context: Context, listenerList: MutableList<LocationListener?>?) {
        // 判空
        Log.d(LogTags.LOCATION_HELPER.n(), "开始移除位置监听")
        if (listenerList.isNullOrEmpty()) {
            Log.w(LogTags.LOCATION_HELPER.n(), "监听器列表为空")
            return
        }

        // 获取服务
        val manager = context.getSystemService(LocationManager::class.java) ?: return

        // 移除监听
        listenerList.forEachIndexed { index, savedListener ->
            if (savedListener != null) {
                manager.removeUpdates(savedListener)
                listenerList[index] = null
            }
        }
    }

    /**
     * 将经纬度和海拔转换为表示坐标的字符串。
     *
     * @param latitude 纬度
     * @param longitude 经度
     * @param altitude 海拔
     * @param isFineLocation 是否为精确位置
     * @return 表示坐标的字符串
     */
    @JvmStatic
    fun locationToString(
        latitude: Double?,
        longitude: Double?,
        altitude: Double?,
        isFineLocation: Boolean
    ): String {
        val builder = StringBuilder()

        // 纬度
        if (latitude != null) {
            builder.append(convertToDMS(latitude, true))
        }

        // 经度
        if (longitude != null) {
            if (latitude != null) {
                builder.append(" ")
            }

            builder.append(convertToDMS(longitude, false))
        }

        // 是否为精确位置
        if (!isFineLocation) {
            builder.append("（粗略）")
        }

        // 海拔
        if (altitude != null) {
            builder.append("\n")

            val altitudeStr = String.format(
                Locale.getDefault(),
                "海拔：%.2f米",
                altitude
            )
            builder.append(altitudeStr)
        }

        return builder.toString()
    }

    /**
     * 将单个十进制度数值转换为度分秒字符串。
     *
     * @param coordinate 经度或者纬度
     * @param isLatitude 是否为纬度
     */
    private fun convertToDMS(coordinate: Double, isLatitude: Boolean): String {
        // 北纬 N，南纬 S；东经 E，西经 W
        val hemisphere = if (isLatitude) {
            if (coordinate >= 0) 'N' else 'S'
        } else {
            if (coordinate >= 0) 'E' else 'W'
        }

        val abs = kotlin.math.abs(coordinate)

        // 度
        val degrees = abs.toInt()

        // 分
        val minutesNotTruncated = (abs - degrees) * 60
        val minutes = minutesNotTruncated.toInt()

        // 秒
        val seconds = (minutesNotTruncated - minutes) * 60

        return String.format(
            Locale.getDefault(),
            "%d°%d′%.2f″%c",
            degrees, minutes, seconds, hemisphere
        )
    }
}
