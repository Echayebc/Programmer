package com.programmer.assistant.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmer.assistant.data.AiProvider
import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.data.KeyTestResult
import com.programmer.assistant.ui.theme.BorderSlate
import com.programmer.assistant.ui.theme.CardWhite
import com.programmer.assistant.ui.theme.EmeraldContainer
import com.programmer.assistant.ui.theme.EmeraldSuccess
import com.programmer.assistant.ui.theme.RoseContainer
import com.programmer.assistant.ui.theme.RoseError
import com.programmer.assistant.ui.theme.SkyAccent
import com.programmer.assistant.ui.theme.SkyContainer

@Composable
fun SettingsScreen(
    currentSettings: ApiSettings,
    testingProviders: Set<AiProvider>,
    keyTestResults: Map<AiProvider, KeyTestResult>,
    isTestingGitHub: Boolean,
    githubTestResult: Pair<Boolean, String>?,
    savedNotice: String?,
    onSave: (ApiSettings) -> Unit,
    onTestKey: (AiProvider, String, String) -> Unit,
    onTestGitHub: (token: String, repo: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var geminiKey by remember(currentSettings) { mutableStateOf(currentSettings.geminiKey) }
    var groqKey by remember(currentSettings) { mutableStateOf(currentSettings.groqKey) }
    var openRouterKey by remember(currentSettings) { mutableStateOf(currentSettings.openRouterKey) }

    var geminiModel by remember(currentSettings) { mutableStateOf(currentSettings.geminiModel) }
    var groqModel by remember(currentSettings) { mutableStateOf(currentSettings.groqModel) }
    var openRouterModel by remember(currentSettings) { mutableStateOf(currentSettings.openRouterModel) }

    var githubToken by remember(currentSettings) { mutableStateOf(currentSettings.githubToken) }
    var githubRepo by remember(currentSettings) { mutableStateOf(currentSettings.githubRepo) }
    var githubBranch by remember(currentSettings) { mutableStateOf(currentSettings.githubBranch) }
    var githubTokenVisible by remember { mutableStateOf(false) }

    var showAdvanced by remember { mutableStateOf(false) }

    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "الإعدادات والمفاتيح",
            style = MaterialTheme.typography.headlineSmall
        )

        // Security banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SkyContainer)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = SkyAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "تُحفظ مفاتيحك ورمز GitHub مشفّرة على هاتفك فقط، ولا تُرسل إلا لخدمتها الخاصة مباشرة.",
                style = MaterialTheme.typography.bodyMedium,
                color = SkyAccent,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Gemini Key
        ApiKeyCard(
            title = "مفتاح Gemini (الأولوية الأولى)",
            subtitle = "يُستخدم أولاً عند إرسال أي طلب.",
            value = geminiKey,
            onValueChange = { geminiKey = it },
            isTesting = AiProvider.GEMINI in testingProviders,
            testResult = keyTestResults[AiProvider.GEMINI],
            onTest = { onTestKey(AiProvider.GEMINI, geminiKey, geminiModel) }
        )

        // Groq Key
        ApiKeyCard(
            title = "مفتاح Groq (البديل الأول)",
            subtitle = "يعمل تلقائياً إذا نفد حد Gemini أو فشل.",
            value = groqKey,
            onValueChange = { groqKey = it },
            isTesting = AiProvider.GROQ in testingProviders,
            testResult = keyTestResults[AiProvider.GROQ],
            onTest = { onTestKey(AiProvider.GROQ, groqKey, groqModel) }
        )

        // OpenRouter Key
        ApiKeyCard(
            title = "مفتاح OpenRouter (البديل الثاني)",
            subtitle = "يعمل تلقائياً إذا فشل Gemini و Groq.",
            value = openRouterKey,
            onValueChange = { openRouterKey = it },
            isTesting = AiProvider.OPENROUTER in testingProviders,
            testResult = keyTestResults[AiProvider.OPENROUTER],
            onTest = { onTestKey(AiProvider.OPENROUTER, openRouterKey, openRouterModel) }
        )

        // GitHub section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ربط GitHub",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "أضف رمز الوصول الشخصي (Token) واسم المستودع لقراءة الملفات ورفع الأكواد وبناء APK.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text("رمز GitHub (Token)", style = MaterialTheme.typography.labelLarge)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = githubToken,
                        onValueChange = { githubToken = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("ghp_••••••••••••••") },
                        visualTransformation = if (githubTokenVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { githubTokenVisible = !githubTokenVisible }) {
                                Icon(
                                    imageVector = if (githubTokenVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (githubTokenVisible) "إخفاء الرمز" else "إظهار الرمز"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Text("اسم المستودع (owner/repo)", style = MaterialTheme.typography.labelLarge)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = githubRepo,
                        onValueChange = { githubRepo = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("username/my-android-app") },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Text("الفرع (اختياري — الافتراضي main/master)", style = MaterialTheme.typography.labelLarge)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = githubBranch,
                        onValueChange = { githubBranch = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("تلقائي") },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedButton(
                    onClick = { onTestGitHub(githubToken, githubRepo) },
                    enabled = !isTestingGitHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isTestingGitHub) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جاري فحص المستودع...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Text("اختبار ربط GitHub", style = MaterialTheme.typography.labelLarge)
                    }
                }

                githubTestResult?.let { (ok, msg) ->
                    val bg = if (ok) EmeraldContainer else RoseContainer
                    val fg = if (ok) EmeraldSuccess else RoseError
                    val icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = msg, color = fg, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Advanced models section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                TextButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "إعدادات النماذج المتقدمة",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = geminiModel,
                                onValueChange = { geminiModel = it },
                                label = { Text("Gemini Model") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = groqModel,
                                onValueChange = { groqModel = it },
                                label = { Text("Groq Model") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = openRouterModel,
                                onValueChange = { openRouterModel = it },
                                label = { Text("OpenRouter Model") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        savedNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EmeraldContainer)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = notice,
                    color = EmeraldSuccess,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Button(
            onClick = {
                onSave(
                    ApiSettings(
                        geminiKey = geminiKey.trim(),
                        groqKey = groqKey.trim(),
                        openRouterKey = openRouterKey.trim(),
                        geminiModel = geminiModel.trim().ifBlank { ApiSettings.DEFAULT_GEMINI_MODEL },
                        groqModel = groqModel.trim().ifBlank { ApiSettings.DEFAULT_GROQ_MODEL },
                        openRouterModel = openRouterModel.trim().ifBlank { ApiSettings.DEFAULT_OPENROUTER_MODEL },
                        githubToken = githubToken.trim(),
                        githubRepo = githubRepo.trim(),
                        githubBranch = githubBranch.trim()
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SkyAccent)
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "حفظ الإعدادات",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
internal fun ApiKeyCard(
    title: String,
    subtitle: String,
    value: String,
    onValueChange: (String) -> Unit,
    isTesting: Boolean,
    testResult: KeyTestResult?,
    onTest: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("••••••••••••••") },
                    visualTransformation = if (visible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "إخفاء المفتاح" else "إظهار المفتاح"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedButton(
                onClick = onTest,
                enabled = !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جاري الاختبار...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text("اختبار المفتاح", style = MaterialTheme.typography.labelLarge)
                }
            }

            testResult?.let { result ->
                val bg = if (result.isSuccess) EmeraldContainer else RoseContainer
                val fg = if (result.isSuccess) EmeraldSuccess else RoseError
                val icon = if (result.isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = result.message, color = fg, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
