package com.wheezyturbo.drape

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

enum class Undertone(val label: String, val hint: String) {
    WARM("Warm", "Veins look green, gold suits you"),
    NEUTRAL("Neutral", "A mix, or hard to tell"),
    COOL("Cool", "Veins look blue, silver suits you"),
}

enum class Build(val label: String, val width: Float) {
    SLIM("Slim", 0.88f), MEDIUM("Medium", 1f), BROAD("Broad", 1.14f), FULL("Full", 1.26f)
}

enum class Cut(val label: String, val code: Char) { MEN("Menswear", 'M'), WOMEN("Womenswear", 'W'), BOTH("Both", 'B') }

enum class Occasion(val label: String) {
    EVERYDAY("Everyday"), WORK("Work"), DATE("Date"), PARTY("Party"), WEDDING("Wedding"), TRAVEL("Travel"), ACTIVE("Active")
}

enum class Weather(val label: String, val code: Char) { HOT("Hot", 'H'), MILD("Mild", 'M'), COLD("Cold", 'C') }

enum class Budget(val label: String, val words: String) { ANY("Any price", ""), LOW("Low", "affordable"), HIGH("High", "premium") }

/** Skin depth runs from 0 (lightest) to 7 (deepest). */
val SkinTones = listOf(0xFFF6DDCB, 0xFFEBC6A8, 0xFFDDAC85, 0xFFC68F63, 0xFFA97048, 0xFF865334, 0xFF633B25, 0xFF422619).map { it.toInt() }

data class Profile(
    val heightCm: Int = 170,
    val build: Build = Build.MEDIUM,
    val skin: Int = 3,
    val undertone: Undertone = Undertone.NEUTRAL,
    val cut: Cut = Cut.BOTH,
) {
    /** How light the skin is, from 0 to 1, on the same scale as [Shade.light]. */
    val skinLight: Float get() = 0.86f - skin * 0.09f
}

/** A clothing colour. [warmth] runs from -1 (cool) to 1 (warm), [light] from 0 (black) to 1 (white). */
data class Shade(val name: String, val argb: Int, val warmth: Float, val light: Float, val neutral: Boolean)

private fun shade(name: String, rgb: Int, warmth: Float, light: Float, neutral: Boolean = false) =
    Shade(name, 0xFF000000.toInt() or rgb, warmth, light, neutral)

val Shades = listOf(
    shade("black", 0x1B1A1E, -0.4f, 0.08f, true),
    shade("charcoal", 0x44464D, -0.4f, 0.28f, true),
    shade("navy", 0x1F2C50, -0.5f, 0.17f, true),
    shade("grey", 0x9B9EA6, -0.5f, 0.62f, true),
    shade("white", 0xF8F8FA, -0.3f, 0.97f, true),
    shade("cream", 0xF3E8D2, 0.6f, 0.91f, true),
    shade("beige", 0xD8C3A2, 0.6f, 0.77f, true),
    shade("camel", 0xB98A56, 0.8f, 0.57f, true),
    shade("chocolate brown", 0x4F3325, 0.7f, 0.22f, true),
    shade("taupe", 0x8E8178, 0f, 0.52f, true),
    shade("light blue denim", 0x86A8CB, -0.3f, 0.65f, true),
    shade("indigo denim", 0x34486E, -0.3f, 0.29f, true),
    shade("rust", 0xB4532A, 0.9f, 0.42f),
    shade("terracotta", 0xCB7552, 0.8f, 0.55f),
    shade("mustard", 0xD49E2B, 0.9f, 0.63f),
    shade("olive green", 0x6B6B38, 0.7f, 0.41f),
    shade("tomato red", 0xD33F2B, 0.6f, 0.43f),
    shade("coral", 0xF28268, 0.6f, 0.65f),
    shade("teal", 0x17706F, 0f, 0.39f),
    shade("sage green", 0x9CAD8F, 0.1f, 0.65f),
    shade("dusty pink", 0xD4A0A5, -0.1f, 0.67f),
    shade("jade green", 0x2E9A74, 0f, 0.52f),
    shade("cobalt blue", 0x2350C4, -0.8f, 0.34f),
    shade("emerald green", 0x0C7A52, -0.5f, 0.40f),
    shade("burgundy", 0x6D1B34, -0.4f, 0.22f),
    shade("plum", 0x5E2E60, -0.8f, 0.28f),
    shade("raspberry pink", 0xC02C66, -0.7f, 0.42f),
    shade("lavender", 0xB5A8DD, -0.8f, 0.68f),
    shade("sky blue", 0x9CC6EE, -0.6f, 0.75f),
)

