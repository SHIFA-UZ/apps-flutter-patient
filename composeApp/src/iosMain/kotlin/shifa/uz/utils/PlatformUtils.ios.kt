package shifa.uz.utils

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
actual val isDebugBuild: Boolean = Platform.isDebugBinary

actual val systemConfirmsCopy: Boolean = false

actual fun isAndroidEmulator(): Boolean = false
