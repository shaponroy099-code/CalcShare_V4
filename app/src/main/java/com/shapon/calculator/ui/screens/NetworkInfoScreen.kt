package com.shapon.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.network.NsdDiscoveryManager
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.KeyValueRow
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun NetworkInfoScreen(
    app: CalculatorApp,
    onBack: () -> Unit
) {
    val netSnap by app.networkMonitor.snapshot.collectAsState()
    val netCfg by app.preferences.networkSettings.collectAsState()
    val isNsdRegistered by app.screenShareManager.nsdManager.isRegistered.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Network Information",
            subtitle = "Local WiFi & Hotspot diagnostics",
            onBack = onBack,
            actions = {
                IconButton(onClick = { app.networkMonitor.refreshSnapshot() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = WhiteText)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                Text("Live Connectivity", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow(
                    label = "Status",
                    value = netSnap.status.label,
                    valueColor = if (netSnap.status == NetworkAvailabilityStatus.CONNECTED) SuccessGreen else WarningAmber
                )
                KeyValueRow("Network Type", netSnap.networkType.label)
                KeyValueRow("Network Label", netSnap.networkLabel)
                KeyValueRow("Primary Local IP", netSnap.localIp, valueColor = BlueAccent)
                KeyValueRow("Server Port", netCfg.serverPort.toString())
                KeyValueRow("NSD Service Type", NsdDiscoveryManager.SERVICE_TYPE)
                KeyValueRow("NSD Registered", if (isNsdRegistered) "Yes" else "No")
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = netSnap.statusDetail, color = SecondaryText, fontSize = 12.sp)
            }

            SectionCard {
                Text("Active Local IPv4 Interfaces", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                if (netSnap.allLocalIps.isEmpty()) {
                    Text(
                        text = "No local WiFi or Hotspot IPv4 addresses detected.",
                        color = SecondaryText,
                        fontSize = 13.sp
                    )
                } else {
                    netSnap.allLocalIps.forEach { iface ->
                        KeyValueRow(
                            label = if (iface.isHotspotInterface) "${iface.interfaceName} (Hotspot)" else iface.interfaceName,
                            value = iface.ipAddress,
                            valueColor = BlueAccent
                        )
                    }
                }
            }

            SectionCard {
                Text("Local Streaming Architecture", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "CALCULATOR Pro uses direct device-to-device TCP sockets over your WiFi router or Android Mobile Hotspot with hardware-accelerated H.264 (MediaCodec) encoding/decoding and mDNS (NsdManager) local discovery. No external cloud servers, public STUN/TURN servers, or internet access are used.",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}