/** How a colour does next to this skin: undertone agreement plus enough contrast to stand apart from it. */
fun Profile.score(s: Shade): Float {
    val harmony = when (undertone) {
        Undertone.WARM -> s.warmth
        Undertone.COOL -> -s.warmth
        Undertone.NEUTRAL -> 0.5f - abs(s.warmth)
    }
    val gap = abs(s.light - skinLight)
    val contrast = if (gap < 0.12f) -0.8f else (gap / 0.45f).coerceAtMost(1f)
    return harmony + contrast
}

fun Profile.bestColours(count: Int = 6): List<Shade> = Shades.filter { !it.neutral && abs(it.light - skinLight) >= 0.12f }.sortedByDescending { score(it) }.take(count)
fun Profile.bestNeutrals(count: Int = 5): List<Shade> = Shades.filter { it.neutral && "denim" !in it.name }.sortedByDescending { score(it) }.take(count)

/** How a garment is drawn. */
enum class Shape {
    TEE, SHIRT, KNIT, TANK, TUNIC, DRESS, GOWN,
    SLIM, STRAIGHT, WIDE, SHORTS, SKIRT,
    BLAZER, JACKET, COAT, SHAWL,
    SNEAKER, SHOE, HEEL, BOOT, SANDAL;

    val slot: Slot
        get() = when (this) {
            TEE, SHIRT, KNIT, TANK, TUNIC, DRESS, GOWN -> Slot.TOP
            SLIM, STRAIGHT, WIDE, SHORTS, SKIRT -> Slot.BOTTOM
            BLAZER, JACKET, COAT, SHAWL -> Slot.LAYER
            else -> Slot.SHOES
        }
}

enum class Slot(val label: String) { TOP("Main piece"), BOTTOM("Bottoms"), LAYER("Layer"), SHOES("Shoes") }

data class Piece(val item: String, val shape: Shape, val shade: Shade) {
    val title: String get() = "${shade.name} $item".replaceFirstChar { it.uppercase() }
}

data class Look(val name: String, val occasion: Occasion, val pieces: List<Piece>, val reasons: List<String>) {
    val key: String get() = name + pieces.joinToString { it.title }

    fun toJson(): JSONObject = JSONObject().put("name", name).put("occasion", occasion.name)
        .put("reasons", JSONArray(reasons))
        .put("pieces", pieces.toJsonArray { JSONObject().put("item", it.item).put("shape", it.shape.name).put("shade", it.shade.name) })

    companion object {
        fun fromJson(j: JSONObject) = Look(
            j.getString("name"), Occasion.valueOf(j.getString("occasion")),
            j.getJSONArray("pieces").mapObjects { p ->
                Piece(p.getString("item"), Shape.valueOf(p.getString("shape")), Shades.first { it.name == p.getString("shade") })
            },
            j.getJSONArray("reasons").let { a -> List(a.length()) { a.getString(it) } },
        )
    }
}

private class Recipe(val name: String, val occasion: Occasion, val cuts: String, val weather: String, val items: List<Pair<String, Shape>>)

