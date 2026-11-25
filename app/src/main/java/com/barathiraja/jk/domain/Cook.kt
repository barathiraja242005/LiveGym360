package com.barathiraja.jk.domain

import com.barathiraja.jk.data.Cookbook
import com.barathiraja.jk.data.Ingredient
import com.barathiraja.jk.data.Recipe
import kotlin.math.max
import kotlin.math.min

/** Calories and macros, for a dish or for what's still left today. */
data class Nutrition(val kcal: Float, val protein: Float, val carbs: Float, val fat: Float) {
    operator fun plus(o: Nutrition) = Nutrition(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    operator fun minus(o: Nutrition) = Nutrition(kcal - o.kcal, protein - o.protein, carbs - o.carbs, fat - o.fat)
    operator fun times(k: Float) = Nutrition(kcal * k, protein * k, carbs * k, fat * k)
    /** Nothing below zero: what's left once a target is passed is nothing, not a debt. */
    fun atLeastZero() = Nutrition(max(0f, kcal), max(0f, protein), max(0f, carbs), max(0f, fat))

    companion object { val ZERO = Nutrition(0f, 0f, 0f, 0f) }
}

/** What the Cook screen sorts by. */
enum class CookGoal(val label: String) {
    FIT("Best for today"), PROTEIN("Most protein"), CARBS("Most energy"), LIGHT("Lightest"),
}

/** A recipe as it stands with this kitchen: its numbers for one serving, and what's missing to make it. */
data class Dish(val recipe: Recipe, val nutrition: Nutrition, val missing: List<Ingredient>, val veg: Boolean) {
    val canMake get() = missing.isEmpty()
}

/**
 * Finds dishes the member can make from the ingredients they have, and ranks them by what they still need today.
 * Oil and the like ([Ingredient.basic]) are assumed to be in every kitchen.
 */
object Cook {
    /** One serving of [r]: its required parts, plus the optional ones that are in [have]. */
    fun nutrition(r: Recipe, have: Set<String>): Nutrition = r.parts
        .filter { !it.optional || it.id in have }
        .fold(Nutrition.ZERO) { sum, part ->
            val ing = Cookbook.ingredient(part.id)
            val k = part.grams / 100f
            sum + Nutrition(ing.kcal * k, ing.protein * k, ing.carbs * k, ing.fat * k)
        }

    /** Vegetarian when nothing it always needs is meat, fish or egg. */
    fun isVeg(r: Recipe) = r.parts.filterNot { it.optional }.all { Cookbook.ingredient(it.id).veg }

    /** What [r] needs that isn't in [have] (basics and optional parts never count). */
    fun missing(r: Recipe, have: Set<String>): List<Ingredient> = r.parts
        .filter { !it.optional && it.id !in have }
        .map { Cookbook.ingredient(it.id) }
        .filterNot { it.basic }

    /**
     * Dishes possible with [have], plus those short of at most [maxMissing] ingredients (so a member can see what
     * one more buy unlocks). With [vegOnly], meat, fish and egg dishes are left out.
     */
    fun dishes(have: Set<String>, vegOnly: Boolean, maxMissing: Int = 1): List<Dish> = Cookbook.recipes
        .map { r -> Dish(r, nutrition(r, have), missing(r, have), isVeg(r)) }
        .filter { it.missing.size <= maxMissing && (!vegOnly || it.veg) }
        // A dish whose every ingredient is missing isn't a suggestion from this kitchen.
        .filter { d -> d.canMake || d.recipe.parts.any { !it.optional && it.id in have } }

    /** Dishes that can be made first, then by [goal] against what's [left] today. */
    fun rank(dishes: List<Dish>, goal: CookGoal, left: Nutrition): List<Dish> =
        dishes.sortedWith(compareBy<Dish> { !it.canMake }.thenByDescending { score(it.nutrition, goal, left) })

    /** Higher is better. [left] is what's still to eat today (never below zero). */
    fun score(n: Nutrition, goal: CookGoal, left: Nutrition): Float {
        val kcal = max(n.kcal, 1f)
        return when (goal) {
            // Protein per calorie first, the amount second: lean dishes beat big ones.
            CookGoal.PROTEIN -> n.protein / kcal * 100f + n.protein * 0.05f
            CookGoal.CARBS -> n.carbs / kcal * 50f + n.carbs * 0.05f
            // Few calories, but still some protein so it fills you up.
            CookGoal.LIGHT -> -kcal + n.protein * 3f
            CookGoal.FIT -> fit(n, left)
        }
    }

    /**
     * How well a dish fills today's gaps: share of the protein, carbs and fat still needed (protein matters most),
     * less a penalty for going over the calories left. With almost no calories left, the lightest dish wins.
     */
    private fun fit(n: Nutrition, left: Nutrition): Float {
        if (left.kcal < 150f) return -n.kcal / 100f + n.protein / 50f
        fun cover(have: Float, need: Float) = if (need <= 1f) 1f else min(have / need, 1f)
        val over = max(0f, n.kcal - left.kcal) / left.kcal
        val extraFat = if (left.fat <= 1f) n.fat / 20f else max(0f, n.fat - left.fat) / left.fat
        return 0.5f * cover(n.protein, left.protein) + 0.3f * cover(n.carbs, left.carbs) +
            0.2f * cover(n.fat, left.fat) - over - 0.2f * extraFat
    }
}
