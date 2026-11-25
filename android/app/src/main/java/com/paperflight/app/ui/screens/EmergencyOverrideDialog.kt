package com.paperflight.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperflight.app.ui.theme.LocalPaperPalette

@Composable
fun EmergencyOverrideDialog(
    hasPasscode: Boolean,
    onCreatePasscode: (String) -> Unit,
    onConfirmOverride: (passcode: String, reason: String) -> Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalPaperPalette.current
    var passcode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.paperSheet,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (hasPasscode) "Emergency Override" else "Set Emergency Passcode",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = "This unlocks PaperFlight's own focus restrictions only. It cannot alter your phone's system lock-screen PIN, password, pattern, Face ID, or fingerprint rules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )

                if (!hasPasscode) {
                    Text(
                        text = "Create an app-specific passcode (at least 4 characters). Do not use your device PIN or account password.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentCobalt
                    )
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it; errorText = null },
                        label = { Text("New app passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPasscode,
                        onValueChange = { confirmPasscode = it; errorText = null },
                        label = { Text("Confirm passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it; errorText = null },
                        label = { Text("App emergency passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Brief reason (recorded locally)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentRocket
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Stay in Focus")
                    }
                    Button(
                        onClick = {
                            if (!hasPasscode) {
                                when {
                                    passcode.length < 4 -> errorText = "Use at least 4 characters."
                                    passcode != confirmPasscode -> errorText = "Passcodes do not match."
                                    else -> {
                                        onCreatePasscode(passcode)
                                        passcode = ""
                                        confirmPasscode = ""
                                        errorText = null
                                    }
                                }
                            } else {
                                val ok = onConfirmOverride(passcode, reason)
                                if (!ok) {
                                    errorText = "Incorrect emergency passcode."
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentRocket,
                            contentColor = palette.paperSheet
                        )
                    ) {
                        Text(
                            text = if (hasPasscode) "Unlock Session" else "Save Passcode",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