/** name | occasion | cuts | weather | item:SHAPE, ... */
private val Recipes: List<Recipe> = """
Clean slate|EVERYDAY|MW|HM|crew neck t-shirt:TEE,straight jeans:STRAIGHT,leather sneakers:SNEAKER
Off-duty layers|EVERYDAY|MW|M|plain t-shirt:TEE,chore jacket:JACKET,relaxed chinos:STRAIGHT,suede sneakers:SNEAKER
Sunday linen|EVERYDAY|MW|H|linen shirt:SHIRT,linen shorts:SHORTS,leather sandals:SANDAL
Market day|EVERYDAY|W|HM|ribbed tank top:TANK,midi skirt:SKIRT,flat sandals:SANDAL
Easy column|EVERYDAY|W|HM|fitted t-shirt:TEE,wide leg trousers:WIDE,minimal sneakers:SNEAKER
Cold snap|EVERYDAY|MW|C|chunky knit sweater:KNIT,wool overcoat:COAT,straight jeans:STRAIGHT,leather boots:BOOT
Soft weekend|EVERYDAY|MW|C|roll neck jumper:KNIT,puffer jacket:JACKET,corduroy trousers:STRAIGHT,chunky sneakers:SNEAKER
Camp collar|EVERYDAY|M|H|camp collar shirt:SHIRT,pleated shorts:SHORTS,canvas sneakers:SNEAKER
Monday, sorted|WORK|MW|MC|poplin shirt:SHIRT,wool blazer:BLAZER,tailored trousers:STRAIGHT,leather loafers:SHOE
Quiet authority|WORK|MW|MC|fine knit sweater:KNIT,pleated trousers:WIDE,leather loafers:SHOE
Warm office|WORK|M|H|short sleeve knit polo:TEE,lightweight trousers:STRAIGHT,suede loafers:SHOE
Fluid tailoring|WORK|W|HM|silk blouse:SHIRT,wide leg trousers:WIDE,slingback heels:HEEL
Desk to dinner|WORK|W|HM|sleeveless shell top:TANK,pencil midi skirt:SKIRT,kitten heels:HEEL
Winter meeting|WORK|MW|C|merino roll neck:KNIT,long wool coat:COAT,tailored trousers:STRAIGHT,chelsea boots:BOOT
Low light|DATE|MW|MC|fine knit top:KNIT,suede jacket:JACKET,slim dark jeans:SLIM,chelsea boots:BOOT
Open collar|DATE|M|H|open collar silk shirt:SHIRT,pleated trousers:WIDE,leather loafers:SHOE
Slip and slide|DATE|W|HM|satin slip dress:DRESS,strappy heels:HEEL
Rooftop|DATE|W|H|halter top:TANK,wide leg linen trousers:WIDE,strappy sandals:SANDAL
After eight|DATE|W|MC|knit midi dress:DRESS,long wool coat:COAT,ankle boots:BOOT
Table for two|DATE|MW|M|oxford shirt:SHIRT,tailored chinos:STRAIGHT,minimal leather sneakers:SNEAKER
Night shift|PARTY|M|MC|satin shirt:SHIRT,velvet blazer:BLAZER,slim trousers:SLIM,leather boots:BOOT
Heat of it|PARTY|M|H|printed camp shirt:SHIRT,wide trousers:WIDE,leather loafers:SHOE
Main character|PARTY|W|HM|draped mini dress:DRESS,block heels:HEEL
Sharp shoulders|PARTY|W|MC|satin camisole:TANK,oversized blazer:BLAZER,slim trousers:SLIM,pointed heels:HEEL
Liquid shine|PARTY|W|HM|sequin top:TANK,satin midi skirt:SKIRT,strappy heels:HEEL
Velvet hour|PARTY|M|MC|fine roll neck:KNIT,leather jacket:JACKET,tailored trousers:STRAIGHT,chelsea boots:BOOT
Island time|PARTY|M|HM|knitted polo shirt:TEE,pleated trousers:WIDE,leather loafers:SHOE
Weightless|WORK|M|H|linen shirt:SHIRT,tailored linen trousers:STRAIGHT,leather loafers:SHOE
Late terrace|DATE|M|H|knitted polo shirt:TEE,tailored linen trousers:STRAIGHT,suede loafers:SHOE
Gym floor|ACTIVE|MW|C|fleece sweatshirt:KNIT,tapered joggers:SLIM,training shoes:SNEAKER
Fireside|DATE|MW|C|cashmere roll neck:KNIT,wool peacoat:JACKET,tailored trousers:STRAIGHT,leather boots:BOOT
Snow globe|PARTY|W|C|velvet midi dress:DRESS,long wool coat:COAT,ankle boots:BOOT
Best guest|WEDDING|M|HM|white dress shirt:SHIRT,linen suit blazer:BLAZER,matching suit trousers:STRAIGHT,leather derby shoes:SHOE
Winter vows|WEDDING|M|MC|dress shirt:SHIRT,wool suit blazer:BLAZER,matching suit trousers:STRAIGHT,oxford shoes:SHOE
Festive kurta|WEDDING|M|HMC|embroidered kurta:TUNIC,churidar trousers:SLIM,leather juttis:SHOE
Bandhgala|WEDDING|M|MC|silk kurta:TUNIC,bandhgala jacket:BLAZER,slim trousers:SLIM,leather mojaris:SHOE
Garden party|WEDDING|W|HM|floral midi dress:DRESS,block heels:HEEL
Black tie|WEDDING|W|HMC|floor length gown:GOWN,metallic heels:HEEL
Festive anarkali|WEDDING|W|HMC|embroidered anarkali:GOWN,silk dupatta:SHAWL,embellished juttis:SHOE
Winter guest|WEDDING|W|C|velvet midi dress:DRESS,cashmere shawl:SHAWL,pointed heels:HEEL
Gate change|TRAVEL|MW|MC|soft sweatshirt:KNIT,bomber jacket:JACKET,tapered joggers:SLIM,running sneakers:SNEAKER
Carry-on only|TRAVEL|MW|HM|breathable t-shirt:TEE,overshirt:JACKET,drawstring trousers:STRAIGHT,slip on sneakers:SNEAKER
Coast road|TRAVEL|MW|H|linen shirt:SHIRT,relaxed linen trousers:WIDE,leather sandals:SANDAL
Long haul knit|TRAVEL|W|MC|knit top:KNIT,knit wide leg trousers:WIDE,long cardigan:COAT,slip on sneakers:SNEAKER
City walk|TRAVEL|MW|C|merino sweater:KNIT,waterproof parka:COAT,stretch trousers:STRAIGHT,hiking boots:BOOT
First mile|ACTIVE|MW|HM|dry fit t-shirt:TEE,running shorts:SHORTS,running shoes:SNEAKER
Studio|ACTIVE|W|HMC|seamless sports top:TANK,high waist leggings:SLIM,training shoes:SNEAKER
Cold start|ACTIVE|MW|MC|half zip running top:KNIT,windbreaker:JACKET,running tights:SLIM,trail running shoes:SNEAKER
Court side|ACTIVE|MW|HM|polo shirt:TEE,tennis shorts:SHORTS,court shoes:SNEAKER
""".trim().lines().map { line ->
    val (name, occasion, cuts, weather, items) = line.split("|")
    Recipe(name, Occasion.valueOf(occasion), cuts, weather, items.split(",").map { it.substringBefore(":") to Shape.valueOf(it.substringAfter(":")) })
}

