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
import app.kalbukas.domain.repository.HeartsRepository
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
        private val clock: Clock,
    ) : ShopRepository {
        private val contentDao = db.contentDao()
        private val walletDao = db.walletDao()

        override fun observeCatalog(): Flow<List<ShopCatalogItem>> =
            combine(
                contentDao.observeShopItems(),
                walletDao.observeInventory(),
            ) { items, inventory ->
                val byId = inventory.associateBy { it.itemId }
                val now = clock.instant()
                items.mapNotNull { entity ->
                    val kind = ShopItemKind.entries.firstOrNull { it.name == entity.kind } ?: return@mapNotNull null
                    val inv = byId[entity.id]
                    val activeUntil =
                        inv?.activeUntil?.let(Instant::ofEpochMilli)?.takeIf { it.isAfter(now) }
                    val equipped = kind == ShopItemKind.MASCOT_ACCESSORY && inv?.equipped == true
                    ShopCatalogItem(
                        item = entity.toDomain(kind),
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
            val kind = ShopItemKind.entries.firstOrNull { it.name == entity.kind } ?: return PurchaseResult.ItemNotFound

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

            if (result is PurchaseResult.Success && kind == ShopItemKind.HEART_REFILL) {
                heartsRepo.save(HeartsState(HeartsPolicy.MAX_HEARTS, now))
            }
            return result
        }

        override suspend fun toggleAccessory(itemId: String) {
            val target = contentDao.getShopItem(itemId) ?: return
            if (target.kind != ShopItemKind.MASCOT_ACCESSORY.name) return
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

        private fun ShopItemEntity.toDomain(parsedKind: ShopItemKind) =
            ShopItem(
                id = id,
                kind = parsedKind,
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
