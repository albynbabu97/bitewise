package site.albyn.bitewise

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

val Context.store by preferencesDataStore("bitewise")
val key = stringPreferencesKey("journal")
val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
val foods = listOf("Porotta","Shawarma","Alfaham","Shawai","Biriyani","Mandi","Soft drink")
val badges = listOf(1 to "🌱 First step",3 to "🌿 Taking root",7 to "🌻 In bloom",
    14 to "🐝 Busy bee",30 to "🍎 First harvest",60 to "🌳 Deep roots",100 to "🏆 Century",365 to "👑 Orchard keeper")

enum class Appearance(val title:String){
    LIGHT("Light"), DARK("Dark"), SYSTEM("System");
    fun dark(systemDark:Boolean)=this==DARK || (this==SYSTEM && systemDark)
}

data class Meal(val meal:String, val date:LocalDate, val cost:Double=0.0)
data class Journal(
    val logs:List<Meal> = emptyList(),
    val limits:Map<Int,Int> = emptyMap(),
    val checks:Set<LocalDate> = emptySet(),
    val still:Boolean=false, val hideCost:Boolean=false,
    val appearance:Appearance=Appearance.LIGHT
){
    fun withCheck(date:LocalDate,checked:Boolean,today:LocalDate):Journal {
        if(date>today || date.year<2000 || (date in checks)==checked)return this
        return copy(checks=if(checked)checks+date else checks-date)
    }
    val days get()=checks.size
    val level get()=days/5+1
    fun limit(year:Int)=limits[year]?:2
    fun entries(month:YearMonth)=logs.withIndex().filter{YearMonth.from(it.value.date)==month}.sortedByDescending{it.value.date}
    fun encode()=JSONObject().apply{
        put("logs",JSONArray().also{a->logs.forEach{a.put(JSONObject().put("date",it.date.toString()).put("meal",it.meal).put("cost",it.cost))}})
        put("limits",JSONObject().also{a->limits.forEach{(y,n)->a.put(y.toString(),n)}})
        put("checkins",JSONObject().also{a->checks.forEach{a.put(it.toString(),true)}})
        put("still",still)
        put("hideCost",hideCost)
        put("appearance",appearance.name)
    }.toString()
    companion object {
        fun decode(raw:String):Journal{
            val o=JSONObject(raw)
            val a=o.getJSONArray("logs")
            val limits=o.getJSONObject("limits")
            val checks=o.optJSONObject("checkins")?:JSONObject()
            return Journal(List(a.length()){i->
                val item=a.getJSONObject(i)
                Meal(item.getString("meal"),LocalDate.parse(item.getString("date")),item.optDouble("cost",0.0))
            }, limits.keys().asSequence().associate{it.toInt() to limits.getInt(it)},
                checks.keys().asSequence().map{LocalDate.parse(it)}.toSet(),o.optBoolean("still"),o.optBoolean("hideCost"),
                Appearance.entries.firstOrNull{it.name==o.optString("appearance")}?:Appearance.LIGHT)
        }
    }
}
