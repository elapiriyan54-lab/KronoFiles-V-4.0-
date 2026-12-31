package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.KronoTopBar
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onCopyContact: (String, String) -> Unit,
    onShareContact: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val tokens = kronoTokens

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        KronoTopBar(
            routeTitle = stringResource(R.string.route_about),
            trailing = {
                Text(
                    text = stringResource(R.string.brand_version),
                    style = KronoMonoNumericStyle.copy(color = tokens.accent)
                )
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Identity Card
            item(key = "about_identity", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.kronofiles_logo),
                            contentDescription = "KronoFiles logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "KronoFiles V 4.0",
                                style = MaterialTheme.typography.headlineSmall,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Qubits (Software & Hardware Solutions)",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.accent
                            )
                            Text(
                                text = "Founder / Developer: Mariyaseelan Ezhappiriyan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Barathipuram, Kilinochchi, Northern Province, Sri Lanka",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textMuted
                            )
                        }
                    }
                }
            }

            // 2. Capabilities Chips
            item(key = "about_capabilities", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.about_capabilities),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        val caps = listOf(
                            "Native Android (Kotlin / Compose)",
                            "Full-Stack Web",
                            "Offline AI Tooling",
                            "PC Builds & Print Services"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            caps.forEach { cap ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = tokens.slot,
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Text(
                                        text = cap,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Offline-First & Guard Card
            item(key = "about_privacy", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Shield, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.about_privacy),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                        }
                        Text(
                            text = "Built on the zero-blur Soft Monolith Hybrid design system with 100% opaque solid surfaces, ExecutionMode scroll/export throttling, streaming native PdfDocument export, zero dummy data, and zero external analytics tracking. Supports English & தமிழ்.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textMuted
                        )
                    }
                }
            }

            // 4. Company & Contact Card (one-tap Copy actions with Snackbar feedback)
            item(key = "about_contact", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.about_contact),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            IconButton(
                                onClick = onShareContact,
                                modifier = Modifier.testTag("about_share_contact")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share Qubits contact",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        ContactCopyRow(
                            label = "Company",
                            value = "Qubits (Software & Hardware Solutions)",
                            testTag = "about_copy_company",
                            onCopy = onCopyContact
                        )
                        ContactCopyRow(
                            label = "Founder / Developer",
                            value = "Mariyaseelan Ezhappiriyan",
                            testTag = "about_copy_founder",
                            onCopy = onCopyContact
                        )
                        ContactCopyRow(
                            label = "Address",
                            value = "Barathipuram, Kilinochchi, Northern Province, Sri Lanka",
                            testTag = "about_copy_address",
                            onCopy = onCopyContact
                        )
                        ContactCopyRow(
                            label = "Website",
                            value = "https://qubit.gt.tc",
                            testTag = "about_copy_website",
                            onCopy = onCopyContact
                        )
                        ContactCopyRow(
                            label = "Email",
                            value = "qubit.lanka.it@gmail.com",
                            testTag = "about_copy_email",
                            onCopy = onCopyContact
                        )
                        ContactCopyRow(
                            label = "Phone",
                            value = "0788711637",
                            testTag = "about_copy_phone",
                            onCopy = onCopyContact
                        )
                    }
                }
            }

            // 5. Diagnostics & Credits
            item(key = "about_credits", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.about_credits),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "KronoFiles V 4.0 • Room + DataStore + Compose Material 3 • Inter, Noto Sans Tamil, JetBrains Mono (bundled locally).",
                            style = KronoMonoNumericStyle.copy(color = tokens.textMuted)
                        )
                        Button(
                            onClick = onOpenDiagnostics,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("about_open_diagnostics"),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.MonitorHeart, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Diagnostics & Local Logs")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactCopyRow(
    label: String,
    value: String,
    testTag: String,
    onCopy: (String, String) -> Unit
) {
    val tokens = kronoTokens
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy(label, value) }
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = tokens.slot,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted
                )
                Text(
                    text = value,
                    style = KronoMonoNumericStyle.copy(color = tokens.textPrimary)
                )
            }
            IconButton(
                onClick = { onCopy(label, value) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
