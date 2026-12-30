package site.albyn.bitewise

import android.graphics.*
import androidx.core.graphics.PathParser
import java.time.YearMonth
import java.util.Locale

private fun rgb(s:String)=Color.parseColor("#"+s)
private val themes=listOf(
    listOf("103d31","fff9e9","c7f68c","ffb58a"),
    listOf("ffcfad","4c2336","fff5c9","ed705e"),
    listOf("302451","fff5e0","cfbbff","ffba76")
)
private class Art(val c:Canvas){
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    fun shape(path:String,color:Int){
        p.color=color
        c.drawPath(requireNotNull(PathParser.createPathFromPathData(path)),p)
    }
    fun dot(x:Int,y:Int,r:Int,color:Int){
        p.color=color
        c.drawCircle(x.toFloat(),y.toFloat(),r.toFloat(),p)
    }
    fun star(x:Int,y:Int,r:Int,color:Int){
        shape("M$x ${y-r}q0 $r $r $r q-$r 0 -$r $r q0 -$r -$r -$r q$r 0 $r -$r",color)
    }
    fun text(s:String,x:Int,y:Int,size:Int,color:Int,align:Paint.Align=Paint.Align.CENTER,face:Typeface=Typeface.DEFAULT_BOLD){
        p.color=color;p.textAlign=align;p.typeface=face;p.textSize=size.toFloat()
        if(p.measureText(s)>920)p.textSize*=920/p.measureText(s)
        c.drawText(s,x.toFloat(),y.toFloat(),p)
    }
}
fun mascot(c:Canvas){
    with(Art(c)){
        dot(98,80,70,rgb("245343"))
        shape("M97 43Q61 17 40 57C17 103 67 145 91 134C117 145 150 113 146 88Q129 86 131 71Q105 68 119 43Z",rgb("c7f68c"))
        shape("M93 39Q90 5 130 6Q126 33 93 39",rgb("ffb58a"))
        dot(71,78,5,rgb("103d31"));dot(108,78,5,rgb("103d31"))
        shape("M79 90Q90 93 101 90Q90 114 79 90",rgb("103d31"))
        dot(61,89,6,rgb("ff997d"));dot(119,89,6,rgb("ff997d"))
        shape("M25 10L29 24L43 28L29 32L25 46L21 32L7 28L21 24Z",Color.WHITE)
    }
}
fun poster(j:Journal,m:YearMonth,theme:Int):Bitmap {
    val result=Bitmap.createBitmap(1080,1350,Bitmap.Config.ARGB_8888)
    val (bg,ink,accent,pop)=themes[theme].map(::rgb)
    val n=j.entries(m).size
    val limit=j.limit(m.year)
    with(Art(Canvas(result))){
        c.drawColor(bg)
        val serif=Typeface.create("serif",Typeface.BOLD)
        text("Bitewise",76,126,72,ink,Paint.Align.LEFT,serif)
        text(m.format(monthFormat).uppercase(Locale.ENGLISH),1004,116,34,ink,Paint.Align.RIGHT)
        p.color=ink;p.alpha=80;c.drawRect(76f,178f,1004f,181f,p)
        dot(540,511,264,(ink and 0xffffff) or 0x10000000)
        dot(540,511,225,(ink and 0xffffff) or 0x12000000)
        c.save();c.translate(540f,526f);c.rotate(-7.45f)
        shape("M0 -127 C-204 -215 -265 48 -130 168 Q-79 211 0 183 Q79 211 130 168 C265 48 204 -215 0 -127",accent)
        shape("M0 -143 Q2 -252 142 -232 Q122 -130 0 -143",pop)
        for(x in listOf(-68,68)){
            dot(x,2,19,rgb("21352f"));dot(x-5,-4,5,Color.WHITE);dot((x*1.54).toInt(),47,22,rgb("ff997d"))
        }
        shape("M-38 39 Q0 48 38 39 Q0 124 -38 39",rgb("21352f"))
        c.restore()
        star(205,380,46,ink);star(847,600,52,ink);star(821,323,23,ink);star(245,688,22,ink)
        text("$n of $limit",540,902,146,accent,face=serif)
        text("Treats logged  /  Monthly goal",540,974,42,ink,face=Typeface.DEFAULT)
        val w=920f/limit
        repeat(limit){i->
            p.color=if(i<n)pop else ink
            if(i>=n)p.alpha=64
            c.drawRect(80+i*w,1036f,72+(i+1)*w,1058f,p)
        }
        val count=j.checks.count{YearMonth.from(it)==m}
        text("LEVEL ${j.level}    •    ${j.days*10} XP    •    $count CHECK-INS THIS MONTH",540,1178,32,ink)
        text("Every bite is a choice.",540,1270,46,accent,face=Typeface.create("serif",Typeface.ITALIC))
    }
    return result
}
