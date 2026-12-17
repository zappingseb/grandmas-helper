package com.zappingseb.grandmashelper.core

object HelperPhone {
    /**
     * The number the help button calls: the one entered for the helper, else the number of the
     * family card that carries the helper's name. `null` when neither exists.
     *
     * @param cards short name and phone number of every family card
     */
    fun resolve(helperPhone: String, helperName: String, cards: List<Pair<String, String>>): String? {
        val own = helperPhone.trim()
        if (own.isNotEmpty()) return own
        val name = helperName.trim()
        if (name.isEmpty()) return null
        return cards.firstOrNull { it.first.trim().equals(name, ignoreCase = true) && it.second.isNotBlank() }?.second
    }
}
