package com.vintagelab.camera.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vintagelab.camera.R
import com.vintagelab.camera.capture.BoostMode
import com.vintagelab.camera.capture.FlashGel
import com.vintagelab.camera.capture.FrameGeometry
import com.vintagelab.camera.capture.MultiMode
import com.vintagelab.camera.capture.MultiShotRules
import com.vintagelab.camera.looks.AspectRatio
import com.vintagelab.camera.looks.FrameId
import com.vintagelab.camera.looks.PrismMode
import com.vintagelab.camera.ui.icons.VlIcons
import com.vintagelab.camera.ui.theme.PlexMono
import com.vintagelab.camera.ui.theme.VlColors
import com.vintagelab.camera.video.RecordingPhase
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Studio palette: pure black chrome around a dark rounded viewfinder card. */
object StudioColors {
    val Black = Color.Black
    val Card = Color(0xFF151515)
    val Chip = Color(0xFF262626)
    val ChipPressed = Color(0xFF333333)
    val Sheet = Color(0xFF1B1B1B)
    val Tile = Color(0xFF2B2B2B)
    val White = Color.White
    val Muted = Color(0xFF8E8E93)
    val Disabled = Color(0xFF4A4A4A)
    val Tag = Color(0xFF0B5CD5)
    val Led = Color(0xFFFF4A2E)
    val ProGradient = Brush.horizontalGradient(listOf(Color(0xFF1F5FD6), Color(0xFF6A4FC4), Color(0xFFE0533A)))
}

private val busyPhases = setOf(RecordingPhase.Starting, RecordingPhase.Recording, RecordingPhase.Stopping)

/**
 * Portrait camera, studio layout: viewfinder card, tool row, shutter row.
 * [viewfinder] is the live viewfinder, or a placeholder while the camera permission is missing.
 */
@Composable
fun StudioLayout(
    s: CameraUiState,
    onIntent: (CameraIntent) -> Unit,
    nav: CameraNav,
    openLastShot: () -> Unit,
    interactive: Boolean = true,
    viewfinder: @Composable (Modifier) -> Unit,
) {
    var picker by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val recordingBusy = s.recording.phase in busyPhases
    Box(Modifier.fillMaxSize().background(StudioColors.Black)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // Viewfinder card.
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp)
                    .clip(RoundedCornerShape(28.dp)).background(StudioColors.Card),
            ) {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(36.dp))
                    viewfinder(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp))
                    StudioChips(s, onIntent, interactive, Modifier.fillMaxWidth().height(64.dp))
                }
                RoundIconButton(VlIcons.MoreH, stringResource(R.string.cd_settings), enabled = interactive, background = Color.Transparent,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) { settings = true }
                MultiShotChip(s, onIntent, Modifier.align(Alignment.TopStart).padding(12.dp))
            }
            // Tool row.
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolIcon(VlIcons.Import, stringResource(R.string.menu_import), enabled = interactive) { nav.onImport() }
                MultiShotMenu(s, onIntent, interactive)
                if (interactive) TimerButton(s, onIntent) else ToolIcon(VlIcons.Timer, stringResource(R.string.cd_timer), enabled = false) {}
                if (interactive) FlashButton(s, onIntent) else ToolIcon(VlIcons.FlashOff, stringResource(R.string.cd_flash), enabled = false) {}
                ToolIcon(
                    VlIcons.LensSwitch, stringResource(R.string.cd_lens_switch),
                    enabled = interactive && s.caps.hasFront && s.caps.hasBack && CameraRules.lensRatioEnabled(s),
                ) { onIntent(CameraIntent.ToggleLens) }
            }
            // Shutter row: last shot | shutter | camera picker.
            Box(Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 24.dp)) {
                Box(Modifier.align(Alignment.CenterStart)) {
                    if (interactive) LastShotThumbnail(s, openLastShot) { onIntent(CameraIntent.LastShotUnavailable) }
                }
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    ShutterButton(s, 84.dp, if (interactive) onIntent else { _ -> })
                    if (s.mode == CameraMode.Video) Spacer(Modifier.height(18.dp)) else DevelopingLabelSimple(s)
                }
                val current = s.looks.firstOrNull { it.id == s.lookId }
                val pickerCd = stringResource(R.string.cd_open_picker, lookName(current))
                Column(
                    Modifier.align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = interactive && !recordingBusy, role = Role.Button) { picker = true }
                        .semantics { contentDescription = pickerCd }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CameraBody(s.lookId, video = s.mode == CameraMode.Video, modifier = Modifier.size(76.dp, 58.dp))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(40.dp, 20.dp).clip(CircleShape).background(StudioColors.Chip), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(16.dp, 2.dp).clip(CircleShape).background(StudioColors.White))
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = picker && interactive,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            CameraPickerScreen(s, onIntent, nav, onClose = { picker = false }, onSettings = { settings = true })
        }
        if (settings && interactive) StudioSettingsSheet(s, onIntent, nav, onClose = { settings = false })
    }
}