/** Builds looks for a person. The same [seed] always gives the same looks. */
fun looks(profile: Profile, occasion: Occasion, weather: Weather, seed: Int): List<Look> {
    val random = Random(seed)
    val colours = profile.bestColours(6).shuffled(random)
    val neutrals = profile.bestNeutrals(5)
    return Recipes
        .filter { it.occasion == occasion && weather.code in it.weather && (profile.cut == Cut.BOTH || profile.cut.code in it.cuts) }
        .shuffled(random)
        .mapIndexed { n, recipe ->
            val accent = colours[n % colours.size]
            val hasLayer = recipe.items.any { it.second.slot == Slot.LAYER }
            // One strong colour per look. With a layer it alternates between the layer and the piece by the face.
            val accentSlot = if (hasLayer && n % 2 == 0) Slot.LAYER else Slot.TOP
            val base = neutrals.sortedByDescending { abs(it.light - accent.light) }
            val used = mutableSetOf(accent)
            fun neutral(filter: (Shade) -> Boolean = { true }) =
                (base.firstOrNull { it !in used && filter(it) } ?: base.first { it !in used }).also { used += it }

            var suit: Shade? = null
            val pieces = recipe.items.map { (item, shape) ->
                val slot = shape.slot
                val shade = when {
                    item.startsWith("white") -> Shades.first { it.name == "white" }
                    "jeans" in item -> Shades.first { it.name == if ("dark" in item || weather == Weather.COLD) "indigo denim" else "light blue denim" }
                    item.startsWith("matching") -> suit ?: accent
                    "suit blazer" in item -> (if (accent.light < 0.45f) accent else Shades.first { it.name == "navy" }).also { suit = it }
                    slot == accentSlot -> accent
                    slot == Slot.SHOES && shape != Shape.SNEAKER -> Shades.first { it.name == if (profile.undertone == Undertone.WARM) "chocolate brown" else "black" }
                    slot == Slot.SHOES -> neutral { it.light > 0.7f }
                    slot == Slot.BOTTOM -> neutral { abs(it.light - accent.light) > 0.15f }
                    else -> neutral()
                }
                Piece(item, shape, shade)
            }
            Look(recipe.name, occasion, pieces, reasons(profile, pieces, weather))
        }
}

