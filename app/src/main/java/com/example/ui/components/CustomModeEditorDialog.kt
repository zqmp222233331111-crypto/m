package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalLiaColors

private const val MAX_CUSTOM_DESCRIPTION_CHARS = 25_000

@Composable
fun CustomModeEditorDialog(
    assistantName: String,
    initialUserName: String,
    initialRelationship: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onSave: (userName: String, relationship: String, description: String) -> Unit
) {
    val liaColors = LocalLiaColors.current
    var userName by remember(initialUserName) { mutableStateOf(initialUserName) }
    var relationship by remember(initialRelationship) { mutableStateOf(initialRelationship) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = liaColors.accentViolet,
        unfocusedBorderColor = liaColors.cardBorder,
        focusedTextColor = liaColors.textPrimary,
        unfocusedTextColor = liaColors.textPrimary,
        focusedLabelColor = liaColors.accentViolet,
        unfocusedLabelColor = liaColors.textSecondary,
        cursorColor = liaColors.accentViolet
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = liaColors.surfaceCard,
            border = BorderStroke(1.dp, liaColors.accentViolet.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = liaColors.accentPurple.copy(alpha = 0.22f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Custom Mode",
                            tint = liaColors.accentViolet,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Custom Mode",
                            style = MaterialTheme.typography.titleLarge,
                            color = liaColors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Customize who $assistantName is for you",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                }

                // Box 1: User's preferred name
                OutlinedTextField(
                    value = userName,
                    onValueChange = { if (it.length <= 80) userName = it },
                    label = { Text("1. Your Name (what she calls you)") },
                    placeholder = {
                        Text(
                            text = "e.g. Rafi, Boss, Jaan...",
                            color = liaColors.textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_mode_name_input")
                )

                // Box 2: Relationship with user
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { if (it.length <= 100) relationship = it },
                    label = { Text("2. Relationship") },
                    placeholder = {
                        Text(
                            text = "e.g. Best Friend, Girlfriend, Sister, Mentor...",
                            color = liaColors.textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_mode_relationship_input")
                )

                // Box 3: Large detailed description box
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= MAX_CUSTOM_DESCRIPTION_CHARS) {
                            description = it
                        }
                    },
                    label = { Text("3. Full Personality & Detailed Description") },
                    placeholder = {
                        Text(
                            text = "Write as much detail as you want — how $assistantName speaks, " +
                                "her personality, mood, language style, rules, inside jokes, and behavior...",
                            color = liaColors.textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    minLines = 8,
                    maxLines = 18,
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp)
                        .testTag("custom_mode_description_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Long detailed descriptions supported",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.textSecondary
                    )
                    Text(
                        text = "${description.length} / $MAX_CUSTOM_DESCRIPTION_CHARS",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.accentViolet
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = liaColors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                userName.trim(),
                                relationship.trim(),
                                description.trim()
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = liaColors.accentViolet,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_custom_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Custom Mode")
                    }
                }
            }
        }
    }
}
