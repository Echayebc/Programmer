package com.programmer.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmer.assistant.data.DiffEngine
import com.programmer.assistant.data.DiffLineType
import com.programmer.assistant.data.PendingUpload
import com.programmer.assistant.ui.theme.BorderSlate
import com.programmer.assistant.ui.theme.CardWhite
import com.programmer.assistant.ui.theme.CodeBackground
import com.programmer.assistant.ui.theme.CodeLineNumberColor
import com.programmer.assistant.ui.theme.CodeTextColor
import com.programmer.assistant.ui.theme.EmeraldContainer
import com.programmer.assistant.ui.theme.EmeraldSuccess
import com.programmer.assistant.ui.theme.RoseContainer
import com.programmer.assistant.ui.theme.RoseError
import com.programmer.assistant.ui.theme.SkyAccent
import com.programmer.assistant.ui.theme.SkyContainer

@Composable
fun DiffApprovalDialog(
    pending: PendingUpload,
    isUploading: Boolean,
    onApprove: (filePath: String, commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    var commitMessage by remember(pending) { mutableStateOf(pending.commitMessage) }
    var filePath by remember(pending) { mutableStateOf(pending.filePath) }
    val diff = remember(pending.oldContent, pending.newContent) {
        DiffEngine.compute(pending.oldContent, pending.newContent)
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .border(1.dp, BorderSlate, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "مراجعة الفرق قبل الرفع",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Surface(
                            color = if (pending.isNewFile) SkyContainer else EmeraldContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (pending.isNewFile) "ملف جديد" else "تعديل ملف",
                                color = if (pending.isNewFile) SkyAccent else EmeraldSuccess,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = filePath,
                            onValueChange = { filePath = it },
                            label = { Text("مسار الملف داخل المستودع") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isUploading
                        )
                    }

                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        label = { Text("رسالة الحفظ (Commit message)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isUploading
                    )

                    // Diff summary stats
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "+${diff.addedCount} مضاف",
                                color = EmeraldSuccess,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = RoseContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "-${diff.removedCount} محذوف",
                                color = RoseError,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (!diff.hasChanges && !pending.isNewFile) {
                            Text(
                                text = "لا توجد فروقات",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    // Diff viewer (LTR)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val hScroll = rememberScrollState()
                        val vScroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 320.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CodeBackground)
                                .border(1.dp, Color(0xFF30363D), RoundedCornerShape(12.dp))
                                .verticalScroll(vScroll)
                                .horizontalScroll(hScroll)
                                .padding(vertical = 8.dp)
                        ) {
                            if (diff.lines.isEmpty()) {
                                Text(
                                    text = " (ملف فارغ)",
                                    color = CodeLineNumberColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            } else {
                                diff.lines.forEach { line ->
                                    val bg = when (line.type) {
                                        DiffLineType.ADDED -> Color(0xFF143523)
                                        DiffLineType.REMOVED -> Color(0xFF3F161D)
                                        DiffLineType.EQUAL -> Color.Transparent
                                    }
                                    val prefix = when (line.type) {
                                        DiffLineType.ADDED -> "+"
                                        DiffLineType.REMOVED -> "-"
                                        DiffLineType.EQUAL -> " "
                                    }
                                    val textColor = when (line.type) {
                                        DiffLineType.ADDED -> Color(0xFF86EFAC)
                                        DiffLineType.REMOVED -> Color(0xFFFCA5A5)
                                        DiffLineType.EQUAL -> CodeTextColor.copy(alpha = 0.8f)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(bg)
                                            .padding(horizontal = 10.dp, vertical = 1.dp)
                                    ) {
                                        val ln = (line.newLineNumber ?: line.oldLineNumber)?.toString() ?: ""
                                        Text(
                                            text = ln.padStart(3, ' '),
                                            color = CodeLineNumberColor,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            modifier = Modifier.width(34.dp)
                                        )
                                        Text(
                                            text = "$prefix ${line.content}",
                                            color = textColor,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Explicit approval actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("إلغاء", style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = { onApprove(filePath.trim(), commitMessage.trim()) },
                            enabled = !isUploading && filePath.isNotBlank(),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري الرفع...", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "موافق — رفع",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
