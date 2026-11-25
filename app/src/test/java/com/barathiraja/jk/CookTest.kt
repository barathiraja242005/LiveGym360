package com.barathiraja.jk

import com.barathiraja.jk.data.Cookbook
import com.barathiraja.jk.domain.Cook
import com.barathiraja.jk.domain.CookGoal
import com.barathiraja.jk.domain.Nutrition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookTest {
    private fun recipe(id: String) = Cookbook.recipes.first { it.id == id }

    @Test fun everyRecipeUsesKnownIngredientsAndHasSteps() {
        val ids = Cookbook.ingredients.map { it.id }.toSet()
        assertEquals("ingredient ids are unique", Cookbook.ingredients.size, ids.size)
        assertEquals("recipe ids are unique", Cookbook.recipes.size, Cookbook.recipes.map { it.id }.toSet().size)
        Cookbook.recipes.forEach { r ->
            r.parts.forEach { assertTrue("${r.id} uses unknown ${it.id}", it.id in ids) }
            assertTrue("${r.id} has steps", r.steps.isNotEmpty())
            assertTrue("${r.id} needs something to buy", r.parts.any { !it.optional && !Cookbook.ingredient(it.id).basic })
        }
    }

    @Test fun nutritionAddsPartsByWeight() {
        // 100 g egg (143 kcal, 12.6 g protein) + 120 g banana (106.8 kcal, 1.32 g protein).
        val n = Cook.nutrition(recipe("eggs_banana"), emptySet())
        assertEquals(143f + 106.8f, n.kcal, 0.1f)
        assertEquals(12.6f + 1.32f, n.protein, 0.01f)
    }

    @Test fun optionalPartsCountOnlyWhenYouHaveThem() {
        val r = recipe("overnight_oats")
        val without = Cook.nutrition(r, setOf("oats", "milk", "banana"))
        val with = Cook.nutrition(r, setOf("oats", "milk", "banana", "peanutbutter"))
        assertEquals(588f * 0.15f, with.kcal - without.kcal, 0.1f)
    }

    @Test fun oilIsAssumedButEverythingElseIsAskedFor() {
        val have = setOf("chicken", "curd")
        assertTrue(Cook.missing(recipe("chicken_tikka"), have).isEmpty())
        assertEquals(listOf("rice"), Cook.missing(recipe("chicken_rice_bowl"), have).map { it.id })
    }

    @Test fun dishesSplitIntoCanMakeAndOneShort() {
        val dishes = Cook.dishes(setOf("egg", "bread"), vegOnly = false)
        assertTrue(dishes.any { it.recipe.id == "omelette_toast" && it.canMake })
        assertTrue(dishes.any { it.recipe.id == "eggs_banana" && it.missing.map { m -> m.id } == listOf("banana") })
        assertTrue(dishes.all { it.missing.size <= 1 })
    }

    @Test fun vegOnlyLeavesOutMeatFishAndEgg() {
        val dishes = Cook.dishes(Cookbook.ingredients.map { it.id }.toSet(), vegOnly = true)
        assertTrue(dishes.isNotEmpty())
        assertTrue(dishes.all { it.veg })
        assertFalse(dishes.any { it.recipe.id == "egg_bhurji_roti" })
        assertFalse(Cook.isVeg(recipe("chicken_tikka")))
        assertTrue(Cook.isVeg(recipe("paneer_tikka")))
    }

    @Test fun nothingInTheKitchenSuggestsNothing() = assertTrue(Cook.dishes(emptySet(), vegOnly = false).isEmpty())

    @Test fun proteinGoalPutsLeanProteinFirst() {
        val all = Cook.dishes(Cookbook.ingredients.map { it.id }.toSet(), vegOnly = false)
        val ranked = Cook.rank(all, CookGoal.PROTEIN, Nutrition(2000f, 120f, 200f, 60f))
        val top = ranked.first().nutrition
        assertTrue("top dish is mostly protein", top.protein * 4 / top.kcal > 0.45f)
        assertTrue(ranked.indexOfFirst { it.recipe.id == "pb_toast" } > ranked.indexOfFirst { it.recipe.id == "chicken_tikka" })
    }

    @Test fun canMakeAlwaysComesBeforeOneShort() {
        val ranked = Cook.rank(Cook.dishes(setOf("egg", "bread", "oats", "milk"), vegOnly = false), CookGoal.FIT, Nutrition(1500f, 80f, 150f, 40f))
        val firstShort = ranked.indexOfFirst { !it.canMake }
        assertTrue(firstShort > 0)
        assertTrue(ranked.drop(firstShort).none { it.canMake })
    }

    @Test fun withNoCaloriesLeftTheLightestDishWins() {
        val all = Cook.dishes(Cookbook.ingredients.map { it.id }.toSet(), vegOnly = false)
        val ranked = Cook.rank(all, CookGoal.FIT, Nutrition(50f, 0f, 0f, 0f))
        val heaviest = all.maxOf { it.nutrition.kcal }
        assertTrue(ranked.first().nutrition.kcal < heaviest / 2)
    }

    @Test fun leftNeverGoesBelowZero() =
        assertEquals(Nutrition.ZERO, (Nutrition(100f, 10f, 10f, 10f) - Nutrition(200f, 20f, 20f, 20f)).atLeastZero())
}
