package br.com.cestinha.ui.about

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.cestinha.BuildConfig
import br.com.cestinha.R
import br.com.cestinha.data.ISSUES_URL
import br.com.cestinha.data.LatestRelease
import br.com.cestinha.data.REPO_URL
import br.com.cestinha.data.UpdateChecker
import br.com.cestinha.data.isNewerVersion
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Ground
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UpdateUi(
    val checking: Boolean = true,
    val latest: LatestRelease? = null,
    val failed: Boolean = false,
)

class AboutViewModel(
    private val checker: UpdateChecker,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _update = MutableStateFlow(UpdateUi())
    val update: StateFlow<UpdateUi> = _update.asStateFlow()
    private var job: Job? = null

    init { check() }

    fun check() {
        if (job?.isActive == true) return
        _update.value = _update.value.copy(checking = true, failed = false)
        job = viewModelScope.launch(dispatcher) {
            try {
                val latest = checker.check()
                _update.value = if (latest == null) {
                    UpdateUi(checking = false, failed = true)
                } else {
                    UpdateUi(checking = false, latest = latest)
                }
            } catch (error: CancellationException) {
                throw error
            }
        }
    }

    override fun onCleared() { job?.cancel() }
}

@Composable
fun AboutScreen(viewModel: AboutViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val update by viewModel.update.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val notificationsOn = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val versionName = BuildConfig.VERSION_NAME
    val versionCode = BuildConfig.VERSION_CODE

    Column(modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(Ground).padding(6.dp),
                )
                Column {
                    Text(stringResource(R.string.app_name), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.about_version, versionName, versionCode), color = TextMuted, fontSize = 13.sp)
                }
            }
            Text(stringResource(R.string.about_description), color = TextMuted, fontSize = 14.sp)

            AboutCard(stringResource(R.string.update_section)) {
                when {
                    update.checking -> Text(stringResource(R.string.update_checking), color = TextMuted, fontSize = 14.sp)
                    update.failed -> {
                        Text(stringResource(R.string.update_failed), color = TextMuted, fontSize = 14.sp)
                        TextButton(onClick = viewModel::check) { Text(stringResource(R.string.update_check)) }
                    }
                    else -> {
                        val latest = update.latest
                        if (latest != null && isNewerVersion(latest.version, versionName)) {
                            Text(stringResource(R.string.update_available, latest.version), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { runCatching { uriHandler.openUri(latest.apkUrl) } }) {
                                Text(stringResource(R.string.update_download))
                            }
                        } else {
                            Text(stringResource(R.string.update_latest), color = TextMuted, fontSize = 14.sp)
                        }
                        TextButton(onClick = viewModel::check) { Text(stringResource(R.string.update_check)) }
                    }
                }
            }

            AboutCard(stringResource(R.string.notifications_section)) {
                Text(
                    stringResource(if (notificationsOn) R.string.notifications_on else R.string.notifications_off),
                    color = if (notificationsOn) TextMuted else MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                )
                if (!notificationsOn) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }) { Text(stringResource(R.string.open_settings)) }
                }
            }

            AboutCard(stringResource(R.string.data_section)) {
                Text(stringResource(R.string.data_espn), color = TextMuted, fontSize = 13.sp)
                Text(stringResource(R.string.data_hoops), color = TextMuted, fontSize = 13.sp)
                Text(stringResource(R.string.data_disclaimer), color = TextMuted, fontSize = 13.sp)
            }

            AboutCard(stringResource(R.string.privacy_section)) {
                Text(stringResource(R.string.privacy_body), color = TextMuted, fontSize = 13.sp)
            }

            AboutCard(stringResource(R.string.code_section)) {
                Text(
                    stringResource(R.string.code_repo),
                    color = Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri(REPO_URL) } }.padding(vertical = 6.dp),
                )
                Text(
                    stringResource(R.string.code_issues),
                    color = Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri(ISSUES_URL) } }.padding(vertical = 6.dp),
                )
                Text(stringResource(R.string.code_license), color = TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.heightIn(min = 24.dp))
        }
    }
}

@Composable
private fun AboutCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}
