package br.com.cestinha.ui.settings

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.REMINDER_LEAD_OPTIONS
import br.com.cestinha.data.SettingsStore
import br.com.cestinha.data.ThemeMode
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SettingsStore,
    onBack: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme by settings.theme.collectAsStateWithLifecycle()
    val reminderLead by settings.reminderLead.collectAsStateWithLifecycle()
    val locale = appLocale()
    val context = LocalContext.current
    val notificationsOn = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }

    Column(modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsCard(stringResource(R.string.settings_language)) {
                LanguagePill(locale.language)
            }

            SettingsCard(stringResource(R.string.settings_theme)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(stringResource(R.string.theme_dark), theme == ThemeMode.DARK, Modifier.weight(1f)) {
                        settings.setTheme(ThemeMode.DARK)
                    }
                    ChoiceChip(stringResource(R.string.theme_light), theme == ThemeMode.LIGHT, Modifier.weight(1f)) {
                        settings.setTheme(ThemeMode.LIGHT)
                    }
                }
            }

            SettingsCard(stringResource(R.string.settings_reminder_title)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    REMINDER_LEAD_OPTIONS.forEach { minutes ->
                        val label = when (minutes) {
                            15 -> stringResource(R.string.reminder_15)
                            30 -> stringResource(R.string.reminder_30)
                            60 -> stringResource(R.string.reminder_60)
                            else -> stringResource(R.string.reminder_120)
                        }
                        ChoiceChip(label, reminderLead == minutes) { settings.setReminderLead(minutes) }
                    }
                }
            }

            SettingsCard(stringResource(R.string.notifications_section)) {
                Text(
                    stringResource(if (notificationsOn) R.string.notifications_on else R.string.notifications_off),
                    color = if (notificationsOn) TextMuted else MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                )
                if (!notificationsOn) {
                    TextButton(onClick = {
                        val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }) { Text(stringResource(R.string.open_settings)) }
                }
            }

            SettingsCard(stringResource(R.string.settings_about)) {
                Text(
                    stringResource(R.string.settings_about),
                    color = Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onAbout).padding(vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) Accent else Color.Transparent)
            .border(1.dp, if (selected) Accent else TextMuted.copy(alpha = .5f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
fun LanguagePill(language: String) {
    Row(Modifier.clip(CircleShape).background(Surface), verticalAlignment = Alignment.CenterVertically) {
        LanguageChoice("PT", stringResource(R.string.portuguese), language == "pt") {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("pt-BR"))
        }
        Text(stringResource(R.string.language_separator), color = TextMuted)
        LanguageChoice("EN", stringResource(R.string.english), language == "en") {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        }
    }
}

@Composable
private fun LanguageChoice(label: String, accessibility: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics {
            contentDescription = accessibility
            selected = active
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) Accent else TextMuted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
    }
}
