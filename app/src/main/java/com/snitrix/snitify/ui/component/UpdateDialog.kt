package com.snitrix.snitify.ui.component

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.utils.UpdateDownloadState
import com.snitrix.snitify.utils.UpdateInfo
import com.snitrix.snitify.utils.UpdateManager
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun UpdateDialog(
    updateInfo: UpdateInfo,
    onDismissLater: () -> Unit
) {
    val context = LocalContext.current
    val appColors = LocalAppThemeColors.current
    val coroutineScope = rememberCoroutineScope()
    val downloadState by UpdateManager.downloadState.collectAsState()
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }
    var hasInstallPermission by remember { mutableStateOf(UpdateManager.hasInstallPermission(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val launchInstaller: (File) -> Unit = { apkFile ->
        if (!UpdateManager.installApk(context, apkFile)) {
            Toast.makeText(context, "Unable to launch package installer", Toast.LENGTH_SHORT).show()
        } else if (!updateInfo.forceUpdate) {
            onDismissLater()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasInstallPermission = UpdateManager.hasInstallPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasInstallPermission = UpdateManager.hasInstallPermission(context)
        val file = pendingInstallFile
        pendingInstallFile = null
        if (file != null && hasInstallPermission) {
            launchInstaller(file)
        } else if (file != null) {
            Toast.makeText(context, "Allow 'Install unknown apps' to update Snitify", Toast.LENGTH_LONG).show()
        }
    }

    val triggerInstallWithPermissionCheck: (File) -> Unit = { apkFile ->
        if (UpdateManager.hasInstallPermission(context)) {
            hasInstallPermission = true
            launchInstaller(apkFile)
        } else {
            pendingInstallFile = apkFile
            Toast.makeText(context, "Enable 'Allow from this source' to install update", Toast.LENGTH_SHORT).show()
            installPermissionLauncher.launch(UpdateManager.createInstallPermissionIntent(context))
        }
    }

    val currentDownloadState = downloadState
    val isDownloading = currentDownloadState is UpdateDownloadState.Downloading &&
        currentDownloadState.versionCode == updateInfo.versionCode
    val isReady = (currentDownloadState is UpdateDownloadState.ReadyToInstall &&
        currentDownloadState.versionCode == updateInfo.versionCode) ||
        UpdateManager.isApkAlreadyDownloaded(context, updateInfo.versionCode)
    val errorState = (currentDownloadState as? UpdateDownloadState.Error)
        ?.takeIf { it.versionCode == updateInfo.versionCode }

    Dialog(
        onDismissRequest = {
            if (!updateInfo.forceUpdate && !isDownloading) {
                onDismissLater()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateInfo.forceUpdate && !isDownloading,
            dismissOnClickOutside = !updateInfo.forceUpdate && !isDownloading
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = AppDimens.DialogMaxWidth)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF141414))
                .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Text(
                text = if (updateInfo.forceUpdate) {
                    "Mandatory Update Required"
                } else if (isReady) {
                    "Update Ready to Install!"
                } else {
                    "New Update Available!"
                },
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Version ${updateInfo.versionName} • ${updateInfo.apkSize}",
                color = appColors.primaryAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (updateInfo.releaseNotes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "What's New:",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    updateInfo.releaseNotes.forEach { note ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "• ",
                                color = appColors.primaryAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = note,
                                color = TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            if (isDownloading) {
                val dl = currentDownloadState as UpdateDownloadState.Downloading
                Spacer(modifier = Modifier.height(16.dp))
                if (dl.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = { dl.progress },
                        color = appColors.primaryAccent,
                        trackColor = Color(0xFF2A2A2A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Downloading... ${(dl.progress * 100).toInt()}% (${UpdateManager.formatBytes(dl.downloadedBytes)} / ${UpdateManager.formatBytes(dl.totalBytes)})",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    LinearProgressIndicator(
                        color = appColors.primaryAccent,
                        trackColor = Color(0xFF2A2A2A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Downloading... ${UpdateManager.formatBytes(dl.downloadedBytes)}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else if (errorState != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorState.message,
                    color = Color(0xFFFF6B6B),
                    fontSize = 12.sp
                )
            }

            if (!hasInstallPermission && !isDownloading) {
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F1A10))
                        .border(1.dp, Color(0xFF5A4518), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Allow install from unknown sources to auto-update Snitify.",
                        color = Color(0xFFFFD580),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val cachedFile = (currentDownloadState as? UpdateDownloadState.ReadyToInstall)
                                ?.takeIf { it.versionCode == updateInfo.versionCode }
                                ?.apkFile
                                ?: UpdateManager.getDownloadedApkFile(context, updateInfo.versionCode)
                                    .takeIf { UpdateManager.isApkAlreadyDownloaded(context, updateInfo.versionCode) }
                            pendingInstallFile = cachedFile
                            installPermissionLauncher.launch(UpdateManager.createInstallPermissionIntent(context))
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFD580)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Allow Install Permission",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!updateInfo.forceUpdate || isDownloading) {
                    OutlinedButton(
                        onClick = {
                            if (isDownloading) {
                                UpdateManager.cancelDownload()
                            } else {
                                onDismissLater()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = if (isDownloading) "Cancel" else "Later", fontSize = 14.sp)
                    }

                    if (!isDownloading) {
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }

                if (!isDownloading) {
                    Button(
                        onClick = {
                            val cachedFile = (currentDownloadState as? UpdateDownloadState.ReadyToInstall)
                                ?.takeIf { it.versionCode == updateInfo.versionCode }
                                ?.apkFile
                                ?: UpdateManager.getDownloadedApkFile(context, updateInfo.versionCode)
                                    .takeIf { UpdateManager.isApkAlreadyDownloaded(context, updateInfo.versionCode) }

                            if (cachedFile != null) {
                                triggerInstallWithPermissionCheck(cachedFile)
                            } else {
                                coroutineScope.launch {
                                    val downloaded = UpdateManager.downloadUpdate(context, updateInfo)
                                    if (downloaded != null) {
                                        triggerInstallWithPermissionCheck(downloaded)
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = appColors.primaryAccent,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = when {
                                isReady -> "Install Now"
                                errorState != null -> "Retry"
                                else -> "Update Now"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
