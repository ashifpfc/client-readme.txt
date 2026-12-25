package com.ashif.calleravatar

import android.content.Context

/** Picks a fresh character for every call. Nothing repeats until every choice has had its turn. */
object AutoLook {

    fun applies(c: Context, p: Person?): Boolean =
        Prefs.getBool(c, Prefs.AUTO, true) && (p == null || (p.body == 2 && !p.fixed))

    /** The scene a call opens with, so that every call starts differently. */
    fun firstScene(c: Context): String = draw(
        c, "scene",
        listOf("duo", "team", "fight", "pull", "dog", "wedding", "kids", "cat", "flowers", "banner")
    )

    /** A new look; a saved person keeps the name and the Male / Female setting. */
    fun next(c: Context, p: Person?): Person {
        val female = if (p != null) p.style == 1 else draw(c, "who", listOf("f", "m", "f", "m")) == "f"
        val q = Person()
        if (p != null) {
            q.id = p.id
            q.name = p.name
        }
        val g = if (female) "f" else "m"
        q.style = if (female) 1 else 0
        q.body = 2
        q.model3d = draw(c, "model_$g", Look.people(female).map { it.first })
        q.outfit = draw(c, "wear_$g", Look.wear(female).map { it.first })
        q.wearColor = draw(c, "color", Look.WEAR_COLORS.map { it.first })
        q.hairColor = draw(c, "hair", listOf("", "", "", "#3b2418", "#6b3a1e"))
        q.tone = draw(c, "tone", listOf("0", "1", "1", "2")).toInt()
        q.entry = draw(c, "entry", listOf("dance", "walk", "dance", "sit"))
        q.greet = draw(c, "greet", Look.GREET.drop(1).map { it.first })
        q.during = draw(c, "during", listOf("dance", "talk", "dance", "sit"))
        q.bye = draw(c, "bye", Look.BYE.drop(1).map { it.first })
        return q
    }

    /** Works like a shuffled pack of cards that is remembered between calls. */
    private fun draw(c: Context, key: String, all: List<String>): String {
        val k = "bag_$key"
        val lastKey = "last_$key"
        val left = Prefs.getStr(c, k).split("|").filter { it.isNotEmpty() }
            .mapNotNull { it.toIntOrNull() }.filter { it in all.indices }.toMutableList()
        if (left.isEmpty()) {
            left.addAll(all.indices.shuffled())
            val last = Prefs.getStr(c, lastKey)
            if (left.size > 1 && all[left[0]] == last) left.add(left.removeAt(0))
        }
        val i = left.removeAt(0)
        Prefs.setStr(c, k, left.joinToString("|"))
        Prefs.setStr(c, lastKey, all[i])
        return all[i]
    }
}
