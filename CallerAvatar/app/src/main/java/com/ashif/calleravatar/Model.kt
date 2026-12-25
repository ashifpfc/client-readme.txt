package com.ashif.calleravatar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Person(
    var id: String = System.currentTimeMillis().toString(),
    var name: String = "",
    var numbers: String = "",
    var appName: String = "",
    var photo: String? = null,
    var zoom: Float = 1.0f,
    var offX: Float = 0.5f,
    var offY: Float = 0.35f,
    var eyeLine: Float = 0.42f,
    var mouthLine: Float = 0.68f,
    var style: Int = 0,
    var face: Int = 1,
    var tone: Int = 1,
    var body: Int = 2,
    var bodyPhoto: String? = null,
    var rigJson: String? = null,
    var model3d: String = "",
    var outfit: String = "",
    var wearColor: String = "",
    var hairColor: String = "",
    var entry: String = "any",
    var greet: String = "any",
    var during: String = "any",
    var bye: String = "any",
    var fixed: Boolean = false
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id)
        o.put("name", name)
        o.put("numbers", numbers)
        o.put("appName", appName)
        o.put("photo", photo ?: "")
        o.put("zoom", zoom.toDouble())
        o.put("offX", offX.toDouble())
        o.put("offY", offY.toDouble())
        o.put("eyeLine", eyeLine.toDouble())
        o.put("mouthLine", mouthLine.toDouble())
        o.put("style", style)
        o.put("face", face)
        o.put("tone", tone)
        o.put("body", body)
        o.put("bodyPhoto", bodyPhoto ?: "")
        o.put("rigJson", rigJson ?: "")
        o.put("model3d", model3d)
        o.put("outfit", outfit)
        o.put("wearColor", wearColor)
        o.put("hairColor", hairColor)
        o.put("entry", entry)
        o.put("greet", greet)
        o.put("during", during)
        o.put("bye", bye)
        o.put("fixed", fixed)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Person {
            val p = Person()
            p.id = o.optString("id", System.currentTimeMillis().toString())
            p.name = o.optString("name", "")
            p.numbers = o.optString("numbers", "")
            p.appName = o.optString("appName", "")
            val ph = o.optString("photo", "")
            p.photo = if (ph.isEmpty()) null else ph
            p.zoom = o.optDouble("zoom", 1.0).toFloat()
            p.offX = o.optDouble("offX", 0.5).toFloat()
            p.offY = o.optDouble("offY", 0.35).toFloat()
            p.eyeLine = o.optDouble("eyeLine", 0.42).toFloat()
            p.mouthLine = o.optDouble("mouthLine", 0.68).toFloat()
            p.style = o.optInt("style", 0)
            p.face = o.optInt("face", 1)
            p.tone = o.optInt("tone", 1)
            p.body = o.optInt("body", 2)
            // people saved before 3D existed move from the drawn figure to 3D
            if (!o.has("model3d") && p.body == 0) p.body = 2
            p.model3d = o.optString("model3d", "")
            p.outfit = o.optString("outfit", "")
            p.wearColor = o.optString("wearColor", "")
            p.hairColor = o.optString("hairColor", "")
            p.entry = o.optString("entry", "any")
            p.greet = o.optString("greet", "any")
            p.during = o.optString("during", "any")
            p.bye = o.optString("bye", "any")
            p.fixed = o.optBoolean("fixed", false)
            val bp = o.optString("bodyPhoto", "")
            p.bodyPhoto = if (bp.isEmpty()) null else bp
            val rj = o.optString("rigJson", "")
            p.rigJson = if (rj.isEmpty()) null else rj
            return p
        }
    }
}

object Store {

    private fun sp(c: Context) = c.getSharedPreferences("ca_store", Context.MODE_PRIVATE)

    fun all(c: Context): MutableList<Person> {
        val out = mutableListOf<Person>()
        val raw = sp(c).getString("people", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(Person.fromJson(arr.getJSONObject(i)))
        } catch (e: Exception) {
        }
        return out
    }

