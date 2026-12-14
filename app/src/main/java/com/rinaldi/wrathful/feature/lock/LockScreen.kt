package com.rinaldi.wrathful.feature.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.security.AuthResult
import com.rinaldi.wrathful.core.security.rememberAuthenticator

/** Layar penutup saat app terkunci. Prompt muncul otomatis sekali; tombol untuk mencoba lagi. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val authenticate = rememberAuthenticator()
    val title = stringResource(R.string.lock_prompt_title)
    var failed by rememberSaveable { mutableStateOf(false) }
    val prompt = {
        authenticate(title, null) { result ->
            when (result) {
                AuthResult.Success -> onUnlocked()
                AuthResult.Cancelled -> Unit
                AuthResult.Error -> failed = true
            }
        }
    }
    LaunchedEffect(Unit) { prompt() }

    val colors = WrathfulTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page)
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Lock, null, tint = colors.accent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(Spacing.lg))
        Text(stringResource(R.string.lock_title), style = WrathfulTheme.type.sectionHeader, color = colors.textPrimary)
        Spacer(Modifier.height(Spacing.sm))
        Text(
            stringResource(if (failed) R.string.lock_failed else R.string.lock_body),
            style = WrathfulTheme.type.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xl))
        Button(onClick = prompt, colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
            Text(stringResource(R.string.lock_unlock))
        }
    }
}