/** Zoom, shuffle and boost chips under the viewfinder. */
@Composable
private fun StudioChips(s: CameraUiState, onIntent: (CameraIntent) -> Unit, interactive: Boolean, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        if (!interactive) return@Row
        val current = s.looks.firstOrNull { it.id == s.lookId }
        if (current?.hasRandomFx == true) ShuffleButton(onIntent, Modifier)
        ZoomPill({ s.zoomRatio }, s, onIntent, Modifier)
        if (s.mode == CameraMode.Photo && s.multiMode == MultiMode.None) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(StudioColors.Chip), contentAlignment = Alignment.Center) { BoostButton(s, onIntent) }
        }
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, cd: String, enabled: Boolean = true, tint: Color = StudioColors.White, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) tint else StudioColors.Disabled, modifier = Modifier.size(26.dp)) }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector, cd: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    background: Color = StudioColors.Chip, size: Dp = 48.dp, onClick: () -> Unit,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) StudioColors.White else StudioColors.Disabled, modifier = Modifier.size(24.dp)) }
}

/** Double exposure, half-frame and grid behind one tool icon (photo only). */
@Composable
private fun MultiShotMenu(s: CameraUiState, onIntent: (CameraIntent) -> Unit, interactive: Boolean) {
    var open by remember { mutableStateOf(false) }
    val on = stringResource(R.string.toggle_on)
    val off = stringResource(R.string.toggle_off)
    val armed = s.multiMode != MultiMode.None
    Box {
        ToolIcon(
            VlIcons.Layers, stringResource(R.string.menu_double_exposure), enabled = interactive && s.mode == CameraMode.Photo,
            tint = if (armed) VlColors.Amber else StudioColors.White,
        ) { open = true }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            val canChange = MultiShotRules.canChangeMode(s.multi)
            listOf(
                Triple(R.string.menu_double_exposure, MultiMode.Double, CameraIntent.ToggleDoubleExposure),
                Triple(R.string.menu_half_frame, MultiMode.Half, CameraIntent.ToggleHalfFrame),
                Triple(R.string.menu_grid, MultiMode.Grid4, CameraIntent.ToggleGrid),
            ).forEach { (label, mode, intent) ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_toggle_state, stringResource(label), if (s.multiMode == mode) on else off)) },
                    enabled = canChange,
                    onClick = { onIntent(intent); open = false },
                )
            }
        }
    }
}

/**
 * Original camera-body illustration for a look: a body, a top plate and a lens whose glass shows the
 * look's swatch. Video looks get a camcorder body with a side grip.
 */
