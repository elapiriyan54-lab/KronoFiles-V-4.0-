package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PdfProgressState
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun PdfProgressCard(
    progress: PdfProgressState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!progress.isRunning) return
    val tokens = kronoTokens
    val fraction = if (progress.totalCount > 0) {
        progress.currentIndex.toFloat() / progress.totalCount.toFloat()
    } else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = tokens.surface,
        border = BorderStroke(1.dp, tokens.accent)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Streaming PDF Render",
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = "${progress.currentIndex} / ${progress.totalCount}",
                    style = KronoMonoNumericStyle.copy(color = tokens.accent)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = progress.currentFileName,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = tokens.accent,
                trackColor = tokens.slot
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pdf_cancel_button"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, tokens.destructive)
                ) {
                    Text(
                        text = stringResource(R.string.btn_cancel),
                        color = tokens.destructive
                    )
                }
            }
        }
    }
}
