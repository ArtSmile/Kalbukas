package app.kalbukas.ui.shop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.PurchaseResult
import app.kalbukas.domain.model.ShopCatalogItem
import app.kalbukas.domain.model.ShopItem
import app.kalbukas.domain.model.ShopItemKind
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.ShopRepository
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class ShopUiState(
    val balance: Int = 0,
    val activeBoosterUntil: Instant? = null,
    val activeTheme: String = UserSettings.DEFAULT_COLOR_THEME,
    val items: List<ShopCatalogItem> = emptyList(),
)

@HiltViewModel
class ShopViewModel
    @Inject
    constructor(
        private val shop: ShopRepository,
        gamification: GamificationRepository,
        settings: SettingsRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val state: StateFlow<ShopUiState> =
            combine(
                gamification.observeBalance(),
                gamification.observeActiveBoosterUntil(),
                settings.settings,
                shop.observeCatalog(),
            ) { balance, booster, s, catalog ->
                ShopUiState(balance, booster, s.colorTheme, catalog)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShopUiState())

        private val _effects = Channel<PurchaseResult>(Channel.BUFFERED)
        val effects = _effects.receiveAsFlow()

        fun buy(itemId: String) {
            viewModelScope.launch {
                val res = shop.buy(itemId, clock.instant())
                _effects.send(res)
            }
        }

        fun equipTheme(itemId: String) {
            viewModelScope.launch { shop.equipTheme(itemId) }
        }

        fun toggleAccessory(itemId: String) {
            viewModelScope.launch { shop.toggleAccessory(itemId) }
        }

        fun remainingBoosterMinutes(until: Instant): Long =
            Duration.between(clock.instant(), until).toMinutes().coerceAtLeast(1L)
    }

@Composable
fun ShopRoute(
    onBack: () -> Unit,
    viewModel: ShopViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberKalbukasHaptics()
    val msgOk = stringResource(R.string.shop_purchased)
    val msgBalance = stringResource(R.string.shop_err_balance)
    val msgMax = stringResource(R.string.shop_err_max)
    val msgOwned = stringResource(R.string.shop_err_owned)
    val msgHearts = stringResource(R.string.shop_err_hearts)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { res ->
            val msg =
                when (res) {
                    is PurchaseResult.Success -> {
                        haptics.confirm()
                        msgOk
                    }

                    PurchaseResult.NotEnoughGintarai -> {
                        haptics.reject()
                        msgBalance
                    }

                    PurchaseResult.MaxOwnedReached -> {
                        msgMax
                    }

                    PurchaseResult.AlreadyOwned -> {
                        msgOwned
                    }

                    PurchaseResult.HeartsAlreadyFull -> {
                        msgHearts
                    }

                    PurchaseResult.ItemNotFound -> {
                        null
                    }
                }
            if (msg != null) snackbar.showSnackbar(msg)
        }
    }

    ShopScreen(
        state = state,
        boosterMinutes = state.activeBoosterUntil?.let(viewModel::remainingBoosterMinutes),
        snackbarHostState = snackbar,
        onBuy = viewModel::buy,
        onEquipTheme = viewModel::equipTheme,
        onToggleAccessory = viewModel::toggleAccessory,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    state: ShopUiState,
    boosterMinutes: Long?,
    snackbarHostState: SnackbarHostState,
    onBuy: (String) -> Unit,
    onEquipTheme: (String) -> Unit,
    onToggleAccessory: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.shop_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    val balanceLabel = stringResource(R.string.shop_balance, state.balance)
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier =
                            Modifier
                                .padding(end = 16.dp)
                                .semantics(mergeDescendants = true) { contentDescription = balanceLabel },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_star),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                "${state.balance}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (boosterMinutes != null) {
                item(key = "booster-banner") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = KalbukasTheme.colors.warningContainer,
                        border = BorderStroke(1.dp, KalbukasTheme.colors.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.shop_booster_active, boosterMinutes.toInt()),
                            style = MaterialTheme.typography.titleSmall,
                            color = KalbukasTheme.colors.onWarningContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
            item(key = "default-theme") {
                val active = state.activeTheme == UserSettings.DEFAULT_COLOR_THEME
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border =
                        BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.shop_theme_default),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                stringResource(R.string.shop_theme_default_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (active) {
                            TintedPill(
                                text = stringResource(R.string.shop_equipped),
                                containerColor = KalbukasTheme.colors.successContainer,
                                contentColor = KalbukasTheme.colors.onSuccessContainer,
                            )
                        } else {
                            OutlinedButton(onClick = { onEquipTheme(UserSettings.DEFAULT_COLOR_THEME) }) {
                                Text(stringResource(R.string.shop_equip))
                            }
                        }
                    }
                }
            }
            items(state.items, key = { it.item.id }) { catalog ->
                ShopItemCard(
                    catalog = catalog,
                    canAfford = state.balance >= catalog.item.price,
                    onBuy = { onBuy(catalog.item.id) },
                    onEquipTheme = { onEquipTheme(catalog.item.id) },
                    onToggleAccessory = { onToggleAccessory(catalog.item.id) },
                )
            }
        }
    }
}