@Composable
fun CameraBody(lookId: String, video: Boolean, modifier: Modifier = Modifier) {
    val tint = bodyTint(lookId)
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dark = Color(0xFF1C1C1C)
            if (video) {
                drawRoundRect(tint, Offset(w * 0.04f, h * 0.18f), Size(w * 0.70f, h * 0.70f), CornerRadius(h * 0.14f))
                drawRoundRect(dark, Offset(w * 0.70f, h * 0.30f), Size(w * 0.26f, h * 0.46f), CornerRadius(h * 0.08f))
                drawRoundRect(dark, Offset(w * 0.12f, h * 0.06f), Size(w * 0.30f, h * 0.16f), CornerRadius(h * 0.05f))
                drawCircle(Color(0xFFE5484D), h * 0.05f, Offset(w * 0.62f, h * 0.30f))
            } else {
                drawRoundRect(dark, Offset(w * 0.14f, h * 0.04f), Size(w * 0.22f, h * 0.14f), CornerRadius(h * 0.04f))
                drawRoundRect(tint, Offset(0f, h * 0.14f), Size(w, h * 0.80f), CornerRadius(h * 0.14f))
                drawRect(dark.copy(alpha = 0.85f), Offset(0f, h * 0.42f), Size(w, h * 0.34f))
                drawRoundRect(Color(0xFF9FC6E8), Offset(w * 0.70f, h * 0.22f), Size(w * 0.20f, h * 0.14f), CornerRadius(h * 0.03f))
            }
            val c = if (video) Offset(w * 0.39f, h * 0.53f) else Offset(w * 0.50f, h * 0.56f)
            drawCircle(Color(0xFF0E0E0E), h * 0.36f, c)
            drawCircle(Color(0xFF3A3A3A), h * 0.36f, c, style = Stroke(h * 0.04f))
        }
        val lensD = 0.46f
        val cx = if (video) 0.39f else 0.50f
        BoxWithLens(lookId, cx, if (video) 0.53f else 0.56f, lensD)
    }
}

@Composable
private fun BoxWithLens(lookId: String, cx: Float, cy: Float, d: Float) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val dia = h * d
        LookSwatch(
            lookId,
            Modifier.offset(x = maxWidth * cx - dia / 2, y = h * cy - dia / 2).size(dia).clip(CircleShape)
                .border(1.dp, Color(0x55FFFFFF), CircleShape),
        )
    }
}

/** A stable body colour per look: silver, black, cream or colour bodies. */
private fun bodyTint(lookId: String): Color {
    val palette = listOf(
        Color(0xFFD8D8D6), Color(0xFF3A3A3C), Color(0xFFE9DFC8), Color(0xFFB9C4CC),
        Color(0xFFDA7B3C), Color(0xFF7FB77E), Color(0xFFC9A97A), Color(0xFF5C6E8C),
    )
    return palette[Math.floorMod(lookId.hashCode(), palette.size)]
}

/** Full-screen camera picker: Pro banner, Video / Photo / Option rows. */
@Composable
private fun CameraPickerScreen(s: CameraUiState, onIntent: (CameraIntent) -> Unit, nav: CameraNav, onClose: () -> Unit, onSettings: () -> Unit) {
    BackHandler(onBack = onClose)
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(closing) { if (closing) { delay(250); closing = false; onClose(); nav.onStartShooting() } }
    val videoLooks = if (s.mode == CameraMode.Video) s.looks else s.otherLooks
    val photoLooks = if (s.mode == CameraMode.Photo) s.looks else s.otherLooks
    val enabled = s.recording.phase !in busyPhases
    val pick: (String) -> Unit = { id -> onIntent(CameraIntent.PickLook(id)); closing = true }
    Box(
        Modifier.fillMaxSize().background(StudioColors.Black).clickable(remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (nav.showProBanner && nav.proVisible) ProBanner(nav, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp))
            Spacer(Modifier.height(if (nav.showProBanner && nav.proVisible) 20.dp else 12.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                RoundIconButton(VlIcons.Menu, stringResource(R.string.cd_settings), onClick = onSettings)
            }
            Section(stringResource(R.string.picker_video)) {
                LookRow(videoLooks, s.lookId, video = true, enabled = enabled, onPick = pick)
            }
            Section(stringResource(R.string.picker_photo)) {
                LookRow(photoLooks, s.lookId, video = false, enabled = enabled, onPick = pick)
            }
            Section(stringResource(R.string.picker_option)) { OptionRow(s, onIntent) }
            Spacer(Modifier.height(96.dp))
        }
        RoundIconButton(
            VlIcons.Chevron, stringResource(R.string.cd_close_picker), size = 64.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 16.dp),
            onClick = { onClose(); nav.onStartShooting() },
        )
    }
}

