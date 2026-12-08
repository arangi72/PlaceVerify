package `in`.cloudignite.placeverify.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

// Executive Sapphire, Royal Indigo & Emerald Teal Palette for PlaceVerify

// Light Theme Tokens
val IndigoPrimaryLight = Color(0xFF25388D)
val OnIndigoPrimaryLight = Color(0xFFFFFFFF)
val IndigoPrimaryContainerLight = Color(0xFFE0E5FF)
val OnIndigoPrimaryContainerLight = Color(0xFF091652)

val TealSecondaryLight = Color(0xFF0B7A6E)
val OnTealSecondaryLight = Color(0xFFFFFFFF)
val TealSecondaryContainerLight = Color(0xFFC8F5EE)
val OnTealSecondaryContainerLight = Color(0xFF002B25)

val AmberTertiaryLight = Color(0xFFB45309)
val OnAmberTertiaryLight = Color(0xFFFFFFFF)
val AmberTertiaryContainerLight = Color(0xFFFEF3C7)
val OnAmberTertiaryContainerLight = Color(0xFF3B1900)

val BackgroundLight = Color(0xFFF4F6FB)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFE8ECF7)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFF94A3B8)
val OutlineVariantLight = Color(0xFFDCE2F0)

// Dark Theme Tokens (Obsidian Midnight & Luminous Sapphire)
val IndigoPrimaryDark = Color(0xFF93ADFF)
val OnIndigoPrimaryDark = Color(0xFF07195E)
val IndigoPrimaryContainerDark = Color(0xFF1F327A)
val OnIndigoPrimaryContainerDark = Color(0xFFE0E5FF)

val TealSecondaryDark = Color(0xFF4FD8C6)
val OnTealSecondaryDark = Color(0xFF003730)
val TealSecondaryContainerDark = Color(0xFF005147)
val OnTealSecondaryContainerDark = Color(0xFFA7F7EB)

val AmberTertiaryDark = Color(0xFFFBBF24)
val OnAmberTertiaryDark = Color(0xFF452400)
val AmberTertiaryContainerDark = Color(0xFF633600)
val OnAmberTertiaryContainerDark = Color(0xFFFEF3C7)

val BackgroundDark = Color(0xFF0A0E17)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF121826)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF1E273B)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF64748B)
val OutlineVariantDark = Color(0xFF28334D)

// Semantic Status & Accent Colors
val VerifiedGreen = Color(0xFF10B981)
val VerifiedGreenDark = Color(0xFF059669)
val VerifiedGreenContainer = Color(0xFFD1FAE5)
val PendingAmber = Color(0xFFF59E0B)
val PendingAmberDark = Color(0xFFD97706)
val PendingAmberContainer = Color(0xFFFEF3C7)
val UrgentRed = Color(0xFFEF4444)
val UrgentRedDark = Color(0xFFDC2626)
val UrgentRedContainer = Color(0xFFFEE2E2)

val RoyalViolet = Color(0xFF6366F1)
val DeepSapphire = Color(0xFF1E293B)
val ElectricCyan = Color(0xFF06B6D4)

// Premium Brand Gradients
val HeroBannerGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF172554),
        Color(0xFF1E3A8A),
        Color(0xFF0F766E)
    ),
    start = Offset(0f, 0f),
    end = Offset(900f, 500f)
)

val AiSparkleGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF4F46E5),
        Color(0xFF7C3AED),
        Color(0xFF0D9488)
    )
)

// Distinctive Avatar Gradient Pairs for Companies
private val AvatarGradients = listOf(
    listOf(Color(0xFF2563EB), Color(0xFF1D4ED8)), // Royal Blue (Atlassian, Meta)
    listOf(Color(0xFF4F46E5), Color(0xFF7C3AED)), // Indigo Violet (Stripe, Razorpay)
    listOf(Color(0xFF0D9488), Color(0xFF047857)), // Emerald Teal (Google, Nvidia)
    listOf(Color(0xFF0284C7), Color(0xFF0369A1)), // Ocean Cyan (Microsoft, Qualcomm)
    listOf(Color(0xFFD97706), Color(0xFFB45309)), // Executive Amber (Amazon)
    listOf(Color(0xFFE11D48), Color(0xFFBE123C))  // Crimson Rose (Adobe, Netflix)
)

fun companyGradientBrush(companyName: String): Brush {
    val normalized = companyName.trim().lowercase()
    val colors = when {
        "atlassian" in normalized -> listOf(Color(0xFF0052CC), Color(0xFF2684FF))
        "stripe" in normalized -> listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))
        "google" in normalized -> listOf(Color(0xFF1D4ED8), Color(0xFF0D9488))
        "microsoft" in normalized -> listOf(Color(0xFF0284C7), Color(0xFF2563EB))
        "qualcomm" in normalized -> listOf(Color(0xFF1E3A8A), Color(0xFF0369A1))
        "razorpay" in normalized -> listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6))
        else -> {
            val idx = abs(normalized.hashCode()) % AvatarGradients.size
            AvatarGradients[idx]
        }
    }
    return Brush.linearGradient(
        colors = colors,
        start = Offset(0f, 0f),
        end = Offset(140f, 140f)
    )
}
