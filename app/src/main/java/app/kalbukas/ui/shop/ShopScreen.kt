package app.kalbukas.ui.shop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.ShopRepository
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasHeroBanner
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.SectionHeading
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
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
    val items: List<ShopCatalogItem> = emptyList(),
)

@HiltViewModel
class ShopViewModel
    @Inject
    constructor(
        private val shop: ShopRepository,
        gamification: GamificationRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val state: StateFlow<ShopUiState> =
            combine(
                gamification.observeBalance(),
                gamification.observeActiveBoosterUntil(),
                shop.observeCatalog(),
            ) { balance, booster, catalog ->
                ShopUiState(balance, booster, catalog)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShopUiState())

        private val _effects = Channel<PurchaseResult>(Channel.BUFFERED)
        val effects = _effects.receiveAsFlow()

        fun buy(itemId: String) {
            viewModelScope.launch {
                val res = shop.buy(itemId, clock.instant())
                _effects.send(res)
            }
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
        onBack = {
            haptics.tap()
            onBack()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    state: ShopUiState,
    boosterMinutes: Long?,
    snackbarHostState: SnackbarHostState,
    onBuy: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val perks =
        state.items.filter {
            it.item.kind == ShopItemKind.STREAK_FREEZE ||
                it.item.kind == ShopItemKind.XP_BOOST ||
                it.item.kind == ShopItemKind.HEART_REFILL
        }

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
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier =
                            Modifier
                                .padding(end = 16.dp)
                                .semantics(mergeDescendants = true) { contentDescription = balanceLabel },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
            item(key = "hero") {
                ShopHeroCard(state.balance)
            }
            item(key = "booster-banner") {
                AnimatedVisibility(
                    visible = boosterMinutes != null,
                    enter = expandVertically() + fadeIn(),
                ) {
                    boosterMinutes?.let { mins ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = KalbukasTheme.colors.warningContainer,
                            border = BorderStroke(1.dp, KalbukasTheme.colors.warning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_flame),
                                    contentDescription = null,
                                    tint = KalbukasTheme.colors.warning,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(R.string.shop_booster_active, mins.toInt()),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = KalbukasTheme.colors.onWarningContainer,
                                )
                            }
                        }
                    }
                }
            }
            if (perks.isNotEmpty()) {
                item(key = "sec-perks") {
                    SectionHeading(
                        stringResource(R.string.shop_section_perks),
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                    )
                }
                items(perks, key = { it.item.id }) { catalog ->
                    ShopItemCard(
                        catalog = catalog,
                        canAfford = state.balance >= catalog.item.price,
                        onBuy = { onBuy(catalog.item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopHeroCard(balance: Int) {
    val baltic = KalbukasTheme.colors
    KalbukasHeroBanner(dark = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(64.dp)
                        .background(baltic.unitBanner, RoundedCornerShape(20.dp))
                        .border(1.5.dp, baltic.bannerAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_star),
                    contentDescription = null,
                    tint = baltic.bannerAccent,
                    modifier = Modifier.size(34.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.shop_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.shop_balance, balance),
                    style = MaterialTheme.typography.titleSmall,
                    color = baltic.bannerAccent,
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
) {
    val item = catalog.item
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "shop-card-${item.id}",
    )

    KalbukasCard(
        borderColor = if (catalog.equipped) scheme.primary else scheme.outlineVariant,
        borderWidth = if (catalog.equipped) 1.5.dp else 1.dp,
        modifier = Modifier.fillMaxWidth().scale(scale),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShopItemLeading(item)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.titleRu, style = MaterialTheme.typography.titleMedium)
                    item.descriptionRu?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                if (item.kind == ShopItemKind.STREAK_FREEZE) {
                    TintedPill(text = stringResource(R.string.shop_owned_count, catalog.ownedCount, item.maxOwned ?: 2))
                }
            }
            when (item.kind) {
                ShopItemKind.STREAK_FREEZE -> {
                    val maxed = catalog.ownedCount >= (item.maxOwned ?: 2)
                    if (!maxed) BuyButton(item.price, canAfford, interactionSource, onBuy)
                }

                ShopItemKind.XP_BOOST, ShopItemKind.HEART_REFILL -> {
                    BuyButton(item.price, canAfford, interactionSource, onBuy)
                }
            }
        }
    }
}

@Composable
private fun ShopItemLeading(item: ShopItem) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    when (item.kind) {
        ShopItemKind.STREAK_FREEZE -> {
            IconBadge(R.drawable.ic_lock, scheme.tertiary)
        }

        ShopItemKind.XP_BOOST -> {
            IconBadge(R.drawable.ic_flame, baltic.streak)
        }

        ShopItemKind.HEART_REFILL -> {
            IconBadge(R.drawable.ic_heart, scheme.error)
        }
    }
}

@Composable
private fun IconBadge(
    iconRes: Int,
    accent: Color,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).background(accent.copy(alpha = 0.14f), CircleShape),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun BuyButton(
    price: Int,
    canAfford: Boolean,
    @Suppress("UNUSED_PARAMETER") interactionSource: MutableInteractionSource,
    onBuy: () -> Unit,
) {
    PrimaryPillButton(
        onClick = onBuy,
        enabled = canAfford,
        modifier = Modifier.fillMaxWidth(),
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
                        "shop.boost2x",
                        ShopItemKind.XP_BOOST,
                        100,
                        "Бустер ×2 XP",
                        "Двойной опыт на 15 минут",
                        null,
                        2.0,
                        15,
                        null,
                    ),
                    ownedCount = 1,
                    activeUntil = null,
                    equipped = false,
                ),
            ),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ShopLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        ShopScreen(previewShop, 12L, SnackbarHostState(), {}, {})
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun ShopDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        ShopScreen(previewShop, null, SnackbarHostState(), {}, {})
    }
}
