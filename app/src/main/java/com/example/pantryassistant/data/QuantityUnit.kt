package com.example.pantryassistant.data

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** What an amount measures. Amounts can only be compared within the same kind. */
enum class AmountKind { COUNT, WEIGHT, VOLUME }

/**
 * The unit a pantry item is counted in. [toBase] converts one unit to the base
 * of its kind: pieces, grams or millilitres. [step] is how much the + and –
 * buttons change the quantity.
 */
enum class QuantityUnit(
    val label: String,
    val longLabel: String,
    val kind: AmountKind,
    val toBase: Double,
    val step: Int,
) {
    PIECES("pcs", "Pieces", AmountKind.COUNT, 1.0, 1),
    GRAMS("g", "Grams (g)", AmountKind.WEIGHT, 1.0, 100),
    KILOGRAMS("kg", "Kilograms (kg)", AmountKind.WEIGHT, 1000.0, 1),
    MILLILITRES("ml", "Millilitres (ml)", AmountKind.VOLUME, 1.0, 100),
    LITRES("L", "Litres (L)", AmountKind.VOLUME, 1000.0, 1),
}

/** An amount in base units: pieces, grams or millilitres. */
data class Amount(val value: Double, val kind: AmountKind) {
    /** "4", "300 g", "1.5 kg", "250 ml", "2 L". */
    fun label(): String = when (kind) {
        AmountKind.COUNT -> number(value)
        AmountKind.WEIGHT -> if (value >= 1000) "${number(value / 1000)} kg" else "${number(value)} g"
        AmountKind.VOLUME -> if (value >= 1000) "${number(value / 1000)} L" else "${number(value)} ml"
    }

    private fun number(v: Double): String {
        val rounded = (v * 10).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.ROOT, "%.1f", rounded)
    }
}

/** "3" for pieces, "500 g", "2 L" otherwise. */
fun formatQuantity(quantity: Int, unit: QuantityUnit): String =
    if (unit == QuantityUnit.PIECES) quantity.toString() else "$quantity ${unit.label}"

/** A pantry item's quantity as an [Amount] in base units. */
val PantryItem.amount: Amount get() = Amount(quantity * unit.toBase, unit.kind)

/** How many [unit]s cover [baseValue], rounded up: 100 ml in litres → 1. */
fun unitsToCover(baseValue: Double, unit: QuantityUnit): Int =
    ceil(baseValue / unit.toBase - 1e-9).toInt().coerceAtLeast(1)

/**
 * Converts a quantity between units of the same kind (500 ml → 1 L is rounded
 * to the nearest whole unit, at least 1). Different kinds can't be converted,
 * so the number is kept as it is.
 */
fun convertQuantity(quantity: Int, from: QuantityUnit, to: QuantityUnit): Int = when {
    from == to -> quantity
    from.kind != to.kind -> quantity
    else -> (quantity * from.toBase / to.toBase).roundToInt().coerceAtLeast(if (quantity > 0) 1 else 0)
}
