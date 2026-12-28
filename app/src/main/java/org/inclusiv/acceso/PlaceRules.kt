package org.inclusiv.acceso

object PlaceRules {
    fun accessText(access: String): String = when (access) {
        "yes" -> "Acceso indicado como completo"
        "limited" -> "Acceso limitado"
        "no" -> "Sin acceso indicado"
        else -> "Accesibilidad desconocida"
    }

    fun matches(place: Place, term: String, fullOnly: Boolean): Boolean =
        (!fullOnly || place.access == "yes") &&
            (place.name.contains(term.trim(), ignoreCase = true) ||
                place.kind.contains(term.trim(), ignoreCase = true))
}
