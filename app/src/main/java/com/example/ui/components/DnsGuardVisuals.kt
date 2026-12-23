package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppUsageItem
import com.example.model.DnsResolverNode
import com.example.model.DnsTab
import com.example.ui.theme.LocalDnsGuardPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun RadarShieldOrb(
    armed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDnsGuardPalette.current
    val accent = if (armed) palette.primary else palette.danger
    val transition = rememberInfiniteTransition(label = "radar_orb")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )

    val toggleDesc = stringResource(R.string.shield_toggle_description)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(196.dp)
            .clip(CircleShape)
            .testTag("radar_shield_orb")
            .semantics { contentDescription = toggleDesc }
            .clickable(onClick = onToggle)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val maxR = size.minDimension / 2f

            if (armed) {
                for (i in 0..1) {
                    val phase = (pulse + i * 0.5f) % 1f
                    drawCircle(
                        color = accent.copy(alpha = (1f - phase) * 0.35f),
                        radius = maxR * (0.58f + phase * 0.42f),
                        center = c,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.22f to accent.copy(alpha = 0.34f),
                        0.38f to Color.Transparent,
                        center = c
                    ),
                    startAngle = sweepAngle,
                    sweepAngle = 120f,
                    useCenter = true,
                    topLeft = Offset(c.x - maxR * 0.84f, c.y - maxR * 0.84f),
                    size = Size(maxR * 1.68f, maxR * 1.68f)
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface),
                    center = c,
                    radius = maxR * 0.64f
                ),
                radius = maxR * 0.64f,
                center = c
            )
            drawCircle(
                color = accent.copy(alpha = 0.85f),
                radius = maxR * 0.64f,
                center = c,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (armed) Icons.Rounded.Shield else Icons.Rounded.GppBad,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (armed) "PROTECTED" else "PAUSED",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                ),
                color = palette.textPrimary
            )
            Text(
                text = if (armed) "Tap to pause" else "Tap to arm",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
fun CompactNetworkFlowCard(
    activeResolvers: List<DnsResolverNode>,
    armed: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalDnsGuardPalette.current
    val transition = rememberInfiniteTransition(label = "net_flow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Restart),
        label = "pkt_phase"
    )
    val displayNodes = activeResolvers.take(3)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "LIVE NETWORK FLOW",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (armed) "Android → DnsGuard AI → Active DNS" else "Direct ISP Bypass",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (armed) palette.primary else palette.danger
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(112.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val src = Offset(22.dp.toPx(), size.height / 2f)
                    val ai = Offset(size.width * 0.48f, size.height / 2f)

                    drawLine(
                        color = palette.border,
                        start = src,
                        end = ai,
                        strokeWidth = 2.dp.toPx()
                    )
                    if (armed) {
                        val px = src.x + (ai.x - src.x) * phase
                        drawCircle(palette.primary, radius = 4.5.dp.toPx(), center = Offset(px, src.y))
                    }

                    val count = max(1, displayNodes.size)
                    for (i in 0 until count) {
                        val y = size.height * ((i + 1f) / (count + 1f))
                        val dst = Offset(size.width - 14.dp.toPx(), y)
                        val color = displayNodes.getOrNull(i)?.accentColor ?: palette.primary
                        drawLine(
                            color = color.copy(alpha = 0.5f),
                            start = ai,
                            end = dst,
                            strokeWidth = 1.8.dp.toPx()
                        )
                        if (armed) {
                            val t = (phase + i * 0.31f) % 1f
                            val pkt = Offset(ai.x + (dst.x - ai.x) * t, ai.y + (dst.y - ai.y) * t)
                            drawCircle(color, radius = 4.dp.toPx(), center = pkt)
                        }
                        drawCircle(color.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = dst)
                        drawCircle(color, radius = 9.dp.toPx(), center = dst, style = Stroke(1.6.dp.toPx()))
                    }

                    // Android source circle
                    drawCircle(palette.surfaceElevated, radius = 14.dp.toPx(), center = src)
                    drawCircle(palette.secondary, radius = 14.dp.toPx(), center = src, style = Stroke(2.dp.toPx()))

                    // AI hub circle
                    drawCircle(palette.primary.copy(alpha = 0.2f), radius = 17.dp.toPx(), center = ai)
                    drawCircle(palette.primary, radius = 17.dp.toPx(), center = ai, style = Stroke(2.dp.toPx()))
                }
                Spacer(Modifier.width(8.dp))
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    if (displayNodes.isEmpty()) {
                        Text("No Active DNS", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    } else {
                        displayNodes.forEach { n ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    n.monogram,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = n.accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${n.pingMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedometerGauge(
    mbps: Float,
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalDnsGuardPalette.current
    val fraction = (mbps / 300f).coerceIn(0f, 1f)

    Box(
        modifier = modifier.size(width = 230.dp, height = 142.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.width * 0.41f
            val c = Offset(size.width / 2f, size.height * 0.82f)
            val topLeft = Offset(c.x - r, c.y - r)
            val arcSize = Size(r * 2f, r * 2f)

            drawArc(
                color = palette.border,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.horizontalGradient(listOf(palette.secondary, palette.primary, palette.tertiary)),
                startAngle = 180f,
                sweepAngle = 180f * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
            )

            val rad = PI + PI * fraction
            val tip = Offset(
                c.x + cos(rad).toFloat() * (r - 14.dp.toPx()),
                c.y + sin(rad).toFloat() * (r - 14.dp.toPx())
            )
            drawLine(palette.textPrimary, start = c, end = tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(palette.primary, radius = 6.dp.toPx(), center = c)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Text(
                text = String.format("%.1f", mbps),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary
            )
            Text(
                text = if (isRunning) "PROBING Mbps..." else "Mbps DOWN",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary
            )
        }
    }
}

@Composable
fun SparklineChart(values: List<Float>, modifier: Modifier = Modifier) {
    val palette = LocalDnsGuardPalette.current
    Canvas(modifier = modifier.fillMaxWidth().height(64.dp)) {
        if (values.size < 2) return@Canvas
        val maxV = values.max()
        val minV = values.min()
        val span = max(1f, maxV - minV)

        val line = Path()
        val fill = Path()
        values.forEachIndexed { idx, v ->
            val x = size.width * (idx.toFloat() / (values.size - 1))
            val y = size.height - ((v - minV) / span) * (size.height - 14f) - 7f
            if (idx == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, size.height)
        fill.close()

        drawPath(
            path = fill,
            brush = Brush.verticalGradient(listOf(palette.primary.copy(alpha = 0.32f), Color.Transparent))
        )
        drawPath(path = line, color = palette.primary, style = Stroke(width = 2.4.dp.toPx()))
    }
}

@Composable
fun DataUsageDonut(apps: List<AppUsageItem>, modifier: Modifier = Modifier) {
    val palette = LocalDnsGuardPalette.current
    val total = apps.sumOf { it.usedMb.toDouble() }.toFloat().coerceAtLeast(1f)

    Box(modifier = modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var startAngle = -90f
            val stroke = 13.dp.toPx()
            val inset = stroke / 2f + 4f
            apps.forEach { app ->
                val sweep = (app.usedMb / total) * 360f
                drawArc(
                    color = Color(app.colorHex),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 3f).coerceAtLeast(4f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    style = Stroke(width = stroke)
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                String.format("%.2f GB", total / 1024f),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text("Today", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

@Composable
fun SignalBarsIndicator(bars: Int, activeColor: Color, inactiveColor: Color) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..4) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((4 + i * 3).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (i <= bars) activeColor else inactiveColor)
            )
        }
    }
}

@Composable
fun FloatingCapsuleBottomDock(
    activeTab: DnsTab,
    onSelect: (DnsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDnsGuardPalette.current
    val items: List<Pair<DnsTab, ImageVector>> = listOf(
        DnsTab.HOME to Icons.Rounded.Radar,
        DnsTab.POOL to Icons.Rounded.Dns,
        DnsTab.BOOST to Icons.Rounded.Bolt,
        DnsTab.NET to Icons.Rounded.Lan,
        DnsTab.LOGS to Icons.Rounded.Terminal
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
            shape = RoundedCornerShape(32.dp),
            color = palette.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, palette.border),
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (tab, icon) ->
                    val selected = tab == activeTab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (selected) palette.primary.copy(alpha = 0.18f) else Color.Transparent)
                            .testTag("nav_tab_${tab.name.lowercase()}")
                            .clickable { onSelect(tab) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) palette.primary else palette.textSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
