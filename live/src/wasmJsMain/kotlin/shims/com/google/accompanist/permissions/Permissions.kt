package com.google.accompanist.permissions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

@RequiresOptIn
annotation class ExperimentalPermissionsApi

@ExperimentalPermissionsApi
sealed interface PermissionStatus {
    data object Granted : PermissionStatus
    data class Denied(val shouldShowRationale: Boolean) : PermissionStatus
}

@ExperimentalPermissionsApi
val PermissionStatus.isGranted: Boolean get() = this == PermissionStatus.Granted

@ExperimentalPermissionsApi
val PermissionStatus.shouldShowRationale: Boolean
    get() = (this as? PermissionStatus.Denied)?.shouldShowRationale == true

@ExperimentalPermissionsApi
@Stable
interface PermissionState {
    val permission: String
    val status: PermissionStatus
    fun launchPermissionRequest()
}

@ExperimentalPermissionsApi
@Stable
interface MultiplePermissionsState {
    val permissions: List<PermissionState>
    val revokedPermissions: List<PermissionState>
    val allPermissionsGranted: Boolean
    val shouldShowRationale: Boolean
    fun launchMultiplePermissionRequest()
}

@ExperimentalPermissionsApi
@Composable
fun rememberPermissionState(
    permission: String,
    onPermissionResult: (Boolean) -> Unit = {},
): PermissionState = rememberPermissionState(permission, onPermissionResult, PermissionStatus.Granted)

@ExperimentalPermissionsApi
@Composable
fun rememberPermissionState(
    permission: String,
    onPermissionResult: (Boolean) -> Unit = {},
    previewPermissionStatus: PermissionStatus = PermissionStatus.Granted,
): PermissionState = remember(permission, previewPermissionStatus) {
    PreviewPermissionState(permission, previewPermissionStatus)
}

@ExperimentalPermissionsApi
@Composable
fun rememberMultiplePermissionsState(
    permissions: List<String>,
    onPermissionsResult: (Map<String, Boolean>) -> Unit = {},
): MultiplePermissionsState = rememberMultiplePermissionsState(permissions, onPermissionsResult, emptyMap())

@ExperimentalPermissionsApi
@Composable
fun rememberMultiplePermissionsState(
    permissions: List<String>,
    onPermissionsResult: (Map<String, Boolean>) -> Unit = {},
    previewPermissionStatuses: Map<String, PermissionStatus> = emptyMap(),
): MultiplePermissionsState = remember(permissions, previewPermissionStatuses) {
    PreviewMultiplePermissionsState(permissions.map { permission ->
        PreviewPermissionState(permission, previewPermissionStatuses[permission] ?: PermissionStatus.Granted)
    })
}

@OptIn(ExperimentalPermissionsApi::class)
private class PreviewPermissionState(
    override val permission: String,
    override val status: PermissionStatus,
) : PermissionState {
    override fun launchPermissionRequest() {}
}

@OptIn(ExperimentalPermissionsApi::class)
private class PreviewMultiplePermissionsState(
    override val permissions: List<PermissionState>,
) : MultiplePermissionsState {
    // Match Accompanist's Android inspection-mode defaults.
    override val revokedPermissions: List<PermissionState> = emptyList()
    override val allPermissionsGranted: Boolean = false
    override val shouldShowRationale: Boolean = false
    override fun launchMultiplePermissionRequest() {}
}
