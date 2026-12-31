package com.wanderer.journal.helpers

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.provider.Settings
import androidx.annotation.StringRes
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.entities.LocationEntity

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
    }

    /**
     * 位置请求的结果。
     *
     * @property listeners 已注册的监听器，用于 [removeLocationListeners] 取消监听；失败时为空
     * @property messageRes 失败提示文案的资源 id，成功时为 null
     */
    class LocationRequestResult(
        val listeners: List<LocationListener> = emptyList(),
        @StringRes val messageRes: Int? = null
    ) {
        /** 是否已经开始监听 */
        val isStarted: Boolean
            get() = messageRes == null

        /**
         * 获取失败提示文案。
         *
         * @param context 上下文
         * @return 失败提示文案，成功时为 null
         */
        fun message(context: Context): String? = messageRes?.let(context::getString)
    }

    /**
     * [LocationListener] 的适配实现：把系统的回调转交给上层的 [CurrentLocationListener]。
     *
     * @param onUpdate 位置更新回调
     * @param onDisabled Provider 被关闭的回调
     */
    private class LocationRequestListener(
        private val onUpdate: (Location) -> Unit,
        private val onDisabled: (String) -> Unit
    ) : LocationListener {

        override fun onLocationChanged(location: Location) {
            onUpdate(location)
        }

        override fun onProviderDisabled(provider: String) {
            onDisabled(provider)
        }
    }

    /**
     * 检查当前能否开始定位。
     *
     * 只做检查，不注册监听、也不弹出任何界面。界面可以先调用它确认能定位，
     * 再决定是否把开关打开，避免开关先亮起来、随后又被失败回调关掉。
     *
     * @param context 上下文
     * @return 无法定位时返回提示文案的资源 id，一切就绪时返回 null
     */
    @StringRes
    fun checkLocationAvailable(context: Context): Int? {
        val manager = context.getSystemService(LocationManager::class.java)
            ?: return R.string.location_service_unavailable
        if (!hasLocationPermission(context)) {
            return R.string.location_permission_required
        }
        if (enabledProviders(manager).isEmpty()) {
            return R.string.location_service_disabled
        }
        return null
    }

    /**
     * 持续监听当前位置。
     *
     * 对已开启的 GPS 与网络定位同时注册，谁先拿到位置就回调谁。
     *
     * @param context 上下文
     * @param listener 位置监听器
     * @return 请求结果，[LocationRequestResult.isStarted] 为 false 时表示没能开始监听
     */
    fun requestCurrentLocation(
        context: Context,
        listener: CurrentLocationListener
    ): LocationRequestResult {
        checkLocationAvailable(context)?.let { problem ->
            return LocationRequestResult(messageRes = problem)
        }

        val manager = context.getSystemService(LocationManager::class.java)
            ?: return LocationRequestResult(messageRes = R.string.location_service_unavailable)
        val providers = enabledProviders(manager)

        // 任一 Provider 关闭时都要把全部监听器清掉，避免重复回调
        val listeners = mutableListOf<LocationListener>()
        val removeAll = { removeLocationListeners(context, listeners) }

        try {
            providers.forEach { provider ->
                val locationListener = LocationRequestListener(
                    onUpdate = listener::onUpdated,
                    onDisabled = { disabled ->
                        removeAll()
                        listener.onProviderDisabled(disabled)
                    }
                )
                listeners += locationListener
                manager.requestLocationUpdates(
                    provider,
                    UPDATE_INTERVAL_MILLIS,
                    UPDATE_MIN_DISTANCE,
                    locationListener
                )
            }
        } catch (_: SecurityException) {
            // 权限在校验之后被撤销时系统会抛这个异常，按权限不足处理
            removeAll()
            return LocationRequestResult(messageRes = R.string.location_permission_required)
        }

        return LocationRequestResult(listeners)
    }

    /**
     * 取消位置监听。
     *
     * @param context 上下文
     * @param listeners 需要取消监听的监听器，可以为 null
     */
    fun removeLocationListeners(context: Context, listeners: List<LocationListener>?) {
        if (listeners.isNullOrEmpty()) return

        val manager = context.getSystemService(LocationManager::class.java) ?: return
        listeners.forEach { manager.removeUpdates(it) }
    }

    /**
     * 打开系统的定位服务开关界面。
     *
     * @param context 上下文
     */
    fun openLocationServiceSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * 是否持有定位权限（精确或粗略均可）。
     */
    private fun hasLocationPermission(context: Context): Boolean {
        val fine = PermissionLists.getAccessFineLocationPermission()
        val coarse = PermissionLists.getAccessCoarseLocationPermission()
        return XXPermissions.isGrantedPermission(context, coarse) ||
                XXPermissions.isGrantedPermission(context, fine)
    }

    /**
     * 已经开启的位置 Provider。
     */
    private fun enabledProviders(manager: LocationManager): List<String> =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { manager.isProviderEnabled(it) }

    /** 在收到定位时提取一次数据，预览和保存使用同一份可空海拔。 */
    fun toParagraphLocation(location: Location, isFineLocation: Boolean): LocationEntity {
        val altitude = if (location.hasAltitude()) location.altitude else null
        return LocationEntity(
            paragraphId = 0L, // 保存段落时填入实际编号
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = reportedAltitude(altitude, location.provider, location.hasVerticalAccuracy()),
            isFineLocation = isFineLocation,
            provider = location.provider
        )
    }

    /** 仅对新采集的网络定位兼容无垂直精度的占位零值，保留 GPS 零值及负海拔。 */
    internal fun reportedAltitude(
        altitude: Double?,
        provider: String?,
        hasVerticalAccuracy: Boolean
    ): Double? = when {
        altitude == null || !altitude.isFinite() -> null
        altitude == 0.0 && provider == LocationManager.NETWORK_PROVIDER && !hasVerticalAccuracy -> null
        else -> altitude
    }

    fun locationToString(resources: Resources, location: LocationEntity): String =
        locationToString(
            resources, location.latitude, location.longitude, location.altitude, location.isFineLocation
        )

    /**
     * 将经纬度和海拔转换为表示坐标的字符串。
     *
     * @param resources 当前界面的字符串资源
     * @param latitude 纬度
     * @param longitude 经度
     * @param altitude 海拔
     * @param isFineLocation 是否为精确位置
     * @return 表示坐标的字符串
     */
    fun locationToString(
        resources: Resources,
        latitude: Double?,
        longitude: Double?,
        altitude: Double?,
        isFineLocation: Boolean
    ): String {
        val lat = latitude?.let { resources.convertToDMS(it, true) }
        val lon = longitude?.let { resources.convertToDMS(it, false) }
        val coordinates = if (lat != null && lon != null) {
            resources.getString(R.string.location_coordinates_format, lat, lon)
        } else {
            lat ?: lon.orEmpty()
        }
        val position = if (isFineLocation) coordinates
        else resources.getString(R.string.location_coarse_format, coordinates)
        if (altitude == null) return position
        val height = resources.getString(R.string.location_altitude_format, altitude)
        return if (position.isEmpty()) height else "$position\n$height"
    }

    /**
     * 将单个十进制度数值转换为度分秒字符串。
     *
     * @param coordinate 经度或者纬度
     * @param isLatitude 是否为纬度
     */
    private fun Resources.convertToDMS(coordinate: Double, isLatitude: Boolean): String {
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

        return getString(R.string.location_coordinate_format, degrees, minutes, seconds, hemisphere)
    }
}
