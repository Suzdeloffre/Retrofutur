package com.example.retrofutur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun RetroAddTaskDialog(
    terminalGreen: Color,
    panelDark: Color,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, terminalGreen.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                .background(panelDark)
                .padding(16.dp)
        ) {
            Text(
                text = "[ NOUVELLE TÂCHE ]",
                color = terminalGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(
                    color = terminalGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                ),
                cursorBrush = SolidColor(terminalGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, terminalGreen.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(8.dp),
                decorationBox = { inner ->
                    if (text.isEmpty()) {
                        Text(
                            "> titre de la tâche...",
                            color = terminalGreen.copy(alpha = 0.4f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                    inner()
                }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Divider(color = terminalGreen.copy(alpha = 0.3f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "> ANNULER",
                    color = terminalGreen.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { onDismiss() }
                )
                Text(
                    text = "> AJOUTER",
                    color = terminalGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable {
                        if (text.isNotBlank()) onConfirm(text.trim())
                    }
                )
            }
        }
    }
}
