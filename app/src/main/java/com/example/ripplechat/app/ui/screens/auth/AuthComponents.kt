package com.example.ripplechat.app.ui.screens.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ripplechat.core.ui.theme.RippleAccent
import com.example.ripplechat.core.ui.theme.RipplePrimary

/**
 * Branded onboarding header: gradient ripple mark, app name, and a screen-specific
 * [title] / [subtitle]. Shared by the login and register screens.
 */
@Composable
fun AuthHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(RippleAccent, RipplePrimary))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.WaterDrop,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "RippleChat",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Heuristic password strength 0 (empty) … 4 (strong). Pure UI helper — no I/O. */
fun passwordStrength(pw: String): Int {
    if (pw.isEmpty()) return 0
    var score = 0
    if (pw.length >= 8) score++
    if (pw.any { it.isDigit() }) score++
    if (pw.any { it.isUpperCase() } && pw.any { it.isLowerCase() }) score++
    if (pw.any { !it.isLetterOrDigit() }) score++
    return score.coerceIn(0, 4)
}

/**
 * A four-segment strength meter that animates fill and colour as [password]
 * changes. Hidden entirely while the field is empty.
 */
@Composable
fun PasswordStrengthMeter(
    password: String,
    modifier: Modifier = Modifier
) {
    if (password.isEmpty()) return

    val score = passwordStrength(password)
    val (label, color) = when (score) {
        0, 1 -> "Weak" to MaterialTheme.colorScheme.error
        2 -> "Fair" to Color(0xFFF59E0B)
        3 -> "Good" to Color(0xFF3B82F6)
        else -> "Strong" to Color(0xFF22C55E)
    }
    val animatedColor by animateColorAsState(color, label = "strengthColor")

    Column(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(4) { index ->
                val filled = index < score
                val weight by animateFloatAsState(if (filled) 1f else 1f, label = "seg")
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (filled) animatedColor
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Password strength: $label",
            style = MaterialTheme.typography.labelMedium,
            color = animatedColor
        )
    }
}
