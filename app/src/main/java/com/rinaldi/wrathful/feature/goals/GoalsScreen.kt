package com.rinaldi.wrathful.feature.goals

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.ListRow
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.ui.formatMonth
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.repository.GoalItem
import com.rinaldi.wrathful.data.repository.GoalRepository
import com.rinaldi.wrathful.domain.BudgetMath
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.GoalDetailKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class GoalsState(val goals: List<GoalItem>) {
    val totalSaved: Long get() = goals.sumOf { it.progress.saved }
    val totalTarget: Long get() = goals.sumOf { it.progress.target }
    val reachedCount: Int get() = goals.count { it.progress.reached }
}

@HiltViewModel
class GoalsViewModel @Inject constructor(goals: GoalRepository) : ViewModel() {
    val state: StateFlow<GoalsState?> = goals.goals
        // Yang belum tercapai di atas, urut progres tertinggi dulu (paling dekat garis finis).
        .map { list -> GoalsState(list.sortedWith(compareBy<GoalItem> { it.progress.reached }.thenByDescending { it.progress.fraction })) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun GoalsScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    header: @Composable () -> Unit = { PageTitle(stringResource(R.string.goals_title)) },
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    val colors = WrathfulTheme.colors
    TabContent(innerPadding) {
        item { header() }
        if (s == null) return@TabContent
        if (s.goals.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Flag,
                    title = stringResource(R.string.goals_empty_title),
                    body = stringResource(R.string.goals_empty_body),
                    actionLabel = stringResource(R.string.add_goal),
                    onAction = { actions.onAdd(AddAction.Goal) },
                )
            }
            return@TabContent
        }
        item {
            HeroStatCard(
                label = stringResource(R.string.goals_total_saved),
                amountMinor = s.totalSaved,
                badge = s.reachedCount.takeIf { it > 0 }?.let { n -> { StatusPill(pluralStringResource(R.plurals.goals_reached, n, n)) } },
                progress = if (s.totalTarget > 0) s.totalSaved.toFloat() / s.totalTarget else 0f,
                progressColor = colors.positive,
                rows = listOf(
                    StatRow(stringResource(R.string.goals_total_target), s.totalTarget),
                    StatRow(stringResource(R.string.goals_total_left), (s.totalTarget - s.totalSaved).coerceAtLeast(0)),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        items(s.goals, key = { it.goal.id }) { item ->
            val p = item.progress
            ListRow(
                icon = if (p.reached) Icons.Outlined.CheckCircle else Icons.Outlined.Flag,
                tint = if (p.reached) colors.positive else CategoryPalette.teal,
                title = item.goal.name,
                subtitle = when {
                    p.reached -> stringResource(R.string.goal_reached)
                    p.eta != null -> stringResource(R.string.goal_eta, formatMonth(p.eta))
                    else -> stringResource(R.string.goal_of_target, money(p.target))
                },
                amountMinor = p.saved,
                caption = "${BudgetMath.percent(p.saved, p.target)}%",
                progress = p.fraction,
                progressColor = if (p.reached) colors.positive else CategoryPalette.teal,
                onClick = { actions.navigate(GoalDetailKey(item.goal.id)) },
            )
        }
    }
}
