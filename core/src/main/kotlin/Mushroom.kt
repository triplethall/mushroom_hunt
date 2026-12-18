package ru.triplethall.mushroomhunt

/** Один из трёх грибов базового мешка и его эффект по игровому описанию. */
data class Mushroom(val type: MushroomType) {
    val isEdible: Boolean get() = type.isEdible
    val damage: Int get() = type.damage
}

enum class MushroomType(
    val localizationKey: String,
    val isEdible: Boolean,
    val damage: Int
) {
    WHITE("mushroom.white", isEdible = true, damage = 0),
    TOADSTOOL("mushroom.toadstool", isEdible = false, damage = 1),
    FLY_AGARIC("mushroom.flyAgaric", isEdible = false, damage = 2)
}

/** Стартовый мешок: 3 белых, 2 поганки, 2 мухомора; порядок фиксирован после тасовки. */
class MushroomBag private constructor(val contents: MutableList<Mushroom>) {

    fun takeOne(): Mushroom? = if (contents.isEmpty()) null else contents.removeAt(0)

    fun describe(): String = MushroomType.values()
        .mapNotNull { type ->
            val count = contents.count { it.type == type }
            if (count == 0) null else "${Localization[type.localizationKey]}: $count"
        }
        .joinToString(", ")

    companion object {
        fun createInitial(): MushroomBag {
            val contents = buildList {
                repeat(WHITE_COUNT) { add(Mushroom(MushroomType.WHITE)) }
                repeat(TOADSTOOL_COUNT) { add(Mushroom(MushroomType.TOADSTOOL)) }
                repeat(FLY_AGARIC_COUNT) { add(Mushroom(MushroomType.FLY_AGARIC)) }
            }.shuffled().toMutableList()
            return MushroomBag(contents)
        }

        private const val WHITE_COUNT = 3
        private const val TOADSTOOL_COUNT = 2
        private const val FLY_AGARIC_COUNT = 2
    }
}
