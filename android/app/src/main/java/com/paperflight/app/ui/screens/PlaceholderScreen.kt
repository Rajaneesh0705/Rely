package com.paperflight.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.components.PaperRocketMark
import com.paperflight.app.ui.theme.LocalPaperPalette

@Composable
fun PlaceholderScreen(
    partLabel: String,
    title: String,
    summary: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            PaperRocketMark(modifier = Modifier.size(30.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = partLabel.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentRocket
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }
    }
}
