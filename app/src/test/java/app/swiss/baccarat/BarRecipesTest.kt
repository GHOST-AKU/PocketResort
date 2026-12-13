package app.swiss.baccarat

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BarRecipesTest {
    @Test fun allHouseRecipesRoundTripAndRespectTheirLabels() {
        for (drink in LoungeMenu.entries) {
            val recipe=drink.recipe
            assertEquals(recipe,JSONObject(JSONObject().withRecipe(recipe).toString()).recipe())
            assertTrue(recipe.method in recipe.methods)
            assertEquals(recipe.total,recipe.portions.sumOf{it.second})
            if(drink.category==DrinkCategory.ALCOHOL_FREE) assertFalse(recipe.hasAlcohol)
            assertNotEquals(DrinkEffect.DIGITALIS,recipe.effect)
        }
    }

    @Test fun oldLedgerEntriesStillOpen() {
        val legacy=JSONObject("""{"base":"GIN","flavor":"PLAIN","effect":"DIGITALIS","cup":"MARTINI"}""")
        val r=legacy.recipe()
        assertEquals(DrinkEffect.DIGITALIS,r.effect)
        assertEquals(BarMethod.STIR,r.method)
        assertEquals(0,r.flavorDose)
        assertEquals(0,r.mixerDose)
        assertEquals(45,r.total)
    }

    @Test fun citrusSodaAndAperitifRules() {
        assertFalse(DrinkRecipe().hasAlcohol)
        assertTrue(DrinkRecipe(mixer=DrinkMixer.DRY).hasAlcohol)
        assertTrue(DrinkRecipe(flavor=DrinkFlavor.BITTER).hasAlcohol)
        assertEquals(listOf(BarMethod.BUILD),DrinkRecipe().methods)
        val fizz=DrinkRecipe(base=DrinkBase.GIN,mixer=DrinkMixer.SODA)
        assertTrue(fizz.fizz)
        assertEquals(BarMethod.SHAKE,fizz.method)
        assertTrue(fizz.directions.contains("最后"))
    }

    @Test fun guestOrdersHaveSolutionsAndDoNotAcceptVisualShortcuts() {
        val solutions = mapOf(
            GuestOrder.TERRACE to DrinkRecipe(base = DrinkBase.JASMINE, mixer = DrinkMixer.SODA),
            GuestOrder.OPERA to LoungeMenu.SILK.recipe,
            GuestOrder.HARBOR to LoungeMenu.COLD_COFFEE.recipe.copy(garnish = DrinkGarnish.BEANS),
            GuestOrder.SUITE to LoungeMenu.OLD_FASHIONED.recipe,
            GuestOrder.ORCHARD to LoungeMenu.GIN_TONIC.recipe,
        )
        for (guest in GuestOrder.entries) {
            val r = solutions.getValue(guest)
            assertTrue(guest.unmet(r).isEmpty())
            assertTrue(guest.unmet(r.copy(effect = DrinkEffect.DIGITALIS)).isNotEmpty())
        }
        val fake = DrinkRecipe(base = DrinkBase.TEA, effect = DrinkEffect.SPARKLE)
        assertTrue(GuestOrder.TERRACE.unmet(fake).isNotEmpty())
        assertTrue(GuestOrder.ORCHARD.unmet(LoungeMenu.GIN_TONIC.recipe.copy(mixerMl = 15)).isNotEmpty())
    }
}
