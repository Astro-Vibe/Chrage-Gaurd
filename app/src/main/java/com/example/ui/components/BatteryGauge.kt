package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BatteryTelemetry
import com.example.model.ChargingSource
import com.example.model.formatPercentNumber
import com.example.model.formatTemperature
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BatteryGauge(
    battery: BatteryTelemetry,
    targetPercent: Int,
    isMonitoringEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val animatedPercent by animateFloatAsState(
        targetValue = battery.percent.coerceIn(0, 100) / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "battery_progress",
    )
    val animatedTarget by animateFloatAsState(
        targetValue = targetPercent.coerceIn(0, 100) / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "target_marker",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "charge_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.20f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val activeArcColor = when {
        battery.percent <= 20 && !battery.isCharging -> colorScheme.error
        battery.percent >= targetPercent && isMonitoringEnabled -> colorScheme.tertiary
        else -> colorScheme.primary
    }
    val trackColor = colorScheme.surfaceVariant
    val targetMarkerColor = colorScheme.tertiary
    val surfaceBg = colorScheme.surface

    val gaugeContentDesc = stringResource(
        R.string.cd_battery_gauge,
        battery.percent.formatPercentNumber(),
        targetPercent.formatPercentNumber(),
    )

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth(),
    ) {
        val gaugeSize = minOf(maxWidth, 244.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(gaugeSize)
                .semantics { contentDescription = gaugeContentDesc },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = size.minDimension * 0.068f
                val inset = strokePx * 1.1f
                val arcDiameter = size.minDimension - inset * 2f
                val topLeft = Offset(
                    x = (size.width - arcDiameter) / 2f,
                    y = (size.height - arcDiameter) / 2f,
                )
                val arcSize = Size(arcDiameter, arcDiameter)

                val startAngle = 140f
                val totalSweep = 260f

                // Subtle ambient glow when charging or monitoring active
                if (battery.isCharging || isMonitoringEnabled) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                activeArcColor.copy(alpha = if (battery.isCharging) pulseAlpha else 0.08f),
                                activeArcColor.copy(alpha = 0f),
                            ),
                            center = center,
                            radius = size.minDimension * 0.45f,
                        ),
                        radius = size.minDimension * 0.45f,
                        center = center,
                    )
                }

                // Background track
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Current battery progress arc
                val progressSweep = (totalSweep * animatedPercent).coerceAtLeast(1.5f)
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            activeArcColor.copy(alpha = 0.78f),
                            activeArcColor,
                            activeArcColor,
                        ),
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = progressSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Target percentage marker on the circular ring
                val targetAngleDeg = startAngle + (totalSweep * animatedTarget)
                val targetAngleRad = targetAngleDeg * (PI / 180.0)
                val radius = arcDiameter / 2f
                val markerCenter = Offset(
                    x = center.x + (radius * cos(targetAngleRad)).toFloat(),
                    y = center.y + (radius * sin(targetAngleRad)).toFloat(),
                )
                drawCircle(
                    color = surfaceBg,
                    radius = strokePx * 0.66f,
                    center = markerCenter,
                )
                drawCircle(
                    color = targetMarkerColor,
                    radius = strokePx * 0.42f,
                    center = markerCenter,
                )
            }

            // Center telemetry content safely inside the ring
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp)
                    .padding(bottom = 12.dp),
            ) {
                if (battery.isCharging) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                    ) {
                        Icon(
                            imageVector = if (battery.isFull) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Single-line annotated percentage so 100% never wraps onto two lines
                val percentText = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                        )
                    ) {
                        append(battery.percent.formatPercentNumber())
                    }
                    withStyle(
                        SpanStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    ) {
                        append("%")
                    }
                }

                Text(
                    text = percentText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 46.sp,
                        lineHeight = 52.sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Live charging state label
                val statusText = when {
                    battery.isFull -> stringResource(R.string.battery_full)
                    battery.isCharging -> when (battery.source) {
                        ChargingSource.AC -> stringResource(R.string.battery_charging_ac)
                        ChargingSource.USB -> stringResource(R.string.battery_charging_usb)
                        ChargingSource.WIRELESS -> stringResource(R.string.battery_charging_wireless)
                        else -> stringResource(R.string.battery_charging_generic)
                    }
                    else -> stringResource(R.string.battery_discharging)
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (battery.isCharging) colorScheme.primary else colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            // Bottom meta pill nested neatly in the open gap of the arc
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.battery_target_indicator,
                        targetPercent.formatPercentNumber(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )

                if (battery.temperatureCelsius > 0f) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.outline,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = if (battery.temperatureCelsius >= 40f) {
                                colorScheme.error
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                R.string.battery_temp_format,
                                battery.temperatureCelsius.formatTemperature(),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
