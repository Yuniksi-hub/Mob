package com.mosman.zhuki.data

import android.content.Context
import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class GoldRateRepository(private val context: Context) {

    companion object {
        const val PREFS = "gold_rate"
        const val KEY_RATE = "rate_per_gram"
        const val KEY_UPDATED = "updated_at"
        const val DEFAULT_RATE = 7500.0
        private const val TAG = "GoldRate"
    }

    private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    fun currentRate(): Double = prefs.getFloat(KEY_RATE, DEFAULT_RATE.toFloat()).toDouble()

    fun lastUpdated(): Long = prefs.getLong(KEY_UPDATED, 0L)

    fun saveRate(rate: Double) {
        prefs.edit()
            .putFloat(KEY_RATE, rate.toFloat())
            .putLong(KEY_UPDATED, System.currentTimeMillis())
            .apply()
    }

    suspend fun refresh(service: CbrService): Double {
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val cal = Calendar.getInstance()
        val to = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -4)
        val from = fmt.format(cal.time)

        return try {
            val bytes = service.metall(from, to).bytes()
            val xml = String(bytes, Charset.forName("windows-1251"))
            val rate = parseGoldRate(xml)
            if (rate == null) {
                Log.e(TAG, "parse failed, keep current")
                currentRate()
            } else {
                saveRate(rate)
                Log.i(TAG, "rate updated: $rate")
                rate
            }
        } catch (e: Exception) {
            Log.e(TAG, "refresh failed", e)
            currentRate()
        }
    }

    private fun parseGoldRate(xml: String): Double? {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var gold: Double? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "Record") {
                val code = parser.getAttributeValue(null, "Code")
                var price = parser.getAttributeValue(null, "Price")
                if (code == "1") {
                    if (price == null) {
                        val text = StringBuilder()
                        var e = parser.next()
                        while (e != XmlPullParser.END_TAG) {
                            if (e == XmlPullParser.TEXT) text.append(parser.text)
                            e = parser.next()
                        }
                        price = text.toString()
                    }
                    price?.replace(",", ".")?.replace(" ", "")?.toDoubleOrNull()?.let { gold = it }
                }
            }
            event = parser.next()
        }
        return gold
    }
}