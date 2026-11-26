package com.vintagelab.camera.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vintagelab.camera.R

/**
 * Camera permission. The camera chrome shows (inactive) behind a card that asks first; "Allow" opens the
 * system dialog, or the app's settings once Android will no longer ask. Nothing is requested before a tap.
 */
@Composable
fun PermissionGate(
    state: CameraUiState,
    onIntent: (CameraIntent) -> Unit,
    nav: CameraNav,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val permission = state.permission
    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val canAsk = context.findActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == true
        onIntent(CameraIntent.PermissionResult(ok, canAsk))
    }
    LaunchedEffect(Unit) { if (granted()) onIntent(CameraIntent.RefreshPermission(true)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onIntent(CameraIntent.RefreshPermission(granted())) }

    if (permission == PermissionState.Granted) {
        content()
        return
    }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    val denied = permission == PermissionState.PermanentlyDenied
    val allow: () -> Unit = {
        dismissed = false
        if (denied) {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } else {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
    val allowLabel = stringResource(if (denied) R.string.perm_card_settings else R.string.perm_card_allow)
    val offHint: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.perm_off_hint), color = StudioColors.Muted, fontSize = 16.sp)
            Spacer(Modifier.height(16.dp))
            PillButton(allowLabel, Modifier.sizeIn(minWidth = 140.dp), allow)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(StudioColors.Black)) {
        if (maxHeight > maxWidth && maxHeight.value >= 560f) {
            StudioLayout(state, onIntent, nav, openLastShot = {}, interactive = false) { mod ->
                Box(mod, contentAlignment = Alignment.Center) { if (dismissed) offHint(Modifier) }
            }
        } else if (dismissed) {
            offHint(Modifier.align(Alignment.Center))
        }
        if (!dismissed) {
            Box(
                Modifier.fillMaxSize().background(Color(0x66000000)).windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) { PermissionCard(denied, allowLabel, onDeny = { dismissed = true }, onAllow = allow) }
        }
    }
}

@Composable
private fun PermissionCard(denied: Boolean, allowLabel: String, onDeny: () -> Unit, onAllow: () -> Unit) {
    val title = stringResource(R.string.perm_card_title, stringResource(R.string.app_name))
    val shape = RoundedCornerShape(36.dp)
    Column(
        Modifier
            .padding(horizontal = 28.dp)
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF161616))
            .border(1.dp, Color(0xFF2C2C2C), shape)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .semantics { paneTitle = title },
    ) {
        CameraGlyph()
        Spacer(Modifier.height(20.dp))
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (denied) R.string.perm_card_denied_body else R.string.perm_card_body),
            color = StudioColors.Muted, fontSize = 16.sp, lineHeight = 22.sp,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton(stringResource(R.string.perm_dont_allow), Modifier.weight(1f), onDeny)
            PillButton(allowLabel, Modifier.weight(1f), onAllow)
        }
    }
}

/** Grey tile with a video-camera glyph and a small blue "permission" badge. */
@Composable
private fun CameraGlyph() {
    Box(Modifier.size(66.dp)) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(15.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFBDBDBD), Color(0xFF7C7C7C)))),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(32.dp, 22.dp)) {
                drawRoundRect(Color.White, size = Size(size.width * 0.66f, size.height), cornerRadius = CornerRadius(5.dp.toPx()))
                val p = Path().apply {
                    moveTo(size.width * 0.72f, size.height * 0.5f); lineTo(size.width, size.height * 0.12f); lineTo(size.width, size.height * 0.88f); close()
                }
                drawPath(p, Color.White)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(26.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1E7BF2)),
            contentAlignment = Alignment.Center,
        ) {
            // A small lock: body and shackle.
            Canvas(Modifier.size(12.dp, 14.dp)) {
                drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.45f), size = Size(size.width, size.height * 0.55f), cornerRadius = CornerRadius(2.dp.toPx()))
                drawArc(
                    Color.White, 180f, 180f, false,
                    topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.18f, 0f), size = Size(size.width * 0.64f, size.height * 0.7f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.8.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun PillButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF2C2C2C))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