@Composable
private fun ShopItemCard(
    catalog: ShopCatalogItem,
    canAfford: Boolean,
    onBuy: () -> Unit,
    onEquipTheme: () -> Unit,
    onToggleAccessory: () -> Unit,
) {
    val item = catalog.item
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, if (catalog.equipped) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.titleRu, style = MaterialTheme.typography.titleMedium)
                    item.descriptionRu?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                if (item.kind == ShopItemKind.STREAK_FREEZE) {
                    TintedPill(text = stringResource(R.string.shop_owned_count, catalog.ownedCount, item.maxOwned ?: 2))
                } else if (catalog.equipped) {
                    TintedPill(
                        text = stringResource(R.string.shop_equipped),
                        containerColor = baltic.successContainer,
                        contentColor = baltic.onSuccessContainer,
                    )
                }
            }
            when (item.kind) {
                ShopItemKind.THEME -> {
                    if (catalog.isOwned) {
                        if (!catalog.equipped) {
                            FilledTonalButton(
                                onClick = onEquipTheme,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.shop_equip))
                            }
                        }
                    } else {
                        BuyButton(item.price, canAfford, onBuy)
                    }
                }

                ShopItemKind.MASCOT_ACCESSORY -> {
                    if (catalog.isOwned) {
                        OutlinedButton(
                            onClick = onToggleAccessory,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(if (catalog.equipped) R.string.shop_unequip else R.string.shop_equip))
                        }
                    } else {
                        BuyButton(item.price, canAfford, onBuy)
                    }
                }

                ShopItemKind.STREAK_FREEZE -> {
                    val maxed = catalog.ownedCount >= (item.maxOwned ?: 2)
                    if (!maxed) BuyButton(item.price, canAfford, onBuy)
                }

                ShopItemKind.XP_BOOST, ShopItemKind.HEART_REFILL -> {
                    BuyButton(item.price, canAfford, onBuy)
                }
            }
        }
    }
}

@Composable
private fun BuyButton(
    price: Int,
    canAfford: Boolean,
    onBuy: () -> Unit,
) {
    Button(
        onClick = onBuy,
        enabled = canAfford,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(stringResource(R.string.shop_buy, price))
    }
}

private val previewShop =
    ShopUiState(
        balance = 240,
        items =
            listOf(
                ShopCatalogItem(
                    ShopItem(
                        "shop.freeze",
                        ShopItemKind.STREAK_FREEZE,
                        200,
                        "Заморозка серии",
                        "Сохранит серию",
                        2,
                        null,
                        null,
                        null,
                    ),
                    ownedCount = 1,
                    activeUntil = null,
                    equipped = false,
                ),
                ShopCatalogItem(
                    ShopItem(
                        "acc.scarf_amber",
                        ShopItemKind.MASCOT_ACCESSORY,
                        150,
                        "Янтарный шарф",
                        "Для Kalbukas",
                        null,
                        null,
                        null,
                        "NECK",
                    ),
                    ownedCount = 1,
                    activeUntil = null,
                    equipped = true,
                ),
            ),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ShopLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        ShopScreen(previewShop, 12L, SnackbarHostState(), {}, {}, {}, {})
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ShopDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        ShopScreen(previewShop, null, SnackbarHostState(), {}, {}, {}, {})
    }
}
