package com.powerstrokelive.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.ui.theme.*

/**
 * Badge showing connection status
 */
@Composable
fun ConnectionStatusBadge(
    connectionState: BleConnectionState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(getConnectionColor(connectionState))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Status indicator dot
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(getConnectionDotColor(connectionState))
        )

        Spacer(modifier = Modifier.width(8.dp))

        // Status text
        Text(
            text = getConnectionText(connectionState),
            style = MaterialTheme.typography.labelMedium,
            color = White
        )
    }
}

/**
 * Badge showing regen status
 */
@Composable
fun RegenStatusBadge(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isActive) return

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StatusRegen)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "REGEN ACTIVE",
            style = MaterialTheme.typography.labelMedium,
            color = Black
        )
    }
}

@Composable
private fun getConnectionColor(state: BleConnectionState): androidx.compose.ui.graphics.Color {
    return when (state) {
        is BleConnectionState.Connected -> Primary
        is BleConnectionState.Connecting -> Secondary
        is BleConnectionState.Scanning -> Secondary
        is BleConnectionState.Disconnected -> StatusError
        is BleConnectionState.Error -> StatusCritical
    }
}

@Composable
private fun getConnectionDotColor(state: BleConnectionState): androidx.compose.ui.graphics.Color {
    return when (state) {
        is BleConnectionState.Connected -> White
        is BleConnectionState.Connecting -> White
        is BleConnectionState.Scanning -> White
        is BleConnectionState.Disconnected -> White
        is BleConnectionState.Error -> White
    }
}

private fun getConnectionText(state: BleConnectionState): String {
    return when (state) {
        is BleConnectionState.Connected -> "Connected"
        is BleConnectionState.Connecting -> "Connecting..."
        is BleConnectionState.Scanning -> "Scanning..."
        is BleConnectionState.Disconnected -> "Disconnected"
        is BleConnectionState.Error -> "Error"
    }
}
