package com.rinaldi.wrathful.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.FloatingNav
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.feature.account.AccountScreen
import com.rinaldi.wrathful.feature.assets.AssetFormScreen
import com.rinaldi.wrathful.feature.assets.AssetsScreen
import com.rinaldi.wrathful.feature.automation.AutomationSettingsScreen
import com.rinaldi.wrathful.feature.automation.InboxScreen
import com.rinaldi.wrathful.feature.automation.ParserTestScreen
import com.rinaldi.wrathful.feature.bills.BillFormScreen
import com.rinaldi.wrathful.feature.bills.BillsScreen
import com.rinaldi.wrathful.feature.budget.BudgetScreen
import com.rinaldi.wrathful.feature.categories.CategoriesScreen
import com.rinaldi.wrathful.feature.categories.CategoriesViewModel
import com.rinaldi.wrathful.core.ui.LocalCategories
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rinaldi.wrathful.feature.debts.DebtDetailScreen
import com.rinaldi.wrathful.feature.debts.DebtFormScreen
import com.rinaldi.wrathful.feature.debts.DebtsScreen
import com.rinaldi.wrathful.feature.goals.GoalDetailScreen
import com.rinaldi.wrathful.feature.goals.GoalFormScreen
import com.rinaldi.wrathful.feature.goals.GoalsScreen
import com.rinaldi.wrathful.feature.loans.InstallmentFormScreen
import com.rinaldi.wrathful.feature.loans.LoansScreen
import com.rinaldi.wrathful.feature.loans.MortgageDetailScreen
import com.rinaldi.wrathful.feature.loans.MortgageFormScreen
import com.rinaldi.wrathful.feature.overview.OverviewScreen
import com.rinaldi.wrathful.feature.spending.EntryFormScreen
import com.rinaldi.wrathful.feature.spending.SpendingScreen
import com.rinaldi.wrathful.feature.wallet.CardDetailScreen
import com.rinaldi.wrathful.feature.wallet.CardFormScreen
import com.rinaldi.wrathful.feature.wallet.WalletScreen

/** Aksi yang dibagikan ke semua layar. */
class ShellActions(
    val navigate: (NavKey) -> Unit,
    val back: () -> Unit,
    val onAdd: (AddAction) -> Unit,
    val onToggleHideAmounts: () -> Unit,
    val onExitDemo: () -> Unit,
    /**
     * Buka bagian utama (boleh dengan sub-halaman, mis. `BillsKey("receivable")`) sebagai akar
     * tumpukan baru; dipakai speed-dial, dropdown judul, strip, dan tile Ringkasan.
     */
    val openRoot: (NavKey) -> Unit,
)

/** Snackbar milik shell, dipakai layar yang perlu memberi kabar singkat (mis. ekspor selesai). */
val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

/** true saat database berisi data contoh. */
val LocalDemoMode = compositionLocalOf { false }

