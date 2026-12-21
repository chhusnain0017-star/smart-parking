package com.example.smartparking.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
            5
        }
    }

    fun getInstalledVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.4"
        } catch (e: Exception) {
            "1.4"
        }
    }

    suspend fun publishUpdateConfigToCloud() = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val updateData = hashMapOf(
                "versionCode" to 5,
                "versionName" to "1.4",
                "releaseNotes" to "Version 1.4: Multi-device live cloud sync & performance updates!",
                "apkUrl" to "https://taskflow.monster"
            )

            firestore.collection("app_config")
                .document("update")
                .set(updateData)
                .await()

            Log.d(TAG, "Published app update config v1.4 to Firestore successfully")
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
    AlertDialog(
        onDismissRequest = onDismiss,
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
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("UPDATE NOW", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        }
    )
}