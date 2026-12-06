package com.prototype.browser.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.prototype.browser.core.ui.R
import com.prototype.browser.core.ui.theme.PrototypeSizes
import com.prototype.browser.core.ui.theme.PrototypeTheme

object PrototypeIcons {
    val Search = R.drawable.ic_search
    val Mic = R.drawable.ic_mic
    val Cam = R.drawable.ic_cam
    val Back = R.drawable.ic_back
    val Fwd = R.drawable.ic_fwd
    val Home = R.drawable.ic_home
    val Tabs = R.drawable.ic_tabs
    val Menu = R.drawable.ic_menu
    val Dl = R.drawable.ic_dl
    val Plus = R.drawable.ic_plus
    val X = R.drawable.ic_x
    val Shield = R.drawable.ic_shield
    val Flame = R.drawable.ic_flame
    val Term = R.drawable.ic_term
    val Gear = R.drawable.ic_gear
    val Sun = R.drawable.ic_sun
    val Moon = R.drawable.ic_moon
    val Mark = R.drawable.ic_mark
    val Hist = R.drawable.ic_hist
    val Share = R.drawable.ic_share
    val Lock = R.drawable.ic_lock
    val Globe = R.drawable.ic_globe
    val Trend = R.drawable.ic_trend
    val Clock = R.drawable.ic_clock
    val Fill = R.drawable.ic_fill
    val Check = R.drawable.ic_check
    val Mask = R.drawable.ic_mask
    val Chev = R.drawable.ic_chev
    val Play = R.drawable.ic_play
    val Pause = R.drawable.ic_pause
    val More = R.drawable.ic_more
    val Goog = R.drawable.ic_goog
    val Yt = R.drawable.ic_yt
    val Fb = R.drawable.ic_fb
    val Wiki = R.drawable.ic_wiki
    val News = R.drawable.ic_news
    val Maps = R.drawable.ic_maps
    val Mail = R.drawable.ic_mail
    val File = R.drawable.ic_file
    val Music = R.drawable.ic_music
    val Img = R.drawable.ic_img
    val Zip = R.drawable.ic_zip
    val Trash = R.drawable.ic_trash
    val Logo = R.drawable.ic_prototype_logo
}

@Composable
fun PrototypeIcon(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = PrototypeTheme.colors.text2,
    size: Dp = PrototypeSizes.iconSize,
) {
    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}