private fun reasons(p: Profile, pieces: List<Piece>, weather: Weather): List<String> {
    val near = pieces.first { it.shape.slot == Slot.TOP }
    val strong = pieces.firstOrNull { !it.shade.neutral } ?: near
    val gap = abs(strong.shade.light - p.skinLight)
    val name = strong.shade.name.replaceFirstChar { it.uppercase() }
    val colour = when {
        p.undertone == Undertone.WARM && strong.shade.warmth > 0.3f -> "$name shares the gold in your warm undertone"
        p.undertone == Undertone.COOL && strong.shade.warmth < -0.3f -> "$name picks up your cool undertone"
        else -> "$name is balanced, so it sits easily with your undertone"
    } + when {
        gap > 0.35f -> ", and it contrasts clearly with your skin."
        gap >= 0.12f -> ", with a gentle contrast against your skin."
        else -> "."
    }
    val bottom = pieces.firstOrNull { it.shape.slot == Slot.BOTTOM }?.shape
    val layer = pieces.firstOrNull { it.shape.slot == Slot.LAYER }?.shape
    val fit = when {
        p.isShort && layer == Shape.COAT -> "Choose a coat that ends above the knee so it doesn't shorten your legs."
        p.isShort && bottom == Shape.WIDE -> "Wear the trousers high on the waist and just clear of the floor to lengthen your legs."
        p.isShort -> "Keep the waist high and the hems neat. It makes your legs look longer."
        p.isTall && bottom == Shape.SHORTS -> "Look for a longer inseam so the shorts sit just above the knee."
        p.isTall -> "Your height carries longer cuts well. Check sleeve and leg length before you buy."
        p.build == Build.SLIM -> "A little texture or a relaxed cut adds shape to a slim frame."
        p.build == Build.BROAD -> "Shoulder seams should sit right at the edge of your shoulders. Straight legs balance them."
        p.build == Build.FULL -> "Go for fabric that skims and drapes. A defined shoulder or waist keeps the line clean."
        else -> "A regular fit works here. Tuck in the top to mark the waist."
    }
    val climate = when (weather) {
        Weather.HOT -> "For heat, pick linen, cotton or other open weaves."
        Weather.MILD -> if (layer != null) "The layer comes off easily when the day warms up." else "Light enough for the day. Carry a layer for the evening."
        Weather.COLD -> "Wool and dense knits keep warmth in without bulk."
    }
    return listOf(colour, fit, climate)
}

val Profile.isShort: Boolean get() = heightCm < if (cut == Cut.WOMEN) 160 else 168
val Profile.isTall: Boolean get() = heightCm > if (cut == Cut.WOMEN) 174 else 185

/** Words to search the web with. Only these leave the phone. */
fun query(piece: Piece, profile: Profile, budget: Budget): String {
    val who = when {
        piece.shape in setOf(Shape.DRESS, Shape.GOWN, Shape.SKIRT, Shape.HEEL) -> "women"
        profile.cut == Cut.MEN -> "men"
        profile.cut == Cut.WOMEN -> "women"
        else -> ""
    }
    val sized = piece.shape.slot != Slot.SHOES && piece.shape != Shape.SHAWL
    val size = when {
        !sized -> ""
        profile.isTall -> "tall"
        profile.isShort && who == "women" -> "petite"
        profile.isShort -> "short length"
        else -> ""
    }
    return listOf(budget.words, piece.shade.name, piece.item, who, size).filter { it.isNotEmpty() }.joinToString(" ")
}

fun query(look: Look, profile: Profile): String {
    val who = when (profile.cut) { Cut.MEN -> "men"; Cut.WOMEN -> "women"; Cut.BOTH -> "" }
    return (look.pieces.take(3).joinToString(" ") { "${it.shade.name} ${it.item}" } + " outfit $who").trim()
}

data class Closet(
    val ready: Boolean = false,
    val profile: Profile = Profile(),
    val budget: Budget = Budget.ANY,
    val saved: List<Look> = emptyList(),
) {
    fun toggle(look: Look) = copy(saved = if (saved.any { it.key == look.key }) saved.filter { it.key != look.key } else listOf(look) + saved)

    fun toJson(): JSONObject = JSONObject().put("ready", ready).put("budget", budget.name)
        .put("height", profile.heightCm).put("build", profile.build.name).put("skin", profile.skin)
        .put("undertone", profile.undertone.name).put("cut", profile.cut.name)
        .put("saved", saved.toJsonArray { it.toJson() })

    companion object {
        fun fromJson(j: JSONObject) = Closet(
            j.getBoolean("ready"),
            Profile(
                j.getInt("height"), Build.valueOf(j.getString("build")), j.getInt("skin").coerceIn(SkinTones.indices),
                Undertone.valueOf(j.getString("undertone")), Cut.valueOf(j.getString("cut")),
            ),
            Budget.valueOf(j.getString("budget")),
            j.getJSONArray("saved").mapObjects(Look::fromJson),
        )
    }
}

typealias Update = ((Closet) -> Closet) -> Unit
