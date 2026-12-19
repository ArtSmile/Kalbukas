package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.InventoryEntity
import app.kalbukas.data.db.entity.ShopItemEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.domain.engine.lesson.HeartsPolicy
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.model.PurchaseResult
import app.kalbukas.domain.model.ShopCatalogItem
import app.kalbukas.domain.model.ShopItem
import app.kalbukas.domain.model.ShopItemKind
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.ShopRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

class ShopRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val heartsRepo: HeartsRepository,
        private val settingsRepo: SettingsRepository,
        private val clock: Clock,
    ) : ShopRepository {
        private val contentDao = db.contentDao()
        private val walletDao = db.walletDao()

        override fun observeCatalog(): Flow<List<ShopCatalogItem>> =
            combine(
                contentDao.observeShopItems(),
                walletDao.observeInventory(),
                settingsRepo.settings,
            ) { items, inventory, settings ->
                val byId = inventory.associateBy { it.itemId }
                val now = clock.instant()
                items.map { entity ->
                    val inv = byId[entity.id]
                    val kind = entity.toKind()
                    val activeUntil =
                        inv?.activeUntil?.let(Instant::ofEpochMilli)?.takeIf { it.isAfter(now) }
                    val equipped =
                        when (kind) {
                            ShopItemKind.THEME -> settings.colorTheme == entity.id
                            ShopItemKind.MASCOT_ACCESSORY -> inv?.equipped == true
                            else -> false
                        }
                    ShopCatalogItem(
                        item = entity.toDomain(),
                        ownedCount = inv?.count ?: 0,
                        activeUntil = activeUntil,
                        equipped = equipped,
                    )
                }
            }

        override suspend fun buy(
            itemId: String,
            now: Instant,
        ): PurchaseResult {
            val entity = contentDao.getShopItem(itemId) ?: return PurchaseResult.ItemNotFound
            val kind = entity.toKind()

            if (kind == ShopItemKind.HEART_REFILL) {
                val current = HeartsPolicy.current(heartsRepo.load(), now)
                if (current.hearts >= HeartsPolicy.MAX_HEARTS) return PurchaseResult.HeartsAlreadyFull
            }

            val result =
                db.withTransaction {
                    val balance = walletDao.getBalance()
                    if (balance < entity.price) return@withTransaction PurchaseResult.NotEnoughGintarai
                    val existing = walletDao.getInventoryItem(itemId)

                    when (kind) {
                        ShopItemKind.STREAK_FREEZE -> {
                            val maxOwned = entity.maxOwned ?: 2
                            val count = existing?.count ?: 0
                            if (count >= maxOwned) return@withTransaction PurchaseResult.MaxOwnedReached
                            walletDao.upsertInventory(
                                InventoryEntity(itemId, count + 1, existing?.activeUntil, false),
                            )
                        }

                        ShopItemKind.XP_BOOST -> {
                            val duration = Duration.ofMinutes((entity.durationMin ?: 15).toLong())
                            val base =
                                existing?.activeUntil?.let(Instant::ofEpochMilli)?.takeIf { it.isAfter(now) } ?: now
                            walletDao.upsertInventory(
                                InventoryEntity(
                                    itemId,
                                    (existing?.count ?: 0) + 1,
                                    base.plus(duration).toEpochMilli(),
                                    false,
                                ),
                            )
                        }

                        ShopItemKind.HEART_REFILL -> {}

                        ShopItemKind.THEME -> {
                            if ((existing?.count ?: 0) > 0) return@withTransaction PurchaseResult.AlreadyOwned
                            walletDao.upsertInventory(InventoryEntity(itemId, 1, null, true))
                        }

                        ShopItemKind.MASCOT_ACCESSORY -> {
                            if ((existing?.count ?: 0) > 0) return@withTransaction PurchaseResult.AlreadyOwned
                            walletDao.upsertInventory(InventoryEntity(itemId, 1, null, false))
                        }
                    }

                    walletDao.insertTx(
                        WalletTxEntity(
                            delta = -entity.price,
                            reason = REASON_SHOP,
                            refId = itemId,
                            at = now.toEpochMilli(),
                        ),
                    )
                    PurchaseResult.Success(newBalance = balance - entity.price, itemId = itemId)
                }

            if (result is PurchaseResult.Success) {
                when (kind) {
                    ShopItemKind.HEART_REFILL -> heartsRepo.save(HeartsState(HeartsPolicy.MAX_HEARTS, now))
                    ShopItemKind.THEME -> settingsRepo.update { it.copy(colorTheme = itemId) }
                    else -> Unit
                }
            }
            return result
        }

        override suspend fun equipTheme(itemId: String) {
            if (itemId == UserSettings.DEFAULT_COLOR_THEME) {
                settingsRepo.update { it.copy(colorTheme = UserSettings.DEFAULT_COLOR_THEME) }
                return
            }
            val inv = walletDao.getInventoryItem(itemId)
            if (inv != null && inv.count > 0) {
                settingsRepo.update { it.copy(colorTheme = itemId) }
            }
        }

        override suspend fun toggleAccessory(itemId: String) {
            val target = contentDao.getShopItem(itemId) ?: return
            if (target.toKind() != ShopItemKind.MASCOT_ACCESSORY) return
            db.withTransaction {
                val inv = walletDao.getInventoryItem(itemId) ?: return@withTransaction
                if (inv.count <= 0) return@withTransaction
                val equipNow = !inv.equipped
                // Keep at most one accessory equipped per slot (HEAD, NECK, FACE).
                if (equipNow && target.slot != null) {
                    val allInv = walletDao.getInventory()
                    for (other in allInv) {
                        if (other.itemId != itemId && other.equipped) {
                            val otherDef = contentDao.getShopItem(other.itemId)
                            if (otherDef?.slot == target.slot) {
                                walletDao.upsertInventory(other.copy(equipped = false))
                            }
                        }
                    }
                }
                walletDao.upsertInventory(inv.copy(equipped = equipNow))
            }
        }

        private fun ShopItemEntity.toKind() =
            ShopItemKind.entries.firstOrNull { it.name == kind } ?: ShopItemKind.MASCOT_ACCESSORY

        private fun ShopItemEntity.toDomain() =
            ShopItem(
                id = id,
                kind = toKind(),
                price = price,
                titleRu = titleRu,
                descriptionRu = descriptionRu,
                maxOwned = maxOwned,
                multiplier = multiplier,
                durationMin = durationMin,
                slot = slot,
            )

        private companion object {
            const val REASON_SHOP = "SHOP"
        }
    }
