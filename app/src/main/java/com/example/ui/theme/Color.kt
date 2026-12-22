package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Core Brand & Light Utility Palette
val EmeraldPrimary = Color(0xFF0D7A5F)
val EmeraldPrimaryDark = Color(0xFF095945)
val EmeraldContainer = Color(0xFFDDF5EC)
val OnEmeraldContainer = Color(0xFF06382B)

val MintSecondary = Color(0xFF2D6A5B)
val MintSecondaryContainer = Color(0xFFE7F2EE)
val OnMintSecondaryContainer = Color(0xFF15382F)

val WhatsAppGreen = Color(0xFF16A34A)
val WhatsAppGreenContainer = Color(0xFFECFDF5)
val OnWhatsAppGreenContainer = Color(0xFF14532D)

val WarningAmber = Color(0xFFD97706)
val WarningAmberContainer = Color(0xFFFFFBEB)
val OnWarningAmberContainer = Color(0xFF78350F)

val BlockedCrimson = Color(0xFFDC2626)
val BlockedCrimsonContainer = Color(0xFFFEF2F2)
val OnBlockedCrimsonContainer = Color(0xFF7F1D1D)

val SurfaceCanvas = Color(0xFFF6F8F7)
val SurfaceCard = Color(0xFFFFFFFF)
val SurfaceMuted = Color(0xFFEEF3F1)
val OutlineSubtle = Color(0xFFE0E8E5)
val OutlineStrong = Color(0xFFC7D5D0)

val InkPrimary = Color(0xFF111C18)
val InkSecondary = Color(0xFF52635D)
val InkTertiary = Color(0xFF748780)

val MobileDataBlue = Color(0xFF0284C7)
val MobileDataBlueBg = Color(0xFFF0F9FF)
val WifiTeal = Color(0xFF0D9488)
val WifiTealBg = Color(0xFFF0FDFA)

@Immutable
data class NetGuardExtraColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val blocked: Color,
    val blockedContainer: Color,
    val onBlockedContainer: Color,
    val mobileAccent: Color,
    val mobileContainer: Color,
    val wifiAccent: Color,
    val wifiContainer: Color,
    val cardBorder: Color,
    val gaugeTrack: Color
)

val LightNetGuardExtraColors = NetGuardExtraColors(
    success = WhatsAppGreen,
    successContainer = WhatsAppGreenContainer,
    onSuccessContainer = OnWhatsAppGreenContainer,
    warning = WarningAmber,
    warningContainer = WarningAmberContainer,
    onWarningContainer = OnWarningAmberContainer,
    blocked = BlockedCrimson,
    blockedContainer = BlockedCrimsonContainer,
    onBlockedContainer = OnBlockedCrimsonContainer,
    mobileAccent = MobileDataBlue,
    mobileContainer = MobileDataBlueBg,
    wifiAccent = WifiTeal,
    wifiContainer = WifiTealBg,
    cardBorder = OutlineSubtle,
    gaugeTrack = SurfaceMuted
)

val LocalNetGuardColors = staticCompositionLocalOf { LightNetGuardExtraColors }
