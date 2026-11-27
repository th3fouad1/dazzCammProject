package com.vintagelab.camera.config

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.vintagelab.camera.BuildConfig
import com.vintagelab.camera.R

/**
 * Remote gates in front of the app: the Play-Store-only block, then a mandatory update (both full screen, no way past),
 * then the optional update offer (a dialog, once per launch). [content] is the app itself.
 */
@Composable
fun ConfigGates(app: AppConfig, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val installer = remember { installerOf(context) }
    val storeUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
    val ps = app.playStore
    if (ps.blocks(BuildConfig.DEBUG, installer)) {
        BlockScreen(
            title = ps.title.ifBlank { stringResource(R.string.store_only_title) },
            message = ps.message.ifBlank { stringResource(R.string.store_only_message) },
            button = ps.buttonText.ifBlank { stringResource(R.string.store_only_button) },
            onButton = { openUrl(context, ps.playStoreUrl.ifBlank { storeUrl }) },
        )
        return
    }
    val fu = app.forceUpdate
    val updateUrl = fu.updateUrl.ifBlank { storeUrl }
    val title = fu.title.ifBlank { stringResource(R.string.update_title) }
    val message = fu.message.ifBlank { stringResource(R.string.update_message) }
    val positive = fu.positiveButton.ifBlank { stringResource(R.string.update_now) }
    when (fu.kindFor(BuildConfig.VERSION_CODE)) {
        ForceUpdate.Kind.Mandatory -> {
            BlockScreen(title, message, positive) { openUrl(context, updateUrl) }
            return
        }
        ForceUpdate.Kind.Optional -> {
            content()
            var dismissed by rememberSaveable { mutableStateOf(false) }
            if (!dismissed) {
                AlertDialog(
                    onDismissRequest = { dismissed = true },
                    title = { Text(title) },
                    text = { Text(message) },
                    confirmButton = { TextButton(onClick = { dismissed = true; openUrl(context, updateUrl) }) { Text(positive) } },
                    dismissButton = {
                        TextButton(onClick = { dismissed = true }) { Text(fu.negativeButton.ifBlank { stringResource(R.string.update_later) }) }
                    },
                    properties = DialogProperties(dismissOnClickOutside = false),
                )
            }
        }
        ForceUpdate.Kind.None -> content()
    }
}

@Composable
private fun BlockScreen(title: String, message: String, button: String, onButton: () -> Unit) {
    val context = LocalContext.current
    BackHandler { (context as? android.app.Activity)?.finish() }
    Column(
        Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing).padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(message, color = Color(0xFFBBBBBB), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Button(onClick = onButton, modifier = Modifier.fillMaxWidth()) { Text(button) }
    }
}

private fun installerOf(context: Context): String? = runCatching {
    val pm = context.packageManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) pm.getInstallSourceInfo(context.packageName).installingPackageName
    else @Suppress("DEPRECATION") pm.getInstallerPackageName(context.packageName)
}.getOrNull()

fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { }
}
