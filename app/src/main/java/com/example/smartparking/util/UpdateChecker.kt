package com.example.smartparking.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AppUpdateInfo(
    val hasUpdate: Boolean,
    val latestVersionCode: Int,
    val latestVersionName: String,
    val releaseNotes: String,
    val apkUrl: String
)

object UpdateChecker {

    private const val TAG = "UpdateChecker"

    fun getInstalledVersionCode(context: Context): Int {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
        } catch (e: Exception) {
            6
        }
    }

    fun getInstalledVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.5"
        } catch (e: Exception) {
            "1.5"
        }
    }

    suspend fun publishUpdateConfigToCloud() = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val updateData = hashMapOf(
                "versionCode" to 6,
                "versionName" to "1.5",
                "releaseNotes" to "Version 1.5: In-App Download Manager with live progress & 1-tap direct installer!",
                "apkUrl" to "https://taskflow.monster"
            )

            firestore.collection("app_config")
                .document("update")
                .set(updateData)
                .await()

            Log.d(TAG, "Published app update config v1.5 to Firestore successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to publish update config to Firestore", e)
        }
    }

    suspend fun checkForUpdate(context: Context): AppUpdateInfo = withContext(Dispatchers.IO) {
        val installedCode = getInstalledVersionCode(context)
        val installedName = getInstalledVersionName(context)

        try {
            val firestore = FirebaseFirestore.getInstance()
            val doc = firestore.collection("app_config")
                .document("update")
                .get()
                .await()

            if (doc.exists()) {
                val remoteCode = doc.getLong("versionCode")?.toInt() ?: installedCode
                val remoteName = doc.getString("versionName") ?: installedName
                val releaseNotes = doc.getString("releaseNotes") ?: "New updates available!"
                val apkUrl = doc.getString("apkUrl") ?: ""

                val hasUpdate = remoteCode > installedCode
                Log.d(TAG, "Check update result: hasUpdate=$hasUpdate (remoteCode=$remoteCode vs installedCode=$installedCode)")

                return@withContext AppUpdateInfo(
                    hasUpdate = hasUpdate,
                    latestVersionCode = remoteCode,
                    latestVersionName = remoteName,
                    releaseNotes = releaseNotes,
                    apkUrl = apkUrl
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firestore update check failed", e)
        }

        return@withContext AppUpdateInfo(
            hasUpdate = false,
            latestVersionCode = installedCode,
            latestVersionName = installedName,
            releaseNotes = "",
            apkUrl = ""
        )
    }

    fun launchApkDownload(context: Context, downloadUrl: String) {
        try {
            val urlToOpen = if (downloadUrl.isNotBlank()) downloadUrl else "https://taskflow.monster"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlToOpen)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch update link", e)
        }
    }
}

@Composable
fun NewUpdateDialog(
    updateInfo: AppUpdateInfo,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val downloadState by AppInAppUpdater.downloadState.collectAsState()

    AlertDialog(
        onDismissRequest = {
            if (downloadState !is DownloadState.Downloading) {
                AppInAppUpdater.resetDownloadState()
                onDismiss()
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "NEW UPDATE AVAILABLE!",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Version ${updateInfo.latestVersionName}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column {
                Text(
                    text = "A new version of Smart Parking Tracker is ready with new features and updates.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (updateInfo.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "What's New:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = updateInfo.releaseNotes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // LIVE IN-DIALOG DOWNLOAD PROGRESS BAR
                when (val state = downloadState) {
                    is DownloadState.Downloading -> {
                        val percentage = (state.progress * 100).toInt()
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading APK...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "$percentage%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { state.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            )
                        }
                    }

                    is DownloadState.Downloaded -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFE8F5E9), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF00C853),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "APK Download Complete (100%). Ready to Install!",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32)
                            )
                        }
                    }

                    is DownloadState.Error -> {
                        Text(
                            text = "Error: ${state.message}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    DownloadState.Idle -> {}
                }
            }
        },
        confirmButton = {
            when (val state = downloadState) {
                is DownloadState.Downloaded -> {
                    Button(
                        onClick = {
                            AppInAppUpdater.promptApkInstallation(context, state.apkFile)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("INSTALL NOW", fontWeight = FontWeight.Bold)
                    }
                }

                is DownloadState.Downloading -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("DOWNLOADING...", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            AppInAppUpdater.startApkDownload(context, updateInfo.apkUrl)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("UPDATE NOW", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (downloadState !is DownloadState.Downloading) {
                TextButton(
                    onClick = {
                        AppInAppUpdater.resetDownloadState()
                        onDismiss()
                    }
                ) {
                    Text("Later")
                }
            }
        }
    )
}