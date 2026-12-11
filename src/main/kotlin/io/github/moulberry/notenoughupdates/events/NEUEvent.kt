package io.github.moulberry.notenoughupdates.events

/** Evenement NEU minimal : pas encore de bus d'evenements dans le port (post ne fait rien). */
open class NEUEvent {
    var isCanceled = false
    fun post(): Boolean = false
}
