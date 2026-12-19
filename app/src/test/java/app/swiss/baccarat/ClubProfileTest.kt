package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class ClubProfileTest {
    private fun drink(source: DrinkSource) = DrinkRecord("test", "测试", DrinkRecipe(), source, 0)

    @Test fun balanceDoesNotBuyStatusOrUnlockFinishes() {
        val profile = ClubProfile(ChipSnapshot(900_000_000), emptyList())
        assertEquals(setOf(ClubBadge.ARRIVAL), profile.badges)
        assertEquals(ClubTier.BAY, profile.finish("CROWN"))
        assertEquals(profile.tier, ClubProfile(ChipSnapshot(0), emptyList()).tier)
    }

    @Test fun duplicatesAreCountedOnceAndGiftIsNotAnOrder() {
        val account = ChipSnapshot(0, mapOf(Reward.WATER.id to 99L))
        val orders = List(5) { drink(DrinkSource.ORDER) }
        val profile = ClubProfile(account, orders)
        assertEquals(3, profile.badges.size)
        assertEquals(ClubTier.LAGOON, profile.tier)
        assertEquals(listOf(Reward.WATER), profile.purchases)
        assertFalse(ClubBadge.DRINK in ClubProfile(account, listOf(drink(DrinkSource.GIFT))).badges)
    }

    @Test fun existingLedgersUnlockAllTiersWithoutChangingPurchases() {
        val account = ChipSnapshot(0, mapOf(Reward.SUITE.id to 1L, Reward.CAT.id to 1L),
            LotteryLedger(tickets = listOf(LotteryTicket("test", DrawPick.digits(1), 2, 3))))
        val earned = ClubProfile(account, listOf(drink(DrinkSource.ORDER), drink(DrinkSource.MIX)))
        assertEquals(ClubBadge.entries.toSet(), earned.badges)
        assertEquals(ClubTier.CROWN, earned.tier)
        assertNull(earned.tier.next)
        assertEquals(ClubTier.PEARL, earned.finish("PEARL"))
        assertEquals(listOf(Reward.SUITE), earned.privileges)
        assertEquals(1, earned.tickets)
    }
}
