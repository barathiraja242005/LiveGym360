package com.barathiraja.jk.data

/** Where an ingredient sits on the Cook screen's picker. */
enum class Aisle(val label: String) {
    PROTEIN("Protein"), GRAINS("Grains & carbs"), VEG("Vegetables & fruit"), DAIRY("Dairy"), EXTRAS("Nuts & extras"),
}

/**
 * Something in the kitchen, with nutrition per 100 g as bought (raw meat, dry dal and rice). [basic] ones (oil) are
 * assumed to be at home, so they count in a dish's numbers but are never asked for.
 */
data class Ingredient(
    val id: String,
    val name: String,
    val emoji: String,
    val aisle: Aisle,
    val kcal: Float,
    val protein: Float,
    val carbs: Float,
    val fat: Float,
    val veg: Boolean = true,
    val basic: Boolean = false,
)

/** [grams] of ingredient [id] in one serving; an [optional] part is added only when it's in the kitchen. */
data class Part(val id: String, val grams: Int, val optional: Boolean = false)

/** A simple dish for one person. Salt, spices, chillies, ginger-garlic, herbs and lemon are assumed and not counted. */
data class Recipe(val id: String, val name: String, val minutes: Int, val parts: List<Part>, val steps: List<String>)

object Cookbook {
    private fun i(id: String, name: String, emoji: String, aisle: Aisle, kcal: Number, p: Number, c: Number, f: Number,
                  veg: Boolean = true, basic: Boolean = false) =
        Ingredient(id, name, emoji, aisle, kcal.toFloat(), p.toFloat(), c.toFloat(), f.toFloat(), veg, basic)

    /** Typical values per 100 g (IFCT / USDA, rounded). Estimates for planning, not lab data. */
    val ingredients: List<Ingredient> = listOf(
        i("chicken", "Chicken breast", "🍗", Aisle.PROTEIN, 120, 22.5, 0, 2.6, veg = false),
        i("egg", "Eggs", "🥚", Aisle.PROTEIN, 143, 12.6, 0.7, 9.5, veg = false),
        i("fish", "Fish", "🐟", Aisle.PROTEIN, 100, 20, 0, 2, veg = false),
        i("prawns", "Prawns", "🦐", Aisle.PROTEIN, 85, 20, 0, 0.5, veg = false),
        i("mutton", "Mutton", "🥩", Aisle.PROTEIN, 110, 20.6, 0, 2.3, veg = false),
        i("paneer", "Paneer", "🧀", Aisle.PROTEIN, 265, 18, 3.6, 20),
        i("tofu", "Tofu", "⬜", Aisle.PROTEIN, 144, 17.3, 2.8, 8.7),
        i("soya", "Soya chunks", "🟤", Aisle.PROTEIN, 345, 52, 33, 0.5),
        i("moong", "Moong dal", "🟢", Aisle.PROTEIN, 347, 24, 63, 1.2),
        i("toor", "Toor dal", "🟡", Aisle.PROTEIN, 343, 22, 63, 1.5),
        i("chana", "Chickpeas (chana)", "🫘", Aisle.PROTEIN, 364, 19, 61, 6),
        i("rajma", "Rajma", "🫘", Aisle.PROTEIN, 333, 24, 60, 0.8),
        i("besan", "Besan", "🌾", Aisle.PROTEIN, 387, 22, 58, 6.7),
        i("whey", "Whey protein", "🥤", Aisle.PROTEIN, 400, 80, 8, 6),

        i("rice", "Rice", "🍚", Aisle.GRAINS, 365, 7, 80, 0.7),
        i("atta", "Wheat atta (roti)", "🫓", Aisle.GRAINS, 340, 13, 72, 2.5),
        i("bread", "Whole wheat bread", "🍞", Aisle.GRAINS, 250, 12, 43, 3.5),
        i("oats", "Oats", "🥣", Aisle.GRAINS, 389, 16.9, 66, 6.9),
        i("poha", "Poha", "🍚", Aisle.GRAINS, 346, 6.6, 77, 1.2),
        i("rava", "Rava (sooji)", "🌾", Aisle.GRAINS, 360, 12.7, 73, 1),
        i("ragi", "Ragi flour", "🌾", Aisle.GRAINS, 328, 7.3, 72, 1.3),
        i("potato", "Potato", "🥔", Aisle.GRAINS, 77, 2, 17, 0.1),
        i("sweetpotato", "Sweet potato", "🍠", Aisle.GRAINS, 86, 1.6, 20, 0.1),

        i("onion", "Onion", "🧅", Aisle.VEG, 40, 1.1, 9.3, 0.1),
        i("tomato", "Tomato", "🍅", Aisle.VEG, 18, 0.9, 3.9, 0.2),
        i("spinach", "Spinach (palak)", "🥬", Aisle.VEG, 23, 2.9, 3.6, 0.4),
        i("capsicum", "Capsicum", "🫑", Aisle.VEG, 20, 0.9, 4.6, 0.2),
        i("mixedveg", "Mixed vegetables", "🥕", Aisle.VEG, 50, 2.5, 9, 0.3),
        i("peas", "Green peas", "🟢", Aisle.VEG, 81, 5.4, 14, 0.4),
        i("mushroom", "Mushroom", "🍄", Aisle.VEG, 22, 3.1, 3.3, 0.3),
        i("cucumber", "Cucumber", "🥒", Aisle.VEG, 15, 0.7, 3.6, 0.1),
        i("banana", "Banana", "🍌", Aisle.VEG, 89, 1.1, 23, 0.3),

        i("milk", "Milk", "🥛", Aisle.DAIRY, 58, 3.1, 4.8, 3),
        i("curd", "Curd", "🥣", Aisle.DAIRY, 61, 3.5, 4.7, 3.3),
        i("hungcurd", "Hung curd / Greek yogurt", "🥄", Aisle.DAIRY, 59, 10, 3.6, 0.4),

        i("peanuts", "Peanuts", "🥜", Aisle.EXTRAS, 567, 25.8, 16, 49),
        i("peanutbutter", "Peanut butter", "🥜", Aisle.EXTRAS, 588, 25, 20, 50),
        i("almonds", "Almonds", "🌰", Aisle.EXTRAS, 579, 21, 22, 50),
        i("honey", "Honey", "🍯", Aisle.EXTRAS, 304, 0.3, 82, 0),
        i("oil", "Cooking oil", "🫗", Aisle.EXTRAS, 884, 0, 0, 100, basic = true),
    )

