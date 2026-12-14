package com.example.ciudadanoapp.view.auth.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AuthColors {
    val BlueDark = Color(0xFF1E3A8A)
    val BlueMedium = Color(0xFF1E40AF)
    val BlueBorderDark = Color(0xFF003466)
    val AccentCyan = Color(0xFF018FC3)
    val AccentCyanHover = Color(0xFF0176A8)
    val Placeholder = Color(0xFF7F9CB9)
    val TextPrimary = Color(0xFF111827)
    val TextSecondary = Color(0xFF4B5563)
    val InputBackground = Color(0x0D1E3A8A)
    val White = Color.White
    val ScreenGradientStart = Color(0xFFF3F4F6)
    val ScreenGradientEnd = Color(0xFFE5E7EB)
    val HeaderIconBackground = Color(0x1AFFFFFF)
    val HeaderIconBorder = Color(0x33FFFFFF)

    val BannerGradient = Brush.linearGradient(
        colors = listOf(BlueDark, BlueMedium)
    )
    val PrimaryButtonGradient = Brush.horizontalGradient(
        colors = listOf(BlueDark, BlueMedium)
    )
    val ScreenBackgroundGradient = Brush.linearGradient(
        colors = listOf(ScreenGradientStart, ScreenGradientEnd)
    )
}

object AuthDimens {
    val CardCornerRadius = 20.dp
    val CardWidth = 412.dp
    val CardMinHeight = 750.dp
    val BannerHeight = 166.dp
    val FormHorizontalPadding = 35.dp
    val FormTopPadding = 60.dp
    val FormBottomPadding = 32.dp
    val FieldHeight = 56.dp
    val ButtonHeight = 61.dp
    val FieldCornerRadius = 40.dp
    val BorderWidth = 3.dp
    val FieldSpacing = 24.dp
    val TitleBottomSpacing = 32.dp
    val LabelIconSize = 20.dp
    val HeaderShieldSize = 64.dp
    val HeaderShieldPadding = 16.dp
}

object AuthTypography {
    val HeaderTitle = 18.sp
    val ScreenTitle = 28.sp
    val Label = 18.sp
    val Input = 16.sp
    val Button = 18.sp
    val Link = 14.sp
}