    fun save(c: Context, list: List<Person>) {
        val arr = JSONArray()
        for (p in list) arr.put(p.toJson())
        sp(c).edit().putString("people", arr.toString()).apply()
    }

    fun put(c: Context, p: Person) {
        val list = all(c)
        val idx = list.indexOfFirst { it.id == p.id }
        if (idx >= 0) list[idx] = p else list.add(p)
        save(c, list)
    }

    fun remove(c: Context, id: String) {
        val list = all(c)
        list.removeAll { it.id == id }
        save(c, list)
    }

    fun byId(c: Context, id: String?): Person? {
        if (id == null) return null
        return all(c).firstOrNull { it.id == id }
    }

    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) if (ch.isDigit()) sb.append(ch)
        return sb.toString()
    }

    fun byNumber(c: Context, number: String?): Person? {
        if (number.isNullOrBlank()) return null
        val d = digits(number)
        if (d.isEmpty()) return null
        val tail = if (d.length > 9) d.substring(d.length - 9) else d
        for (p in all(c)) {
            for (part in p.numbers.split(",", ";", "\n")) {
                val pd = digits(part)
                if (pd.isEmpty()) continue
                val pt = if (pd.length > 9) pd.substring(pd.length - 9) else pd
                if (pt == tail || pd.endsWith(tail) || d.endsWith(pt)) return p
            }
        }
        return null
    }

    fun byAppName(c: Context, title: String?): Person? {
        if (title.isNullOrBlank()) return null
        val t = title.trim().lowercase()
        for (p in all(c)) {
            if (p.appName.isNotBlank()) {
                for (part in p.appName.split(",", ";", "\n")) {
                    val x = part.trim().lowercase()
                    if (x.isNotEmpty() && (t == x || t.contains(x))) return p
                }
            }
            if (p.name.isNotBlank()) {
                val n = p.name.trim().lowercase()
                if (t == n || t.contains(n)) return p
            }
        }
        return byNumber(c, title)
    }
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("ca_prefs", Context.MODE_PRIVATE)

    fun getInt(c: Context, k: String, d: Int) = sp(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getStr(c: Context, k: String): String = sp(c).getString(k, "") ?: ""
    fun setStr(c: Context, k: String, v: String) = sp(c).edit().putString(k, v).apply()
    fun getBool(c: Context, k: String, d: Boolean) = sp(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()

    const val SIZE = "size"
    const val SPEED = "speed"
    const val BOTTOM = "bottom"
    const val LEFT = "left"
    const val WIDTH = "width"
    const val COLOR = "color"
    const val BUBBLE = "bubble"
    const val SPEAK = "speak"
    const val ENABLED = "enabled"
    const val WATCH_WA = "watch_wa"
    const val WATCH_IMO = "watch_imo"
    const val HOLD_AFTER = "hold_after"
    const val OUTGOING = "outgoing"
    const val AUTO = "auto_look"
    const val SHOW = "party_show"
    const val CONTROLS = "call_controls"

    val COLORS = intArrayOf(
        0xFF2F6FED.toInt(), 0xFF18A558.toInt(), 0xFFEF7D00.toInt(),
        0xFFD6334C.toInt(), 0xFF5B5F97.toInt(), 0xFF4E5A65.toInt()
    )
    val COLOR_NAMES = arrayOf("Blue", "Green", "Orange", "Red", "Purple", "Grey")

    val TONES = intArrayOf(
        0xFFF4D5BA.toInt(), 0xFFE8BC96.toInt(), 0xFFD09C72.toInt(), 0xFFA5714C.toInt()
    )
    val TONE_NAMES = arrayOf("Fair", "Wheatish", "Tan", "Deep")

    fun bodyColor(c: Context): Int {
        val i = getInt(c, COLOR, 0)
        return COLORS[if (i in COLORS.indices) i else 0]
    }
}
