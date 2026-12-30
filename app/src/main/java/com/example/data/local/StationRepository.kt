package com.example.data.local

import android.content.Context
import com.example.data.model.Station
import org.json.JSONArray

class StationRepository(private val stationsList: List<Station>) {

    val stations: List<Station> get() = stationsList

    private val byCode: Map<String, Station> = stationsList.associateBy { it.code }

    fun findByCode(code: String): Station? = byCode[code]

    fun indexOf(code: String): Int = byCode[code]?.index ?: -1

    companion object {
        const val ASSET_FILE = "stations.json"
        const val EXPECTED_STATION_COUNT = 36
        val EXCLUDED_GAP_CODES = setOf("PY02", "PY25", "PY26", "PY30", "PY35")

        fun fromJson(json: String): List<Station> {
            val array = JSONArray(json)
            val result = ArrayList<Station>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(
                    Station(
                        code = obj.getString("code"),
                        name = obj.getString("name"),
                        index = i
                    )
                )
            }
            return result
        }

        fun loadFromAssets(context: Context): StationRepository {
            val json = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            return StationRepository(fromJson(json))
        }
    }
}
