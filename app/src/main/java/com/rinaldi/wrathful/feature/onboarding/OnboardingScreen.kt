package com.rinaldi.wrathful.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AccentPicker
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.Accent
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.feature.account.CurrencySelect
import com.rinaldi.wrathful.ui.AssetFormKey
import com.rinaldi.wrathful.ui.CardFormKey
import com.rinaldi.wrathful.ui.EntryFormKey

private enum class Step { Welcome, Basics, FirstThing }

/**
 * Onboarding tiga langkah yang tidak memaksa mengisi apa pun: setiap langkah punya jalan keluar.
 * [onPreviewAccent] menerapkan aksen langsung supaya pengguna melihat hasilnya.
 */
@Composable
fun OnboardingScreen(
    initialCurrency: Currency,
    accent: Accent,
    busy: Boolean,
    onPreviewAccent: (Accent) -> Unit,
    onFinish: (Currency, Accent, NavKey?) -> Unit,
    onTryDemo: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(Step.Welcome) }
    var currency by rememberSaveable { mutableStateOf(initialCurrency) }
    val colors = WrathfulTheme.colors

    BackHandler(enabled = step != Step.Welcome) { step = Step.entries[step.ordinal - 1] }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.page)
            .safeDrawingPadding(),
    ) {
        if (busy) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = colors.accent)
                Spacer(Modifier.height(Spacing.md))
                Text(stringResource(R.string.demo_preparing), style = WrathfulTheme.type.body, color = colors.textSecondary)
            }
            return@Box
        }
        AnimatedContent(targetState = step, label = "onboarding") { s ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            ) {
                StepDots(s)
                Spacer(Modifier.height(Spacing.xl))
                when (s) {
                    Step.Welcome -> Welcome(onStart = { step = Step.Basics }, onTryDemo = onTryDemo)
                    Step.Basics -> Basics(
                        currency = currency,
                        onCurrency = { currency = it },
                        accent = accent,
                        onAccent = onPreviewAccent,
                        onNext = { step = Step.FirstThing },
                    )
                    Step.FirstThing -> FirstThing { next -> onFinish(currency, accent, next) }
                }
            }
        }
    }
}

@Composable
private fun StepDots(step: Step) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Step.entries.forEach {
            Box(
                Modifier
                    .size(width = if (it == step) 22.dp else 8.dp, height = 8.dp)
                    .background(if (it.ordinal <= step.ordinal) colors.accent else colors.surfaceHigh, Shapes.pill),
            )
        }
    }
}

@Composable
private fun Title(text: String, body: String) {
    Text(text, style = WrathfulTheme.type.pageTitle, color = WrathfulTheme.colors.textPrimary, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(Spacing.md))
    Text(body, style = WrathfulTheme.type.body, color = WrathfulTheme.colors.textSecondary)
    Spacer(Modifier.height(Spacing.xl))
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = WrathfulTheme.colors.accent, contentColor = WrathfulTheme.colors.onAccent),
    ) {
        Text(text, style = WrathfulTheme.type.rowTitle)
        Spacer(Modifier.width(Spacing.sm))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
    }
}

@Composable
private fun Welcome(onStart: () -> Unit, onTryDemo: () -> Unit) {
    Box(
        Modifier
            .size(72.dp)
            .background(WrathfulTheme.colors.surface, Shapes.card),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = Color.Unspecified, modifier = Modifier.size(72.dp))
    }
    Spacer(Modifier.height(Spacing.xl))
    Title(stringResource(R.string.onb_welcome_title), stringResource(R.string.onb_welcome_body))
    PrimaryButton(stringResource(R.string.onb_start), onStart)
    Spacer(Modifier.height(Spacing.md))
    OutlinedButton(
        onClick = onTryDemo,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) { Text(stringResource(R.string.onb_try_demo), style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary) }
    Spacer(Modifier.height(Spacing.md))
    Text(stringResource(R.string.onb_private_note), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Basics(currency: Currency, onCurrency: (Currency) -> Unit, accent: Accent, onAccent: (Accent) -> Unit, onNext: () -> Unit) {
    Title(stringResource(R.string.onb_basics_title), stringResource(R.string.onb_basics_body))
    CurrencySelect(selected = currency, onSelect = onCurrency, supporting = stringResource(R.string.onb_currency_help))
    Spacer(Modifier.height(Spacing.lg))
    Text(stringResource(R.string.account_accent), style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary)
    AccentPicker(selected = accent, onSelect = onAccent)
    Spacer(Modifier.height(Spacing.xl))
    PrimaryButton(stringResource(R.string.onb_next), onNext)
}

private data class Choice(val title: Int, val body: Int, val icon: ImageVector, val color: Color, val key: NavKey?)

@Composable
private fun FirstThing(onChoose: (NavKey?) -> Unit) {
    Title(stringResource(R.string.onb_first_title), stringResource(R.string.onb_first_body))
    val choices = listOf(
        Choice(R.string.onb_first_txn, R.string.onb_first_txn_desc, Icons.Outlined.SwapVert, CategoryPalette.orange, EntryFormKey()),
        Choice(R.string.onb_first_asset, R.string.onb_first_asset_desc, Icons.Outlined.Savings, CategoryPalette.green, AssetFormKey()),
        Choice(R.string.onb_first_card, R.string.onb_first_card_desc, Icons.Outlined.CreditCard, CategoryPalette.blue, CardFormKey()),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
        choices.forEach { c ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(WrathfulTheme.colors.surface, Shapes.card)
                    .clickable(role = Role.Button) { onChoose(c.key) }
                    .padding(Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(c.icon, c.color)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(c.title), style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary)
                    Text(stringResource(c.body), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
                }
            }
        }
        TextButton(onClick = { onChoose(null) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Schedule, null)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.onb_later))
        }
    }
}
