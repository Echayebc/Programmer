package com.programmer.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmer.assistant.data.BuildStatus
import com.programmer.assistant.data.GitHubFileContent
import com.programmer.assistant.data.GitHubItem
import com.programmer.assistant.data.WorkflowRunState
import com.programmer.assistant.ui.MainUiState
import com.programmer.assistant.ui.theme.AmberContainer
import com.programmer.assistant.ui.theme.AmberWarning
import com.programmer.assistant.ui.theme.BorderSlate
import com.programmer.assistant.ui.theme.CardWhite
import com.programmer.assistant.ui.theme.CodeBackground
import com.programmer.assistant.ui.theme.CodeTextColor
import com.programmer.assistant.ui.theme.CodeTextStyle
import com.programmer.assistant.ui.theme.EmeraldContainer
import com.programmer.assistant.ui.theme.EmeraldSuccess
import com.programmer.assistant.ui.theme.RoseContainer
import com.programmer.assistant.ui.theme.RoseError
import com.programmer.assistant.ui.theme.SkyAccent
import com.programmer.assistant.ui.theme.SkyContainer

@Composable
fun RepoScreen(
    state: MainUiState,
    onLoadFiles: (path: String) -> Unit,
    onOpenItem: (GitHubItem) -> Unit,
    onCloseFile: () -> Unit,
    onUseFileAsContext: (GitHubFileContent) -> Unit,
    onTriggerBuild: () -> Unit,
    onRefreshBuildStatus: () -> Unit,
    onDownloadAndInstallApk: () -> Unit,
    onReinstallDownloadedApk: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val openedFile = state.openedRepoFile
    if (openedFile != null) {
        RepoFileReaderView(
            file = openedFile,
            onBack = onCloseFile,
            onUseAsContext = { onUseFileAsContext(openedFile) },
            modifier = modifier
        )
        return
    }

    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = files, 1 = build APK

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.settings.hasGitHubConfig()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberWarning.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = AmberContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "لم يتم ربط GitHub بعد",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberWarning
                    )
                    Text(
                        text = "أضف رمز GitHub واسم المستودع (owner/repo) في شاشة الإعدادات لتصفح الملفات ورفع الأكواد وبناء APK.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarning
                    )
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فتح الإعدادات", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        // Sub-tab switcher: الملفات | بناء APK
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SubTabButton(
                text = "ملفات المستودع",
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                modifier = Modifier.weight(1f)
            )
            SubTabButton(
                text = "بناء APK",
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        if (selectedSubTab == 0) {
            RepoFilesSection(
                state = state,
                onLoadFiles = onLoadFiles,
                onOpenItem = onOpenItem,
                modifier = Modifier.weight(1f)
            )
        } else {
            BuildApkSection(
                state = state,
                onTriggerBuild = onTriggerBuild,
                onRefreshStatus = onRefreshBuildStatus,
                onDownloadAndInstall = onDownloadAndInstallApk,
                onReinstall = onReinstallDownloadedApk,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SubTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SkyAccent)
        ) {
            Text(text = text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun RepoFilesSection(
    state: MainUiState,
    onLoadFiles: (path: String) -> Unit,
    onOpenItem: (GitHubItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "المستودع المختار",
                            style = MaterialTheme.typography.titleMedium
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = state.settings.githubRepo,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                color = SkyAccent
                            )
                        }
                    }
                    IconButton(onClick = { onLoadFiles(state.currentRepoPath) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = SkyAccent)
                    }
                }

                Button(
                    onClick = { onLoadFiles(state.currentRepoPath) },
                    enabled = !state.isLoadingRepo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyAccent)
                ) {
                    Text(
                        text = if (state.repoItems.isEmpty()) "عرض ملفات المستودع" else "تحديث الملفات",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.currentRepoPath.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(onClick = {
                            val parent = state.currentRepoPath.substringBeforeLast('/', "")
                            onLoadFiles(parent)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("رجوع للأعلى")
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "/${state.currentRepoPath}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        state.repoError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RoseContainer)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = RoseError)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = err, color = RoseError, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (state.isLoadingRepo) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SkyAccent)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.repoItems, key = { it.path }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .clickable { onOpenItem(item) },
                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.isDirectory) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                contentDescription = null,
                                tint = if (item.isDirectory) AmberWarning else SkyAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (!item.isDirectory && item.size > 0) {
                                Text(
                                    text = "${item.size} B",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildApkSection(
    state: MainUiState,
    onTriggerBuild: () -> Unit,
    onRefreshStatus: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onReinstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val run = state.workflowRun
    val isBusy = state.isTriggeringBuild ||
        run?.status == BuildStatus.QUEUED ||
        run?.status == BuildStatus.IN_PROGRESS ||
        run?.status == BuildStatus.TRIGGERING

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Android,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "البناء عبر GitHub Actions",
                            style = MaterialTheme.typography.titleLarge
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = state.settings.githubRepo,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                color = SkyAccent
                            )
                        }
                    }
                }

                Button(
                    onClick = onTriggerBuild,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) {
                    if (state.isTriggeringBuild) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("جاري تشغيل البناء...", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("بناء APK", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onRefreshStatus,
                    enabled = !state.isTriggeringBuild,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تحديث حالة آخر بناء", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        state.buildError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RoseContainer)
                    .border(1.dp, RoseError.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = RoseError)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = err, color = RoseError, style = MaterialTheme.typography.bodyLarge)
            }
        }

        state.buildNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SkyContainer)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SkyAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = notice, color = SkyAccent, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        if (run != null) {
            BuildStatusCard(
                run = run,
                isDownloading = state.isDownloadingApk,
                downloadProgress = state.apkDownloadProgress,
                hasDownloadedApk = state.downloadedApkPath != null,
                onDownloadAndInstall = onDownloadAndInstall,
                onReinstall = onReinstall
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun BuildStatusCard(
    run: WorkflowRunState,
    isDownloading: Boolean,
    downloadProgress: Int,
    hasDownloadedApk: Boolean,
    onDownloadAndInstall: () -> Unit,
    onReinstall: () -> Unit
) {
    val (bg, fg) = when (run.status) {
        BuildStatus.SUCCESS -> EmeraldContainer to EmeraldSuccess
        BuildStatus.FAILED, BuildStatus.CANCELLED -> RoseContainer to RoseError
        BuildStatus.QUEUED, BuildStatus.IN_PROGRESS, BuildStatus.TRIGGERING -> AmberContainer to AmberWarning
        BuildStatus.IDLE -> SkyContainer to SkyAccent
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fg.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (run.status) {
                    BuildStatus.QUEUED, BuildStatus.IN_PROGRESS, BuildStatus.TRIGGERING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = fg,
                            strokeWidth = 2.5.dp
                        )
                    }
                    BuildStatus.SUCCESS -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                    else -> Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "حالة البناء: ${run.status.arabicLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = fg,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${run.workflowName} — تشغيل #${run.runNumber}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg.copy(alpha = 0.9f)
                    )
                }
            }

            if (run.status == BuildStatus.QUEUED || run.status == BuildStatus.IN_PROGRESS) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = fg
                )
                Text(
                    text = "يتم تحديث الحالة تلقائياً كل بضع ثوانٍ...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg
                )
            }

            if (run.status == BuildStatus.FAILED) {
                if (!run.failedJobName.isNullOrBlank() || !run.failedStepName.isNullOrBlank()) {
                    Text(
                        text = "المكان: ${run.failedJobName.orEmpty()}" +
                            if (!run.failedStepName.isNullOrBlank()) " ← ${run.failedStepName}" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = RoseError
                    )
                }
                Text(
                    text = "سبب الفشل من سجل البناء:",
                    style = MaterialTheme.typography.labelLarge,
                    color = RoseError
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CodeBackground)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = run.failureReason ?: "لم يتوفر سجل خطأ.",
                                color = Color(0xFFFCA5A5),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            if (run.status == BuildStatus.SUCCESS) {
                val artifact = run.apkArtifact
                if (artifact == null) {
                    Text(
                        text = "نجح البناء، لكن لم يُعثر على ملف APK مرفق (Artifact) في هذا التشغيل.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarning
                    )
                } else {
                    val sizeMb = String.format(java.util.Locale.US, "%.1f MB", artifact.sizeBytes / (1024.0 * 1024.0))
                    Text(
                        text = "الحزمة الجاهزة: ${artifact.name} ($sizeMb)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldSuccess
                    )

                    if (isDownloading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = EmeraldSuccess
                            )
                            Text(
                                text = "جاري تحميل واستخراج APK... $downloadProgress%",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldSuccess
                            )
                        }
                    }

                    Button(
                        onClick = onDownloadAndInstall,
                        enabled = !isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDownloading) "جاري التحميل..." else "تحميل APK وتثبيته",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (hasDownloadedApk && !isDownloading) {
                        OutlinedButton(
                            onClick = onReinstall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("فتح مثبت APK مجدداً", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoFileReaderView(
    file: GitHubFileContent,
    onBack: () -> Unit,
    onUseAsContext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("العودة للملفات")
            }
            FilledTonalButton(
                onClick = { clipboard.setText(AnnotatedString(file.content)) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("نسخ")
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = file.path,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = SkyAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SkyContainer)
                    .padding(10.dp)
            )
        }

        Button(
            onClick = onUseAsContext,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SkyAccent)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("إرفاق هذا الملف لطلبي في المساعد", fontWeight = FontWeight.Bold)
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CodeBackground)
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                        .padding(14.dp)
                ) {
                    Text(
                        text = file.content.ifEmpty { "(ملف فارغ)" },
                        style = CodeTextStyle
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}
