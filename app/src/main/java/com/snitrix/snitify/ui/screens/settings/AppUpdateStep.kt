package com.snitrix.snitify.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snitrix.snitify.BuildConfig
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.utils.UpdateDownloadState
import com.snitrix.snitify.utils.UpdateInfo
import com.snitrix.snitify.utils.UpdateManager
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppUpdateStep(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appColors = LocalAppThemeColors.current
    val coroutineScope = rememberCoroutineScope()

    var isChecking by remember { mutableStateOf(false) }
    var hasCheckedOnce by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    val downloadState by UpdateManager.downloadState.collectAsState()
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }
    var hasInstallPermission by remember { mutableStateOf(UpdateManager.hasInstallPermission(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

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
            if (!UpdateManager.installApk(context, file)) {
                Toast.makeText(context, "Unable to launch package installer", Toast.LENGTH_SHORT).show()
            }
        } else if (file != null) {
            Toast.makeText(context, "Allow 'Install unknown apps' to update Snitify", Toast.LENGTH_LONG).show()
        }
    }

    val triggerInstall: (File) -> Unit = { apkFile ->
        if (UpdateManager.hasInstallPermission(context)) {
            hasInstallPermission = true
            if (!UpdateManager.installApk(context, apkFile)) {
                Toast.makeText(context, "Unable to launch package installer", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingInstallFile = apkFile
            Toast.makeText(context, "Enable 'Allow from this source' to install update", Toast.LENGTH_SHORT).show()
            installPermissionLauncher.launch(UpdateManager.createInstallPermissionIntent(context))
        }
    }

    LaunchedEffect(Unit) {
        isChecking = true
        val info = UpdateManager.checkForUpdates()
        updateInfo = info
        if (info != null) {
            UpdateManager.syncReadyStateIfCached(context, info)
        }
        isChecking = false
        hasCheckedOnce = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onBackClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                    contentDescription = "Back",
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "App Updates",
                color = appColors.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Installed Version Status
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(appColors.surface)
                        .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "INSTALLED VERSION",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Snitify v${BuildConfig.VERSION_NAME}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.onBackground
                            )
                            Text(
                                text = "Build Code ${BuildConfig.VERSION_CODE}",
                                fontSize = 13.sp,
                                color = appColors.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    isChecking = true
                                    val info = UpdateManager.checkForUpdates()
                                    updateInfo = info
                                    if (info != null) {
                                        UpdateManager.syncReadyStateIfCached(context, info)
                                    }
                                    isChecking = false
                                    hasCheckedOnce = true
                                    if (info == null) {
                                        Toast.makeText(context, "You are using the latest version!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isChecking,
                            shape = RoundedCornerShape(10.dp),
                            border = ButtonDefaults.outlinedButtonBorder.copy(
                                brush = androidx.compose.ui.graphics.SolidColor(appColors.primaryAccent)
                            )
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = appColors.primaryAccent,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Check Updates",
                                    color = appColors.primaryAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (hasCheckedOnce && !isChecking && updateInfo == null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "You're up to date.",
                            fontSize = 13.sp,
                            color = appColors.primaryAccent,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Card 2: New Update Action Controller (1-Tap Download & Install)
            updateInfo?.let { info ->
                val state = downloadState
                val isDownloading = state is UpdateDownloadState.Downloading && state.versionCode == info.versionCode
                val isReady = (state is UpdateDownloadState.ReadyToInstall && state.versionCode == info.versionCode) ||
                    UpdateManager.isApkAlreadyDownloaded(context, info.versionCode)
                val errorState = (state as? UpdateDownloadState.Error)?.takeIf { it.versionCode == info.versionCode }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(appColors.primaryAccent.copy(alpha = if (appColors.isLight) 0.10f else 0.16f))
                            .border(1.dp, appColors.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(appColors.primaryAccent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "NEW UPDATE AVAILABLE — v${info.versionName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.primaryAccent,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (isReady) {
                                "Update downloaded and ready (${info.apkSize})"
                            } else {
                                "Size: ${info.apkSize}"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = appColors.onBackground
                        )

                        if (isDownloading) {
                            val dl = state as UpdateDownloadState.Downloading
                            Spacer(modifier = Modifier.height(12.dp))
                            if (dl.totalBytes > 0) {
                                LinearProgressIndicator(
                                    progress = { dl.progress },
                                    color = appColors.primaryAccent,
                                    trackColor = appColors.divider,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Downloading... ${(dl.progress * 100).toInt()}% (${UpdateManager.formatBytes(dl.downloadedBytes)} / ${UpdateManager.formatBytes(dl.totalBytes)})",
                                    fontSize = 12.sp,
                                    color = appColors.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = appColors.primaryAccent,
                                    trackColor = appColors.divider,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Downloading... ${UpdateManager.formatBytes(dl.downloadedBytes)}",
                                    fontSize = 12.sp,
                                    color = appColors.onSurfaceVariant
                                )
                            }
                        } else if (errorState != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = errorState.message,
                                fontSize = 12.sp,
                                color = Color(0xFFFF6B6B)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (!hasInstallPermission && !isDownloading) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (appColors.isLight) Color(0xFFFFF8E1) else Color(0xFF1F1A10))
                                    .border(1.dp, if (appColors.isLight) Color(0xFFE6C200) else Color(0xFF5A4518), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Allow install from unknown sources to auto-update Snitify.",
                                    fontSize = 12.sp,
                                    color = if (appColors.isLight) Color(0xFF8A6500) else Color(0xFFFFD580),
                                    lineHeight = 16.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        val readyFile = (state as? UpdateDownloadState.ReadyToInstall)
                                            ?.takeIf { it.versionCode == info.versionCode }
                                            ?.apkFile
                                            ?: UpdateManager.getDownloadedApkFile(context, info.versionCode)
                                                .takeIf { UpdateManager.isApkAlreadyDownloaded(context, info.versionCode) }
                                        pendingInstallFile = readyFile
                                        installPermissionLauncher.launch(UpdateManager.createInstallPermissionIntent(context))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (appColors.isLight) Color(0xFF8A6500) else Color(0xFFFFD580)
                                    )
                                ) {
                                    Text(
                                        text = "Allow Install Permission",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        if (isDownloading) {
                            OutlinedButton(
                                onClick = { UpdateManager.cancelDownload() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = appColors.onSurfaceVariant)
                            ) {
                                Text(text = "Cancel Download", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    val readyFile = (state as? UpdateDownloadState.ReadyToInstall)
                                        ?.takeIf { it.versionCode == info.versionCode }
                                        ?.apkFile
                                        ?: UpdateManager.getDownloadedApkFile(context, info.versionCode)
                                            .takeIf { UpdateManager.isApkAlreadyDownloaded(context, info.versionCode) }

                                    if (readyFile != null) {
                                        triggerInstall(readyFile)
                                    } else {
                                        coroutineScope.launch {
                                            val downloaded = UpdateManager.downloadUpdate(context, info)
                                            if (downloaded != null) {
                                                triggerInstall(downloaded)
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = appColors.primaryAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = when {
                                        isReady -> "Install Update (v${info.versionName})"
                                        errorState != null -> "Retry Download (${info.apkSize})"
                                        else -> "Download & Install (${info.apkSize})"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Open Download Link in Browser",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Card 3: Release Notes
                if (info.releaseNotes.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(appColors.surface)
                                .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "WHAT'S NEW IN v${info.versionName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.onSurfaceVariant,
                                letterSpacing = 1.sp
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                info.releaseNotes.forEach { note ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(
                                            text = "• ",
                                            color = appColors.primaryAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = note,
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
