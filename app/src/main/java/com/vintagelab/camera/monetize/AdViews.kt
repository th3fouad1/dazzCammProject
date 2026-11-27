package com.vintagelab.camera.monetize

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.vintagelab.camera.BuildConfig
import com.vintagelab.camera.R
import com.vintagelab.camera.ui.theme.VlColors

/** SPEC 4.2: standard anchored adaptive banner (about 50-60 dp on a phone), full width; AdMob picks the height for this width. */
@Composable
fun BannerAd(modifier: Modifier = Modifier, remoteUnitId: String = "") {
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }
    val size = remember(widthDp) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp) }
    val heightDp = with(density) { size.getHeightInPixels(context).toDp() }
    val unitId = com.vintagelab.camera.config.AdUnits.pick(remoteUnitId, BuildConfig.AD_BANNER, BuildConfig.TEST_ADS)
    val view = remember(size, unitId) {
        AdView(context).apply {
            adUnitId = unitId
            setAdSize(size)
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(view) { onDispose { view.destroy() } }
    AndroidView(factory = { view }, modifier = modifier.fillMaxWidth().height(heightDp))
}

/**
 * SPEC 4.2: a native ad in the gallery grid, laid out like Google's medium native template (icon, headline, advertiser and
 * stars, a 16:9 media view, body, full-width call-to-action button) in the app's colours, with the required "Ad" badge.
 */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> buildNativeView(ctx) },
        update = { v -> if (v.tag !== ad) { v.tag = ad; bind(v, ad) } },
        modifier = modifier.fillMaxWidth(),
    )
}

private fun Context.dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

private fun rounded(color: Int, radiusPx: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radiusPx.toFloat() }

private fun buildNativeView(ctx: Context): NativeAdView {
    val ink = VlColors.Ink.toArgb()
    val muted = VlColors.InkMuted.toArgb()
    val amber = VlColors.Amber.toArgb()
    val dark = VlColors.Bench.toArgb()
    val root = NativeAdView(ctx)
    val card = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), ctx.dp(12))
        background = rounded(VlColors.Raised.toArgb(), ctx.dp(12))
    }

    // Header: icon, headline, then "Ad" badge + advertiser + stars.
    val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val icon = ImageView(ctx).apply {
        id = R.id.native_icon
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        background = rounded(dark, ctx.dp(8))
    }
    header.addView(icon, LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40)).apply { marginEnd = ctx.dp(10) })
    val titles = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val headline = TextView(ctx).apply {
        id = R.id.native_headline
        setTextColor(ink); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f); typeface = Typeface.DEFAULT_BOLD
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }
    titles.addView(headline)
    val meta = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, ctx.dp(2), 0, 0) }
    val badge = TextView(ctx).apply {
        text = ctx.getString(R.string.ad_badge)
        setTextColor(dark); setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f); typeface = Typeface.DEFAULT_BOLD
        setPadding(ctx.dp(4), ctx.dp(1), ctx.dp(4), ctx.dp(1))
        background = rounded(amber, ctx.dp(3))
    }
    meta.addView(badge)
    val advertiser = TextView(ctx).apply {
        id = R.id.native_advertiser
        setTextColor(muted); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        setPadding(ctx.dp(6), 0, 0, 0)
    }
    meta.addView(advertiser, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    val stars = TextView(ctx).apply {
        id = R.id.native_stars
        setTextColor(amber); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setPadding(ctx.dp(6), 0, 0, 0)
    }
    meta.addView(stars)
    titles.addView(meta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    header.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    card.addView(header)

    // 16:9 media (image or video), full width.
    val media = MediaView(ctx).apply { id = R.id.native_media; setImageScaleType(ImageView.ScaleType.CENTER_CROP) }
    card.addView(media, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(180)).apply { topMargin = ctx.dp(10) })

    val body = TextView(ctx).apply {
        id = R.id.native_body
        setTextColor(muted); setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f); maxLines = 2; ellipsize = TextUtils.TruncateAt.END
    }
    card.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(8) })

    val cta = TextView(ctx).apply {
        id = R.id.native_cta
        setTextColor(dark); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f); typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER; maxLines = 1
        background = rounded(amber, ctx.dp(22))
    }
    card.addView(cta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(44)).apply { topMargin = ctx.dp(10) })

    root.addView(card, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    root.iconView = icon
    root.headlineView = headline
    root.advertiserView = advertiser
    root.starRatingView = stars
    root.mediaView = media
    root.bodyView = body
    root.callToActionView = cta
    return root
}

/** Whole stars out of five, e.g. 4.3 -> "★★★★☆". */
internal fun starText(rating: Double): String {
    val full = Math.round(rating.coerceIn(0.0, 5.0)).toInt()
    return "★".repeat(full) + "☆".repeat(5 - full)
}

private fun bind(v: NativeAdView, ad: NativeAd) {
    fun TextView.show(text: CharSequence?) { this.text = text; visibility = if (text.isNullOrBlank()) View.GONE else View.VISIBLE }
    (v.headlineView as TextView).text = ad.headline
    (v.bodyView as TextView).show(ad.body)
    (v.callToActionView as TextView).show(ad.callToAction)
    (v.advertiserView as TextView).show(ad.advertiser ?: ad.store)
    (v.starRatingView as TextView).show(ad.starRating?.takeIf { it > 0 }?.let(::starText))
    (v.iconView as ImageView).apply {
        val d = ad.icon?.drawable
        setImageDrawable(d)
        visibility = if (d == null) View.GONE else View.VISIBLE
    }
    v.setNativeAd(ad)
}