private enum class Overlay { None, Sections, Add }

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun WrathfulAppShell(
    startTab: TopLevelDestination,
    pendingDestination: NavKey?,
    onPendingConsumed: () -> Unit,
    onToggleHideAmounts: () -> Unit,
    onExitDemo: () -> Unit,
) {
    val backStack = rememberNavBackStack(startTab.key)
    // Tujuan dari onboarding/notifikasi dibuka di atas bagian pembuka, sekali saja.
    LaunchedEffect(pendingDestination) {
        if (pendingDestination != null) {
            if (backStack.lastOrNull() != pendingDestination) backStack.add(pendingDestination)
            onPendingConsumed()
        }
    }
    val top = backStack.lastOrNull()
    val atTopLevel = TopLevelDestination.of(top) != null
    // Bagian aktif = bagian akar terakhir di tumpukan (layar detail tetap "milik" bagian itu).
    val current = backStack.asReversed().firstNotNullOfOrNull { TopLevelDestination.of(it) } ?: TopLevelDestination.Overview
    // Ikon tombol kiri = bagian terakhir yang dibuka selain Ringkasan (Ringkasan punya tombol sendiri).
    var lastSection by rememberSaveable { mutableStateOf(TopLevelDestination.Spending) }
    LaunchedEffect(current) { if (current != TopLevelDestination.Overview) lastSection = current }
    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    val sheetStrategy = remember { BottomSheetSceneStrategy<NavKey>() }
    val sheet = remember { BottomSheetSceneStrategy.bottomSheet() }
    val snackbarHostState = remember { SnackbarHostState() }
    val categoriesViewModel: CategoriesViewModel = hiltViewModel()
    val categories by categoriesViewModel.categories.collectAsStateWithLifecycle()
    val colors = WrathfulTheme.colors

    val openRoot: (NavKey) -> Unit = { key ->
        overlay = Overlay.None
        if (backStack.lastOrNull() != key) {
            // Bagian = akar tumpukan sendiri; pindah bagian/sub-halaman mengganti seluruh tumpukan.
            backStack.add(key)
            backStack.removeAll { it != key }
        }
    }

    val actions = remember(onToggleHideAmounts, onExitDemo) {
        ShellActions(
            navigate = { key -> backStack.add(key) },
            back = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            onAdd = { action ->
                overlay = Overlay.None
                backStack.add(action.target())
            },
            onToggleHideAmounts = onToggleHideAmounts,
            onExitDemo = onExitDemo,
            openRoot = openRoot,
        )
    }

    val navVisible = atTopLevel && !WindowInsets.isImeVisible
    LaunchedEffect(navVisible) { if (!navVisible) overlay = Overlay.None }
    BackHandler(enabled = overlay != Overlay.None) { overlay = Overlay.None }

    Scaffold(
        containerColor = colors.page,
        snackbarHost = {
            // Di atas navigasi mengambang supaya tidak tertutup.
            SnackbarHost(snackbarHostState, Modifier.padding(bottom = if (navVisible) NAV_CLEARANCE else 0.dp))
        },
    ) { innerPadding ->
        CompositionLocalProvider(
            LocalSnackbarHostState provides snackbarHostState,
            LocalCategories provides categories,
        ) {
            Box(Modifier.fillMaxSize()) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { actions.back() },
                    sceneStrategies = listOf(sheetStrategy),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        entry<OverviewKey> { OverviewScreen(innerPadding, actions) }
                        entry<WalletKey> { key -> WalletSection(key, innerPadding, actions) }
                        entry<SpendingKey> { SpendingScreen(innerPadding, actions) }
                        entry<BillsKey> { key -> BillsSection(key, innerPadding, actions) }
                        entry<AssetsKey> { key -> AssetsSection(key, innerPadding, actions) }
                        entry<BudgetKey> { BudgetScreen(innerPadding, actions) }
                        entry<AccountKey> { AccountScreen(innerPadding, actions) }
                        // Layar non-bagian punya Scaffold sendiri, jadi tidak memakai innerPadding.
                        entry<CardDetailKey> { CardDetailScreen(it, actions) }
                        // Form tampil sebagai bottom sheet di atas layar asalnya.
                        entry<CardFormKey>(metadata = sheet) { CardFormScreen(it, actions) }
                        entry<EntryFormKey>(metadata = sheet) { EntryFormScreen(it, actions) }
                        entry<BillFormKey>(metadata = sheet) { BillFormScreen(it, actions) }
                        entry<AssetFormKey>(metadata = sheet) { AssetFormScreen(it, actions) }
                        entry<GoalDetailKey> { GoalDetailScreen(it, actions) }
                        entry<GoalFormKey>(metadata = sheet) { GoalFormScreen(it, actions) }
                        entry<InstallmentFormKey>(metadata = sheet) { InstallmentFormScreen(it, actions) }
                        entry<MortgageFormKey>(metadata = sheet) { MortgageFormScreen(it, actions) }
                        entry<MortgageDetailKey> { MortgageDetailScreen(it, actions) }
                        entry<DebtDetailKey> { DebtDetailScreen(it, actions) }
                        entry<DebtFormKey>(metadata = sheet) { DebtFormScreen(it, actions) }
                        entry<InboxKey> { InboxScreen(actions) }
                        entry<AutomationKey> { AutomationSettingsScreen(actions) }
                        entry<ParserTestKey> { ParserTestScreen(actions) }
                        entry<CategoriesKey> { CategoriesScreen(innerPadding, actions) }
                    },
                )
                if (navVisible) {
                    NavScrim(visible = overlay != Overlay.None, onDismiss = { overlay = Overlay.None })
                    SpeedDial(
                        visible = overlay == Overlay.Sections,
                        sections = TopLevelDestination.speedDial,
                        current = current,
                        onSelect = { dest -> openRoot(dest.key) },
                    )
                    AddPopover(visible = overlay == Overlay.Add, onSelect = actions.onAdd)
                    val sectionsOpen = overlay == Overlay.Sections
                    val addOpen = overlay == Overlay.Add
                    FloatingNav(
                        leftIcon = if (sectionsOpen) Icons.Filled.Close else lastSection.selectedIcon,
                        leftDescription = if (sectionsOpen) stringResource(R.string.nav_close_sections)
                        else stringResource(R.string.nav_open_sections, stringResource(current.label)),
                        onLeft = { overlay = if (sectionsOpen) Overlay.None else Overlay.Sections },
                        addIcon = if (addOpen) Icons.Filled.Close else Icons.Filled.Add,
                        addDescription = stringResource(if (addOpen) R.string.nav_close_add else R.string.add),
                        onAdd = { overlay = if (addOpen) Overlay.None else Overlay.Add },
                        gridIcon = TopLevelDestination.Overview.icon,
                        gridDescription = stringResource(R.string.overview_title),
                        onGrid = { openRoot(OverviewKey) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Bagian dengan sub-halaman

/** Judul bagian + ▾: memilih sub-halaman mengganti akar tumpukan dengan key sub-halaman itu. */
@Composable
private fun <S : SubPage> SubPageTitle(entries: List<S>, selected: S, actions: ShellActions, keyOf: (S) -> NavKey) {
    com.rinaldi.wrathful.core.designsystem.component.DropdownPageTitle(
        options = entries,
        selected = selected,
        optionLabel = { stringResource(it.label) },
        optionIcon = { it.icon },
        onSelect = { actions.openRoot(keyOf(it)) },
    )
}

@Composable
private fun WalletSection(key: WalletKey, innerPadding: PaddingValues, actions: ShellActions) {
    val sub = WalletSub.of(key.sub)
    val header: @Composable () -> Unit = { SubPageTitle(WalletSub.entries, sub, actions) { WalletKey(it.id) } }
    val type = when (sub) {
        WalletSub.All -> null
        WalletSub.Credit -> CardType.Credit
        WalletSub.Debit -> CardType.Debit
        WalletSub.PayLater -> CardType.PayLater
    }
    WalletScreen(innerPadding, actions, type = type, header = header)
}

@Composable
private fun BillsSection(key: BillsKey, innerPadding: PaddingValues, actions: ShellActions) {
    val sub = BillsSub.of(key.sub)
    val header: @Composable () -> Unit = { SubPageTitle(BillsSub.entries, sub, actions) { BillsKey(it.id) } }
    when (sub) {
        BillsSub.Bills -> BillsScreen(innerPadding, actions, header = header)
        BillsSub.Mortgage -> LoansScreen(innerPadding, actions, kind = LoanKind.Mortgage, header = header)
        BillsSub.Installment -> LoansScreen(innerPadding, actions, kind = LoanKind.Installment, header = header)
        BillsSub.Receivable -> DebtsScreen(innerPadding, actions, kind = DebtKind.Receivable, header = header)
        BillsSub.Borrowing -> DebtsScreen(innerPadding, actions, kind = DebtKind.Borrowing, header = header)
    }
}

@Composable
private fun AssetsSection(key: AssetsKey, innerPadding: PaddingValues, actions: ShellActions) {
    val sub = AssetsSub.of(key.sub)
    val header: @Composable () -> Unit = { SubPageTitle(AssetsSub.entries, sub, actions) { AssetsKey(it.id) } }
    when (sub) {
        AssetsSub.Assets -> AssetsScreen(innerPadding, actions, netWorth = false, header = header)
        AssetsSub.NetWorth -> AssetsScreen(innerPadding, actions, netWorth = true, header = header)
        AssetsSub.Goals -> GoalsScreen(innerPadding, actions, header = header)
    }
}

/** Ruang bawah yang ditempati navigasi mengambang (tombol 64dp + jarak 16dp + celah). */
private val NAV_CLEARANCE = 96.dp

private fun AddAction.target(): NavKey = when (this) {
    AddAction.Transaction -> EntryFormKey()
    AddAction.Card -> CardFormKey()
    AddAction.Bill -> BillFormKey()
    AddAction.Asset -> AssetFormKey()
    AddAction.Goal -> GoalFormKey()
    AddAction.Installment -> InstallmentFormKey()
    AddAction.Mortgage -> MortgageFormKey()
    AddAction.Debt -> DebtFormKey(DebtKind.Receivable.key)
}

/**
 * Padding konten bagian: inset sistem + ruang agar navigasi mengambang tidak menutupi baris
 * terakhir (UI spec §3.6: minimal 96dp).
 */
fun PaddingValues.withFabClearance(): PaddingValues = PaddingValues(
    top = calculateTopPadding(),
    bottom = calculateBottomPadding() + NAV_CLEARANCE + 8.dp,
)
