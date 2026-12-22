package com.example.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.model.ConfidenceTier
import com.example.core.model.Kingdom
import com.example.core.model.SafetyLevel
import com.example.ui.theme.BrandBotanicalGreen
import com.example.ui.theme.BrandForestGreen
import com.example.ui.theme.BrandLightReflection
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CautionAmberContainer
import com.example.ui.theme.DarkCautionAmber
import com.example.ui.theme.DarkCautionAmberContainer
import com.example.ui.theme.DarkDangerCrimson
import com.example.ui.theme.DarkDangerCrimsonContainer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Refined NatureLens brand mark: circular camera lens with an integrated two-tone leaf.
 * Adapts ring contrast and vein cutout color cleanly to light and dark surfaces.
 */
@Composable
fun NatureLensLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    veinColor: Color = MaterialTheme.colorScheme.background,
    contentDescription: String? = "NatureLens logo"
) {
    val ringColor = if (darkTheme) BrandBotanicalGreen else BrandForestGreen
    val innerRimColor = if (darkTheme) {
        BrandForestGreen.copy(alpha = 0.85f)
    } else {
        BrandBotanicalGreen.copy(alpha = 0.55f)
    }
    val dotColor = if (darkTheme) BrandLightReflection else BrandBotanicalGreen

    val a11yModifier = if (contentDescription != null) {
        modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        modifier
    }

    Canvas(modifier = a11yModifier.size(size)) {
        val factor = this.size.minDimension / 512f
        scale(scaleX = factor, scaleY = factor, pivot = Offset.Zero) {
            drawCircle(
                color = ringColor,
                radius = 174f,
                center = Offset(256f, 256f),
                style = Stroke(width = 34f)
            )
            drawCircle(
                color = innerRimColor,
                radius = 142f,
                center = Offset(256f, 256f),
                style = Stroke(width = 7f)
            )
            drawCircle(
                color = dotColor,
                radius = 11f,
                center = Offset(158f, 158f)
            )

            val upperLeaf = Path().apply {
                moveTo(170f, 342f)
                cubicTo(158f, 242f, 224f, 158f, 344f, 166f)
                cubicTo(352f, 288f, 268f, 354f, 170f, 342f)
                close()
            }
            val lowerLeaf = Path().apply {
                moveTo(170f, 342f)
                cubicTo(240f, 272f, 294f, 218f, 344f, 166f)
                cubicTo(352f, 288f, 268f, 354f, 170f, 342f)
                close()
            }
            drawPath(path = upperLeaf, color = BrandForestGreen)
            drawPath(path = lowerLeaf, color = BrandBotanicalGreen)

            val midrib = Path().apply {
                moveTo(196f, 316f)
                quadraticTo(248f, 258f, 308f, 202f)
            }
            drawPath(
                path = midrib,
                color = veinColor,
                style = Stroke(width = 11f, cap = StrokeCap.Round)
            )
            drawLine(
                color = veinColor,
                start = Offset(236f, 274f),
                end = Offset(224f, 230f),
                strokeWidth = 8.5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = veinColor,
                start = Offset(262f, 248f),
                end = Offset(302f, 246f),
                strokeWidth = 8.5f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            androidx.compose.material3.TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Clean iOS-Settings-inspired grouped surface container with restrained hairline border.
 */
@Composable
fun GroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(content = content)
    }
}

@Composable
fun HairlineDivider(insetStart: Boolean = true) {
    HorizontalDivider(
        modifier = Modifier.padding(start = if (insetStart) 56.dp else 16.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
fun ConfidenceBadge(tier: ConfidenceTier, scorePercent: Int?, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val (bg, fg, icon) = when (tier) {
        ConfidenceTier.HIGH -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Outlined.CheckCircle
        )
        ConfidenceTier.MEDIUM -> Triple(
            if (isDark) DarkCautionAmberContainer else CautionAmberContainer,
            if (isDark) DarkCautionAmber else CautionAmber,
            Icons.Outlined.Info
        )
        ConfidenceTier.LOW -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Outlined.HelpOutline
        )
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(100.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(
                text = if (scorePercent != null && tier != ConfidenceTier.LOW) {
                    "${tier.label} · $scorePercent%"
                } else {
                    tier.label
                },
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun SafetyBanner(
    title: String,
    body: String,
    level: SafetyLevel,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val (bg, fg) = when (level) {
        SafetyLevel.WARNING -> Pair(
            if (isDark) DarkDangerCrimsonContainer else Color(0xFFFCE8E6),
            if (isDark) DarkDangerCrimson else Color(0xFFB3261E)
        )
        SafetyLevel.CAUTION -> Pair(
            if (isDark) DarkCautionAmberContainer else CautionAmberContainer,
            if (isDark) DarkCautionAmber else CautionAmber
        )
        else -> Pair(
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = title,
                tint = fg,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = fg
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@Composable
fun SpeciesImage(
    localPhotoPath: String?,
    imageUrl: String?,
    drawableKey: String?,
    kingdom: Kingdom,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val fallbackRes = when (drawableKey) {
        "insect" -> R.drawable.img_hero_insect_1797958182886
        "flora" -> R.drawable.img_hero_flora_1797958184347
        "botanical" -> R.drawable.img_hero_botanical_1797958182992
        else -> if (kingdom == Kingdom.INSECT) {
            R.drawable.img_hero_insect_1797958182886
        } else {
            R.drawable.img_hero_botanical_1797958182992
        }
    }

    when {
        !localPhotoPath.isNullOrBlank() && File(localPhotoPath).exists() -> {
            AsyncImage(
                model = File(localPhotoPath),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Crop
            )
        }
        !imageUrl.isNullOrBlank() -> {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                placeholder = painterResource(fallbackRes),
                error = painterResource(fallbackRes),
                modifier = modifier,
                contentScale = ContentScale.Crop
            )
        }
        drawableKey != null -> {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Crop
            )
        }
        else -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (kingdom == Kingdom.INSECT) Icons.Outlined.BugReport else Icons.Outlined.Eco,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
fun ScientificSubtitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

fun formatRelativeDate(epochMs: Long): String {
    val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return sdf.format(Date(epochMs))
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