    private val byId = ingredients.associateBy { it.id }
    fun ingredient(id: String): Ingredient = byId.getValue(id)

    private fun r(id: String, name: String, minutes: Int, vararg parts: Part, steps: List<String>) =
        Recipe(id, name, minutes, parts.toList(), steps)
    private fun p(id: String, grams: Int) = Part(id, grams)
    private fun opt(id: String, grams: Int) = Part(id, grams, optional = true)

    val recipes: List<Recipe> = listOf(
        // Chicken
        r("chicken_tikka", "Grilled chicken tikka", 30, p("chicken", 200), p("curd", 50), p("oil", 5), opt("onion", 40), opt("capsicum", 40),
            steps = listOf("Cut the chicken into cubes; mix with curd, salt, chilli, garam masala and ginger-garlic.",
                "Rest 15 minutes (longer is better).", "Grill or pan-roast on high heat with a little oil, 10–12 minutes, turning once.")),
        r("chicken_curry_rice", "Chicken curry & rice", 40, p("chicken", 150), p("onion", 80), p("tomato", 100), p("rice", 75), p("oil", 10),
            steps = listOf("Cook the rice.", "Fry onion till golden, add ginger-garlic, tomato and spices; cook to a paste.",
                "Add chicken and a cup of water; simmer 15–20 minutes till cooked.")),
        r("chicken_stirfry", "Chicken & capsicum stir-fry", 20, p("chicken", 150), p("capsicum", 80), p("onion", 50), p("oil", 8), opt("mixedveg", 100), opt("mushroom", 60),
            steps = listOf("Slice the chicken thin; season with salt, pepper and a little soy or chilli sauce.",
                "Stir-fry on high heat 5–6 minutes.", "Add the vegetables and toss 3 minutes more so they stay crisp.")),
        r("chicken_rice_bowl", "Chicken rice bowl", 30, p("chicken", 150), p("rice", 75), p("oil", 5), opt("cucumber", 60), opt("curd", 60),
            steps = listOf("Cook the rice.", "Season the chicken and pan-sear 6–7 minutes a side; slice.",
                "Serve over rice with cucumber and a spoon of curd if you have them.")),
        r("chicken_sandwich", "Chicken sandwich", 15, p("bread", 60), p("chicken", 100), p("oil", 3), opt("tomato", 40), opt("cucumber", 40), opt("hungcurd", 30),
            steps = listOf("Pan-cook the seasoned chicken and shred or slice it.", "Spread hung curd with pepper as the dressing.",
                "Layer the chicken and vegetables between the bread and toast.")),

        // Eggs
        r("egg_bhurji_roti", "Egg bhurji & roti", 15, p("egg", 150), p("onion", 50), p("tomato", 50), p("atta", 60), p("oil", 5),
            steps = listOf("Make two rotis.", "Fry onion, then tomato and spices.", "Add three beaten eggs and scramble till just set.")),
        r("omelette_toast", "Masala omelette & toast", 10, p("egg", 150), p("bread", 60), p("oil", 5), opt("onion", 40), opt("tomato", 40), opt("capsicum", 30),
            steps = listOf("Beat three eggs with chopped vegetables, salt and pepper.", "Cook in a hot pan, fold, and serve with toast.")),
        r("eggs_banana", "Boiled eggs & banana", 12, p("egg", 100), p("banana", 120),
            steps = listOf("Boil two eggs for 9–10 minutes, then cool in water.", "Have with a banana. A quick pre- or post-workout snack.")),
        r("egg_fried_rice", "Egg fried rice", 20, p("egg", 100), p("rice", 75), p("oil", 8), opt("mixedveg", 80), opt("onion", 30),
            steps = listOf("Cook the rice and let it cool.", "Scramble two eggs and set aside.",
                "Stir-fry vegetables on high heat, add rice and eggs, season with soy sauce and pepper.")),
        r("egg_curry_rice", "Egg curry & rice", 30, p("egg", 150), p("onion", 80), p("tomato", 100), p("rice", 75), p("oil", 8),
            steps = listOf("Boil three eggs and peel them.", "Make an onion-tomato masala and add a cup of water.",
                "Simmer the eggs in the gravy 5 minutes; serve with rice.")),
        r("mushroom_egg_scramble", "Mushroom egg scramble", 12, p("egg", 150), p("mushroom", 100), p("oil", 5), opt("onion", 40), opt("bread", 30),
            steps = listOf("Sauté sliced mushrooms till they brown.", "Add three beaten eggs and scramble gently. Toast on the side if you like.")),

        // Paneer, tofu, soya
        r("paneer_bhurji_roti", "Paneer bhurji & roti", 15, p("paneer", 100), p("onion", 50), p("tomato", 60), p("atta", 60), p("oil", 5), opt("capsicum", 40), opt("peas", 30),
            steps = listOf("Make two rotis.", "Fry onion, tomato and spices.", "Crumble in the paneer and cook 3 minutes.")),
        r("paneer_tikka", "Paneer tikka", 25, p("paneer", 150), p("curd", 50), p("capsicum", 60), p("onion", 50), p("oil", 5),
            steps = listOf("Cube paneer, capsicum and onion; coat in curd and tikka spices.", "Rest 10 minutes.",
                "Grill or pan-roast till charred at the edges.")),
        r("palak_paneer_roti", "Palak paneer & roti", 30, p("paneer", 100), p("spinach", 200), p("onion", 50), p("tomato", 50), p("atta", 60), p("oil", 8),
            steps = listOf("Blanch the spinach 2 minutes and blend.", "Fry onion, tomato and spices; add the spinach purée.",
                "Add paneer cubes, simmer 5 minutes; serve with two rotis.")),
        r("paneer_sandwich", "Paneer sandwich", 15, p("bread", 60), p("paneer", 80), p("oil", 3), opt("capsicum", 40), opt("tomato", 40), opt("onion", 30),
            steps = listOf("Crumble paneer with chopped vegetables, salt, pepper and chaat masala.", "Fill the bread and toast till golden.")),
        r("tofu_stirfry", "Tofu & veg stir-fry", 20, p("tofu", 150), p("capsicum", 80), p("oil", 8), opt("onion", 50), opt("mushroom", 60), opt("rice", 50),
            steps = listOf("Press the tofu dry and cube it.", "Sear till golden on all sides.", "Add vegetables and a splash of soy or chilli sauce; toss 3 minutes.")),
        r("soya_curry_rice", "Soya chunk curry & rice", 30, p("soya", 50), p("onion", 60), p("tomato", 80), p("rice", 60), p("oil", 8),
            steps = listOf("Boil soya chunks 5 minutes, squeeze out the water.", "Make an onion-tomato masala.",
                "Add the soya and a little water; simmer 8 minutes. Serve with rice.")),
        r("soya_pulao", "Soya pulao", 30, p("soya", 40), p("rice", 75), p("oil", 8), opt("mixedveg", 80), opt("onion", 40), opt("peas", 40),
            steps = listOf("Soak or boil the soya chunks and squeeze dry.", "Fry whole spices and onion, add vegetables, soya and washed rice.",
                "Add water (2× the rice) and cook covered till done.")),

        // Dal and beans
        r("moong_chilla", "Moong dal chilla", 20, p("moong", 80), p("oil", 5), opt("onion", 40), opt("tomato", 40), opt("curd", 100),
            steps = listOf("Soak moong dal 2–4 hours and grind to a batter with ginger and chilli.", "Add chopped vegetables.",
                "Spread thin on a hot pan; cook both sides. Serve with curd.")),
        r("besan_chilla", "Besan chilla", 15, p("besan", 70), p("oil", 5), opt("onion", 40), opt("tomato", 40), opt("spinach", 30),
            steps = listOf("Whisk besan with water, salt, ajwain and chopped vegetables.", "Pour on a hot pan, spread thin and cook both sides.")),
        r("dal_rice", "Dal rice", 30, p("toor", 60), p("rice", 75), p("oil", 5), opt("tomato", 50), opt("onion", 30),
            steps = listOf("Pressure-cook the dal with turmeric (3 whistles).", "Cook the rice.", "Temper with mustard, jeera and garlic; pour over the dal.")),
        r("dal_tadka_roti", "Dal tadka & roti", 30, p("toor", 60), p("atta", 80), p("oil", 7), opt("onion", 40), opt("tomato", 50),
            steps = listOf("Pressure-cook the dal.", "Make a tadka of jeera, garlic, onion and tomato; mix in.", "Serve with three rotis.")),
        r("rajma_chawal", "Rajma chawal", 45, p("rajma", 70), p("rice", 75), p("onion", 60), p("tomato", 80), p("oil", 8),
            steps = listOf("Soak rajma overnight; pressure-cook till soft.", "Make an onion-tomato masala and add the rajma.",
                "Simmer 10 minutes; serve with rice.")),
        r("chana_masala_roti", "Chana masala & roti", 40, p("chana", 70), p("atta", 60), p("onion", 60), p("tomato", 80), p("oil", 8),
            steps = listOf("Soak chana overnight; pressure-cook till soft.", "Make an onion-tomato masala with chana masala powder.",
                "Simmer the chana in it 10 minutes; serve with two rotis.")),
        r("chana_salad", "Chana salad", 10, p("chana", 60), p("onion", 40), p("tomato", 60), opt("cucumber", 80),
            steps = listOf("Use boiled chana (soak and cook ahead).", "Toss with chopped vegetables, lemon, salt and chaat masala.")),
        r("sprout_salad", "Moong sprout salad", 10, p("moong", 60), opt("onion", 30), opt("tomato", 40), opt("cucumber", 50),
            steps = listOf("Sprout whole moong (soak overnight, drain, cover a day) or steam 3 minutes.",
                "Toss with vegetables, lemon, salt and pepper.")),
        r("khichdi", "Vegetable khichdi", 25, p("moong", 40), p("rice", 50), p("oil", 5), opt("mixedveg", 100), opt("peas", 30),
            steps = listOf("Wash dal and rice together.", "Temper jeera in ghee or oil, add vegetables, dal, rice, turmeric and 3 cups water.",
                "Pressure-cook 3 whistles.")),

        // Fish and meat
        r("fish_curry_rice", "Fish curry & rice", 30, p("fish", 150), p("onion", 60), p("tomato", 80), p("rice", 75), p("oil", 8),
            steps = listOf("Marinate fish with turmeric, chilli and salt.", "Make an onion-tomato gravy (add tamarind if you have it).",
                "Simmer the fish in it 8 minutes; serve with rice.")),
        r("fish_potato", "Grilled fish & potatoes", 30, p("fish", 200), p("potato", 150), p("oil", 8),
            steps = listOf("Boil the potatoes till just soft, then pan-roast.", "Season the fish and pan-grill 3–4 minutes a side.")),
        r("prawn_masala_rice", "Prawn masala & rice", 25, p("prawns", 150), p("onion", 60), p("tomato", 80), p("rice", 75), p("oil", 8),
            steps = listOf("Cook the rice.", "Make a thick onion-tomato masala.", "Add the prawns and cook only 4–5 minutes so they stay tender.")),
        r("mutton_curry_roti", "Mutton curry & roti", 60, p("mutton", 150), p("onion", 80), p("tomato", 80), p("atta", 60), p("oil", 10),
            steps = listOf("Fry onion, ginger-garlic and spices.", "Add mutton and tomato; pressure-cook 5–6 whistles.", "Serve with two rotis.")),

        // Breakfast and shakes
        r("overnight_oats", "Overnight oats", 5, p("oats", 50), p("milk", 200), p("banana", 100), opt("peanutbutter", 15), opt("almonds", 10),
            steps = listOf("Mix oats and milk in a jar.", "Leave in the fridge overnight.", "Top with banana and peanut butter in the morning.")),
        r("protein_oats", "Protein oats", 8, p("oats", 50), p("milk", 200), p("whey", 30), opt("banana", 60),
            steps = listOf("Cook oats in milk 3–4 minutes.", "Take off the heat, then stir in the whey so it doesn't clump.", "Top with banana.")),
        r("pb_toast", "Peanut butter banana toast", 5, p("bread", 60), p("peanutbutter", 20), p("banana", 100),
            steps = listOf("Toast the bread.", "Spread peanut butter and top with sliced banana.")),
        r("banana_shake", "Banana protein shake", 5, p("milk", 300), p("banana", 120), opt("whey", 30), opt("peanutbutter", 15), opt("oats", 30),
            steps = listOf("Blend everything with a few ice cubes.", "Great after a workout.")),
        r("curd_bowl", "Hung curd bowl", 5, p("hungcurd", 200), p("banana", 80), opt("almonds", 15), opt("honey", 10),
            steps = listOf("Spoon the hung curd into a bowl.", "Top with banana, chopped almonds and a little honey.")),
        r("upma", "Vegetable upma", 20, p("rava", 60), p("oil", 7), opt("mixedveg", 80), opt("onion", 40), opt("peanuts", 10),
            steps = listOf("Roast the rava till fragrant; set aside.", "Temper mustard, curry leaves, onion and vegetables.",
                "Add 2.5 cups hot water, then the rava while stirring; cook 3 minutes.")),
        r("poha", "Kanda poha", 15, p("poha", 60), p("onion", 50), p("oil", 7), opt("potato", 50), opt("peanuts", 15), opt("peas", 30),
            steps = listOf("Rinse the poha and let it soften.", "Temper mustard and curry leaves, add onion, potato and peanuts.",
                "Add poha, turmeric and salt; toss 2 minutes. Finish with lemon.")),
        r("ragi_porridge", "Ragi porridge", 10, p("ragi", 50), p("milk", 200), opt("banana", 60), opt("honey", 10),
            steps = listOf("Whisk ragi flour into a little water till smooth.", "Add to hot milk and stir 5 minutes till thick.", "Sweeten with banana or honey.")),
        r("curd_rice", "Curd rice", 20, p("rice", 75), p("curd", 200), opt("cucumber", 40), opt("oil", 3),
            steps = listOf("Cook the rice soft and let it cool.", "Mix in curd and salt.", "Temper mustard and curry leaves on top; add cucumber.")),

        // Potatoes and veg
        r("aloo_matar_roti", "Aloo matar & roti", 30, p("potato", 150), p("peas", 80), p("atta", 60), p("oil", 8), opt("onion", 50), opt("tomato", 60),
            steps = listOf("Make an onion-tomato masala.", "Add cubed potato, peas and a cup of water; cook covered till soft.", "Serve with two rotis.")),
        r("sweet_potato_chaat", "Sweet potato chaat", 20, p("sweetpotato", 200), opt("chana", 30), opt("onion", 30), opt("tomato", 40),
            steps = listOf("Boil or roast the sweet potato and cube it.", "Toss with onion, tomato, chana, lemon and chaat masala.")),
    )
}
