package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.LatestSensorReading
import com.example.data.model.SensorReading
import com.example.data.model.UiState
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.NamedValuePoint
import com.example.util.DateUtils
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun Esp32SensorMonitoringSection(
    cow: Cow,
    sensorReadingsState: UiState<List<SensorReading>>,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extras = GauMitraThemeExtras.colors
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Keep the 2-minute Online/Offline indicator live while viewing the cow profile
    LaunchedEffect(cow.id) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(10_000L)
        }
    }

    val readings = (sensorReadingsState as? UiState.Success)?.data ?: emptyList()
    // Prioritize the newest reading from cows/{cowId}/sensorReadings sorted by recordedAt DESC
    val newestFromSubcollection = readings.firstOrNull()
    val latest: LatestSensorReading? = newestFromSubcollection?.let {
        LatestSensorReading(
            deviceId = it.deviceId,
            temperature = it.temperature,
            humidity = it.humidity,
            x = it.x,
            y = it.y,
            z = it.z,
            activityScore = it.activityScore,
            activityStatus = it.activityStatus,
            recordedAt = it.recordedAt
        )
    } ?: cow.latestSensorReading

    val lastSeenMs = newestFromSubcollection?.recordedAt?.toDate()?.time
        ?: cow.latestSensorReading?.recordedAt?.toDate()?.time
        ?: cow.lastSeen?.toDate()?.time
    val isOnline = DateUtils.isDeviceOnline(lastSeenMs, nowMs)
    val deviceIdLabel = latest?.deviceId?.takeIf { it.isNotBlank() }
        ?: cow.assignedDeviceId?.takeIf { it.isNotBlank() }
        ?: if (cow.cowCode.equals("GM001", ignoreCase = true)) "GM-ESP32-001" else "Not paired"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                .testTag("esp32_sensor_card")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = "Live Sensor Monitoring",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Live Sensor Monitoring",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Device: $deviceIdLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DeviceOnlineStatusPill(
                            isOnline = isOnline,
                            hasEverReported = lastSeenMs != null
                        )
                        IconButton(
                            onClick = {
                                nowMs = System.currentTimeMillis()
                                onRefresh()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("esp32_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh sensor readings",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (sensorReadingsState is UiState.Loading && latest != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (sensorReadingsState is UiState.Error && latest == null) {
                    Surface(
                        color = extras.criticalContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Unable to load live sensor readings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.critical
                            )
                            Text(
                                text = sensorReadingsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = {
                                    nowMs = System.currentTimeMillis()
                                    onRefresh()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("esp32_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                } else if (latest == null) {
                    if (sensorReadingsState is UiState.Loading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Listening to Firestore for live ESP32 readings...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No Sensor Readings Received Yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Waiting for real-time readings on cows/${cow.cowCode}/sensorReadings from device $deviceIdLabel. New data will appear here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    if (sensorReadingsState is UiState.Error) {
                        Surface(
                            color = extras.warningContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = "Live stream warning: ${sensorReadingsState.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.warning,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SensorMetricTile(
                            label = "Ambient Temp",
                            value = String.format(Locale.US, "%.1f °C", latest.temperature),
                            icon = Icons.Default.Thermostat,
                            tint = extras.warning,
                            modifier = Modifier.weight(1f)
                        )
                        SensorMetricTile(
                            label = "Humidity",
                            value = "${latest.humidity.toInt()} %",
                            icon = Icons.Default.WaterDrop,
                            tint = extras.info,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SensorMetricTile(
                            label = "Activity Score",
                            value = "${latest.activityScore.toInt()}",
                            icon = Icons.Default.DirectionsRun,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        SensorStatusTile(
                            status = latest.activityStatus,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Dedicated Accelerometer X, Y, Z readout
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Accelerometer (Raw Axes)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AxisValueChip(axis = "X", value = latest.x, modifier = Modifier.weight(1f))
                                AxisValueChip(axis = "Y", value = latest.y, modifier = Modifier.weight(1f))
                                AxisValueChip(axis = "Z", value = latest.z, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Last reading timestamp + relative recency
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Last reading timestamp",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Last reading: ${DateUtils.formatDateTime(lastSeenMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = DateUtils.formatRelativeLastSeen(lastSeenMs, nowMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) extras.healthy else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (readings.isNotEmpty()) {
            val chartReadings = remember(readings) {
                readings.take(20).reversed()
            }
            val activityPoints = remember(chartReadings) {
                chartReadings.map { reading ->
                    NamedValuePoint(
                        label = DateUtils.formatShortTime(reading.recordedAt?.toDate()?.time),
                        value = reading.activityScore
                    )
                }
            }
            val tempPoints = remember(chartReadings) {
                chartReadings.map { reading ->
                    NamedValuePoint(
                        label = DateUtils.formatShortTime(reading.recordedAt?.toDate()?.time),
                        value = reading.temperature
                    )
                }
            }

            SensorTrendChartCard(
                title = "Activity Score History",
                subtitle = "Last ${chartReadings.size} Firestore readings",
                points = activityPoints,
                unitSuffix = "pts",
                lineColor = MaterialTheme.colorScheme.primary
            )

            SensorTrendChartCard(
                title = "Ambient Temperature History",
                subtitle = "Last ${chartReadings.size} Firestore readings (°C)",
                points = tempPoints,
                unitSuffix = "°C",
                lineColor = extras.warning
            )
        }
    }
}

@Composable
private fun DeviceOnlineStatusPill(
    isOnline: Boolean,
    hasEverReported: Boolean
) {
    val extras = GauMitraThemeExtras.colors
    val containerColor = when {
        isOnline -> extras.healthyContainer
        hasEverReported -> extras.warningContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        isOnline -> extras.healthy
        hasEverReported -> extras.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dotColor = if (isOnline) extras.healthy else contentColor
    val label = if (isOnline) "Online" else "Offline"

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("esp32_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AxisValueChip(
    axis: String,
    value: Double,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = axis,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value.toInt().toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SensorMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SensorStatusTile(
    status: String,
    modifier: Modifier = Modifier
) {
    val extras = GauMitraThemeExtras.colors
    val normalized = status.trim().uppercase(Locale.US)
    val (bg, fg) = when (normalized) {
        "NORMAL", "ACTIVE", "GRAZING" -> extras.healthyContainer to extras.healthy
        "HIGH", "ALERT", "ESTRUS", "RESTLESS" -> extras.warningContainer to extras.warning
        "LOW" -> extras.infoContainer to extras.info
        "RESTING" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        "CRITICAL", "INACTIVE" -> extras.criticalContainer to extras.critical
        else -> extras.infoContainer to extras.info
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Activity Status",
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = normalized.ifBlank { "NORMAL" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}