@Composable
private fun ProBanner(nav: CameraNav, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(20.dp)).background(StudioColors.ProGradient)
            .clickable(role = Role.Button) { nav.onPro() }.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
            Text("★", color = StudioColors.White, fontSize = 17.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name) + " " + stringResource(R.string.picker_pro_title),
                color = StudioColors.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
            Text(
                stringResource(if (nav.pro) R.string.picker_pro_active else R.string.picker_pro_body),
                color = StudioColors.White.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = 2, lineHeight = 15.sp,
            )
        }
        Icon(VlIcons.Chevron, null, tint = StudioColors.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp).rotate(-90f))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            title, color = StudioColors.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp).clip(RoundedCornerShape(8.dp)).background(StudioColors.Tag).padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        content()
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(Color(0xFF2A2A2A)))
    }
}

/** Cameras in rows of [LOOKS_PER_ROW]: extra ones wrap to the next row instead of scrolling sideways. */
@Composable
private fun LookRow(looks: List<LookUi>, selectedId: String, video: Boolean, enabled: Boolean, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        looks.chunked(LOOKS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { look -> LookCell(look, look.id == selectedId, video, enabled, onPick, Modifier.weight(1f)) }
                repeat(LOOKS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val LOOKS_PER_ROW = 4

@Composable
private fun LookCell(look: LookUi, selected: Boolean, video: Boolean, enabled: Boolean, onPick: (String) -> Unit, modifier: Modifier) {
    val name = lookName(look)
    val cd = stringResource(if (look.locked) R.string.cd_look_locked else R.string.cd_look_suffix, name)
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .selectable(selected, enabled = enabled, role = Role.RadioButton) { onPick(look.id) }
            .semantics { contentDescription = cd }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            CameraBody(look.id, video, Modifier.size(56.dp, 43.dp))
            if (look.locked) {
                Text(
                    stringResource(R.string.look_pro_badge), color = StudioColors.White, fontSize = 7.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart).clip(CircleShape).background(StudioColors.Tag).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) StudioColors.Black else StudioColors.White,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .background(if (selected) StudioColors.White else Color.Transparent).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Accessories: flash gels, prism lenses, then frame, date stamp and multi-shot toggles. */
@Composable
private fun OptionRow(s: CameraUiState, onIntent: (CameraIntent) -> Unit) {
    val photo = s.mode == CameraMode.Photo
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(FlashGel.RED, FlashGel.WARM, FlashGel.BLUE, FlashGel.GREEN).forEach { gel ->
            val sel = s.flashGel == gel
            OptionDisc(stringResource(R.string.cd_gel, stringResource(gelName(gel))), sel, enabled = photo,
                onClick = { onIntent(CameraIntent.SetFlashGel(if (sel) FlashGel.NONE else gel)) }) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Color(gel.r, gel.g, gel.b)
                    drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0.35f), Color.Black), center = Offset(size.width * 0.4f, size.height * 0.4f), radius = size.width * 0.7f))
                }
            }
        }
        listOf(PrismMode.SPLIT, PrismMode.TRI, PrismMode.HALO).forEach { m ->
            val sel = s.prism == m
            OptionDisc(stringResource(R.string.cd_prism_mode, stringResource(prismName(m))), sel, enabled = photo,
                onClick = { onIntent(CameraIntent.SetPrism(if (sel) PrismMode.OFF else m)) }) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF6B3FA0), Color(0xFF1A1030)), radius = size.width * 0.6f))
                    val r = size.width * 0.07f
                    val c = Offset(size.width / 2, size.height / 2)
                    when (m) {
                        PrismMode.SPLIT -> { drawCircle(Color.White, r, c.copy(x = c.x - r * 1.6f)); drawCircle(Color.White, r, c.copy(x = c.x + r * 1.6f)) }
                        PrismMode.TRI -> for (i in 0 until 3) {
                            val a = Math.toRadians(90.0 + i * 120.0)
                            drawCircle(Color.White, r, Offset(c.x + (r * 2.2f * Math.cos(a)).toFloat(), c.y - (r * 2.2f * Math.sin(a)).toFloat()))
                        }
                        else -> { drawCircle(Color.White, r, c); drawCircle(Color.White.copy(alpha = 0.7f), r * 3f, c, style = Stroke(r * 0.6f)) }
                    }
                }
            }
        }
        val (frameIcon, frameName) = frameIconAndName(s.frame)
        OptionGlyph(frameIcon, stringResource(R.string.cd_frame) + ": " + stringResource(frameName), s.frame != FrameId.NONE, enabled = photo && CameraRules.frameEnabled(s)) {
            onIntent(CameraIntent.SetFrame(CameraRules.nextFrame(s.frame, half = MultiShotRules.skipsForcedFrames(s.multi))))
        }
        OptionGlyph(VlIcons.DateStamp, stringResource(R.string.cd_date_stamp), s.dateStamp, enabled = photo) { onIntent(CameraIntent.ToggleDateStamp) }
        OptionGlyph(VlIcons.Layers, stringResource(R.string.menu_double_exposure), s.multiMode == MultiMode.Double, enabled = photo && MultiShotRules.canChangeMode(s.multi)) {
            onIntent(CameraIntent.ToggleDoubleExposure)
        }
    }
}

