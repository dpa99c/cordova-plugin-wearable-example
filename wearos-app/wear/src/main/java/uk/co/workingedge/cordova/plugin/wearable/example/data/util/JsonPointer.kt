package uk.co.workingedge.cordova.plugin.wearable.example.data.util

import org.json.JSONArray
import org.json.JSONObject

object JsonPointer {
    fun apply(root: JSONObject, pointer: String, value: Any?) {
        // pointer like /a/b/0
        val parts = pointer.trimStart('/').split('/').filter { it.isNotEmpty() }
        var cur: Any = root
        for (i in 0 until parts.size) {
            val p = parts[i]
            val last = i == parts.size - 1
            if (cur is JSONObject) {
                if (last) {
                    if (value is JSONObject) cur.put(p, value) else if (value is JSONArray) cur.put(p, value) else cur.put(p, value)
                } else {
                    if (!cur.has(p) || cur.isNull(p)) cur.put(p, JSONObject())
                    cur = cur.get(p)
                }
            } else if (cur is JSONArray) {
                val idx = p.toIntOrNull() ?: 0
                while (cur.length() <= idx) cur.put(JSONObject())
                if (last) {
                    val toPut = if (value is JSONObject || value is JSONArray) value else value
                    cur.put(idx, toPut)
                } else {
                    cur = cur.get(idx)
                }
            }
        }
    }
}
