package io.github.free_appstore.harmony_bridge

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.BasicServicesKit.DeviceInfo.OH_GetDistributionOSVersion

@OptIn(ExperimentalForeignApi::class)
class OhosPlatform : Platform {

    override val name: String = "Ohos ${OH_GetDistributionOSVersion()?.toKString()}"
}

actual fun getPlatform(): Platform = OhosPlatform()