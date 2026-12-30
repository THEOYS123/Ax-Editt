package com.ax.edit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxLogo
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import com.ax.edit.ui.theme.LocalAxColors
import com.example.R

@Composable
fun DeveloperContactScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val onBg = MaterialTheme.colorScheme.onBackground

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("developer_contact_screen"),
    ) {
        AxTopBar(title = s.developerOwner, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, border, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AxLogo(width = 72.dp, height = 38.dp)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ax-Edit", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "THEOYS123",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AxPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfoRow("Application", "Ax-Edit")
                    HorizontalDivider(color = border)
                    InfoRow("Developer / Owner", "THEOYS123")
                    HorizontalDivider(color = border)
                    InfoRow("GitHub", "https://github.com/THEOYS123")
                    HorizontalDivider(color = border)
                    InfoRow("Telegram", "https://t.me/flood12333")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { vm.openExternalUrl("https://github.com/THEOYS123") },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("btn_visit_github"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_github),
                        contentDescription = stringResource(id = R.string.cd_github_icon),
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.size(18.dp),
                    )
                    Text("   ${s.visitGithub}")
                }

                Button(
                    onClick = { vm.openExternalUrl("https://t.me/flood12333") },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("btn_contact_telegram"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = onBg,
                    ),
                    border = BorderStroke(1.dp, border),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_telegram),
                        contentDescription = stringResource(id = R.string.cd_telegram_icon),
                        colorFilter = ColorFilter.tint(onBg),
                        modifier = Modifier.size(18.dp),
                    )
                    Text("   ${s.contactTelegram}")
                }

                OutlinedButton(
                    onClick = { vm.copyText("GitHub Username", "THEOYS123") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_copy_github"),
                    border = BorderStroke(1.dp, border),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("   ${s.copyGithubUser}")
                }

                OutlinedButton(
                    onClick = { vm.copyText("Telegram Username", "flood12333") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_copy_telegram"),
                    border = BorderStroke(1.dp, border),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("   ${s.copyTelegramUser}")
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = JetBrainsMonoFontFamily)
    }
}
