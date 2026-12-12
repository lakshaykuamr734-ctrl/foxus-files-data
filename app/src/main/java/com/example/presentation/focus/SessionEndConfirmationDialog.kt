package com.example.presentation.focus

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted

@Composable
fun SessionEndConfirmationDialog(
    onContinue: () -> Unit,
    onConfirmEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "End focus session?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "If you end your session early, your tree will stop growing and partial focus will be marked as interrupted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldBright,
                    contentColor = ObsidianInk
                ),
                modifier = Modifier.testTag("continue_focus_button")
            ) {
                Text("Continue Focus", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onConfirmEnd,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = RedInterrupted
                ),
                modifier = Modifier.testTag("confirm_end_button")
            ) {
                Text("End Session", fontWeight = FontWeight.SemiBold)
            }
        },
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
    )
}
