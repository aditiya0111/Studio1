package com.example.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppUpdateController"

data class PlayUpdateSnapshot(
    val isChecking: Boolean = false,
    val isAvailable: Boolean = false,
    val isDownloading: Boolean = false,
    val isDownloaded: Boolean = false,
    val availableVersionCode: Int = 0,
    val isImmediateRequired: Boolean = false,
    val statusNote: String? = null
)

class AppUpdateController(private val appContext: Context) {

    private val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(appContext)
    }

    private var cachedUpdateInfo: AppUpdateInfo? = null

    private val _snapshot = MutableStateFlow(PlayUpdateSnapshot())
    val snapshot: StateFlow<PlayUpdateSnapshot> = _snapshot.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING,
            InstallStatus.PENDING -> {
                _snapshot.value = _snapshot.value.copy(
                    isDownloading = true,
                    isDownloaded = false,
                    statusNote = "Mengunduh pembaruan di latar belakang..."
                )
            }
            InstallStatus.DOWNLOADED -> {
                _snapshot.value = _snapshot.value.copy(
                    isDownloading = false,
                    isDownloaded = true,
                    statusNote = "Pembaruan selesai diunduh, siap dipasang."
                )
            }
            InstallStatus.FAILED -> {
                _snapshot.value = _snapshot.value.copy(
                    isDownloading = false,
                    statusNote = "Unduhan pembaruan gagal. Coba lagi nanti."
                )
            }
            InstallStatus.CANCELED -> {
                _snapshot.value = _snapshot.value.copy(
                    isDownloading = false,
                    statusNote = null
                )
            }
            else -> Unit
        }
    }

    fun registerListener() {
        try {
            appUpdateManager.registerListener(installStateListener)
        } catch (e: Exception) {
            Log.w(TAG, "Play InstallStateUpdatedListener registration skipped: ${e.message}")
        }
    }

    fun unregisterListener() {
        try {
            appUpdateManager.unregisterListener(installStateListener)
        } catch (_: Exception) {
        }
    }

    fun checkPlayUpdate(
        autoStartImmediate: Boolean = false,
        launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    ) {
        _snapshot.value = _snapshot.value.copy(isChecking = true, statusNote = null)
        try {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    cachedUpdateInfo = info

                    if (info.installStatus() == InstallStatus.DOWNLOADED) {
                        _snapshot.value = PlayUpdateSnapshot(
                            isChecking = false,
                            isAvailable = true,
                            isDownloaded = true,
                            availableVersionCode = info.availableVersionCode(),
                            statusNote = "Pembaruan siap dipasang."
                        )
                        return@addOnSuccessListener
                    }

                    val availability = info.updateAvailability()
                    val isStalledImmediate =
                        availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    val isNewUpdate = availability == UpdateAvailability.UPDATE_AVAILABLE

                    if (isStalledImmediate || isNewUpdate) {
                        val wantsImmediate = isStalledImmediate || info.updatePriority() >= 4
                        val allowImmediate = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                        val allowFlexible = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

                        _snapshot.value = PlayUpdateSnapshot(
                            isChecking = false,
                            isAvailable = true,
                            availableVersionCode = info.availableVersionCode(),
                            isImmediateRequired = wantsImmediate && allowImmediate,
                            statusNote = "Versi baru tersedia di Google Play."
                        )

                        if (autoStartImmediate && (isStalledImmediate || (wantsImmediate && allowImmediate)) && launcher != null) {
                            launchUpdateFlow(
                                launcher = launcher,
                                forceImmediate = true
                            )
                        } else if (autoStartImmediate && isNewUpdate && allowFlexible && launcher != null) {
                            // Automatic background flexible download when Play Store serves an update
                            launchUpdateFlow(
                                launcher = launcher,
                                forceImmediate = false
                            )
                        }
                    } else {
                        _snapshot.value = PlayUpdateSnapshot(
                            isChecking = false,
                            isAvailable = false,
                            statusNote = null
                        )
                    }
                }
                .addOnFailureListener { e ->
                    // Normal on sideloaded / preview builds not installed via Play Store
                    Log.w(TAG, "Play In-App Update check unavailable: ${e.message}")
                    _snapshot.value = PlayUpdateSnapshot(
                        isChecking = false,
                        isAvailable = false,
                        statusNote = null
                    )
                }
        } catch (e: Exception) {
            Log.w(TAG, "Play In-App Update check failed: ${e.message}")
            _snapshot.value = PlayUpdateSnapshot(isChecking = false)
        }
    }

    fun launchUpdateFlow(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        forceImmediate: Boolean
    ): Boolean {
        val info = cachedUpdateInfo ?: return false
        val updateType = when {
            forceImmediate && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> return false
        }
        return try {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed launching Play In-App Update flow", e)
            false
        }
    }

    fun completeFlexibleUpdate() {
        try {
            appUpdateManager.completeUpdate()
        } catch (e: Exception) {
            Log.e(TAG, "Failed completing flexible update", e)
        }
    }

    fun openPlayStoreListing(context: Context, customPlayStoreUrl: String?) {
        val pkg = context.packageName
        val safeHttpsUrl = customPlayStoreUrl
            ?.trim()
            ?.takeIf { it.startsWith("https://play.google.com/", ignoreCase = true) }
            ?: "https://play.google.com/store/apps/details?id=$pkg"

        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeHttpsUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to open Play Store link", e)
            }
        }
    }
}
