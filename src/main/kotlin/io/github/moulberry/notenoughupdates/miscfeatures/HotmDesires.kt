package io.github.moulberry.notenoughupdates.miscfeatures

/**
 * TODO(hotm) : l'original ecoute les evenements de tab list et de tooltips pour remplir [desires].
 * Seule la structure de donnees (persistee dans la config) est portee pour l'instant.
 */
object HotmDesires {
    @JvmStatic
    fun wantsPowderInfo(): Boolean = false

    @JvmStatic
    fun appendDesireForType(type: String): String = ""

    data class Desire(
        val name: String,
        val powderRequirement: Int,
    )
}