@Composable
private fun OptionDisc(cd: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, art: @Composable () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) StudioColors.White else Color(0xFF3A3A3A), CircleShape)
            .selectable(selected, enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = cd }
            .padding(if (selected) 4.dp else 2.dp).clip(CircleShape),
    ) {
        art()
        if (!enabled) Box(Modifier.fillMaxSize().background(Color(0x99000000)))
    }
}

@Composable
private fun OptionGlyph(icon: ImageVector, cd: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(if (on) StudioColors.White else StudioColors.Chip)
            .selectable(on, enabled = enabled, role = Role.Switch, onClick = onClick).semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = when { !enabled -> StudioColors.Disabled; on -> StudioColors.Black; else -> StudioColors.White }, modifier = Modifier.size(20.dp))
    }
}

/** Settings sheet: ratio, timestamp, frame, Night/HDR, then the app's other places. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioSettingsSheet(s: CameraUiState, onIntent: (CameraIntent) -> Unit, nav: CameraNav, onClose: () -> Unit) {
    val title = stringResource(R.string.cd_settings)
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = StudioColors.Sheet, contentColor = StudioColors.White,
        modifier = Modifier.semantics { paneTitle = title },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            val photo = s.mode == CameraMode.Photo
            SheetTitle(stringResource(R.string.settings_ratio))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AspectRatio.entries.forEach { r ->
                    val label = when (r) {
                        AspectRatio.R4_3 -> R.string.label_ratio_4_3
                        AspectRatio.R1_1 -> R.string.label_ratio_1_1
                        AspectRatio.R16_9 -> R.string.label_ratio_16_9
                    }
                    SettingTile(s.ratio == r, enabled = photo && CameraRules.ratioEnabled(s), onClick = { onIntent(CameraIntent.SetRatio(r)) }) {
                        Text(stringResource(label), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (!photo) Hint(stringResource(R.string.settings_ratio_video))
            Divider()

            SheetTitle(stringResource(R.string.settings_timestamp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingTile(!s.dateStamp, enabled = photo, onClick = { if (s.dateStamp) onIntent(CameraIntent.ToggleDateStamp) }) {
                    Text("⊘", fontSize = 19.sp)
                }
                SettingTile(s.dateStamp, enabled = photo, wide = true, onClick = { if (!s.dateStamp) onIntent(CameraIntent.ToggleDateStamp) }) {
                    val d = LocalDate.now()
                    Text(
                        "${d.monthValue} ${"%02d".format(d.dayOfMonth)} '${"%02d".format(d.year % 100)}",
                        color = StudioColors.Led, fontFamily = PlexMono, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Hint(stringResource(R.string.settings_timestamp_hint))
            Divider()

            if (photo) {
                SheetTitle(stringResource(R.string.settings_frame))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val half = MultiShotRules.skipsForcedFrames(s.multi)
                    FrameId.entries.filter { !half || FrameGeometry.forcedAspect(it, true) == null }.forEach { f ->
                        val (icon, name) = frameIconAndName(f)
                        SettingPill(stringResource(name), icon, s.frame == f, enabled = CameraRules.frameEnabled(s)) { onIntent(CameraIntent.SetFrame(f)) }
                    }
                }
                Divider()

                SheetTitle(stringResource(R.string.settings_boost))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BoostMode.OFF to R.string.state_boost_off, BoostMode.NIGHT to R.string.state_boost_night, BoostMode.HDR to R.string.state_boost_hdr)
                        .forEach { (mode, label) ->
                            SettingPill(stringResource(label), null, s.boost == mode, enabled = CameraRules.boostEnabled(s)) {
                                // Only a cycle intent exists: step until the wanted mode.
                                val steps = Math.floorMod(mode.ordinal - s.boost.ordinal, BoostMode.entries.size)
                                repeat(steps) { onIntent(CameraIntent.CycleBoost) }
                            }
                        }
                }
                Divider()
            }

            SheetTitle(stringResource(R.string.settings_more))
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.menu_keep_negatives), fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    s.keepNegatives, onCheckedChange = { onIntent(CameraIntent.ToggleKeepNegatives) },
                    colors = SwitchDefaults.colors(checkedTrackColor = StudioColors.Tag),
                )
            }
            LinkRow(stringResource(R.string.menu_gallery)) { onClose(); nav.onGallery(null) }
            LinkRow(stringResource(R.string.menu_import)) { onClose(); nav.onImport() }
            if (nav.proVisible) LinkRow(stringResource(if (nav.pro) R.string.menu_pro_active else R.string.menu_pro), color = VlColors.Amber) { onClose(); nav.onPro() }
            nav.onPrivacy?.let { p -> LinkRow(stringResource(R.string.menu_privacy)) { onClose(); p() } }
            nav.onPrivacyPolicy?.let { p -> LinkRow(stringResource(R.string.menu_privacy_policy)) { onClose(); p() } }
            nav.onContact?.let { c -> LinkRow(stringResource(R.string.menu_contact)) { onClose(); c() } }
            LinkRow(stringResource(R.string.menu_licenses)) { onClose(); nav.onLicenses() }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = StudioColors.White, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
}

@Composable
private fun Hint(text: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 12.sp, color = StudioColors.Muted)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color(0xFF2E2E2E)))
}

@Composable
private fun SettingTile(selected: Boolean, enabled: Boolean, wide: Boolean = false, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box {
        Box(
            Modifier.size(if (wide) 112.dp else 72.dp, 48.dp).clip(RoundedCornerShape(12.dp)).background(StudioColors.Tile)
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (enabled) StudioColors.White else StudioColors.Disabled,
            ) { content() }
        }
        if (selected) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 5.dp).size(20.dp).clip(CircleShape).background(StudioColors.White)
                    .border(2.dp, StudioColors.Sheet, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(VlIcons.Check, null, tint = StudioColors.Black, modifier = Modifier.size(13.dp)) }
        }
    }
}

@Composable
private fun SettingPill(label: String, icon: ImageVector?, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val fg = when { !enabled -> StudioColors.Disabled; selected -> StudioColors.Black; else -> StudioColors.White }
    Row(
        Modifier.height(34.dp).clip(CircleShape).background(if (selected) StudioColors.White else StudioColors.Tile)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, color = fg, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun LinkRow(text: String, color: Color = StudioColors.White, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(44.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(text, fontSize = 14.sp, color = color)
    }
}
