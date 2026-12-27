package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.EmberGold
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.JadeMist
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldTint
import com.example.ui.theme.SunburstAmber

@Composable
fun ControlsGuideDialog(onDismiss: () -> Unit) {
  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(CharcoalSurface)
        .border(1.5.dp, EmberGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
        .padding(20.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.guide_title),
        style = MaterialTheme.typography.headlineMedium,
        color = SunburstAmber,
      )
      GuideRow(Icons.AutoMirrored.Filled.DirectionsRun, IvoryInk, stringResource(R.string.guide_move))
      GuideRow(Icons.Default.SportsMma, EmberGold, stringResource(R.string.guide_attack))
      GuideRow(Icons.Default.Shield, ShieldTint, stringResource(R.string.guide_block))
      GuideRow(Icons.Default.Whatshot, Color(0xFFFF6B57), stringResource(R.string.guide_special))
      GuideRow(Icons.Default.Star, JadeMist, stringResource(R.string.guide_task))
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = EmberGold,
          contentColor = ObsidianVoid,
        ),
        modifier = Modifier
          .align(Alignment.End)
          .testTag("guide_close_button"),
      ) {
        Text(
          text = stringResource(R.string.btn_close),
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }
}

@Composable
private fun GuideRow(icon: ImageVector, tint: Color, text: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(Color(0xFF1F1926))
      .border(1.dp, CardBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MutedAsh,
    )
  }
}
