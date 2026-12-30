package site.albyn.bitewise

import android.os.Bundle
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

fun Journal.streak(day:LocalDate):Int {
    var cursor=if(day in checks)day else day.minusDays(1)
    var count=0
    while(cursor in checks){count++;cursor=cursor.minusDays(1)}
    return count
}
val stages=listOf(0 to "Seed",1 to "Sprout",7 to "Sapling",30 to "In bloom",100 to "Apple tree",365 to "Orchard keeper")
fun stage(days:Int)=stages.indexOfLast{days>=it.first}

@Composable fun Stats(j:Journal,today:LocalDate,m:YearMonth){
    val items=listOf(Triple("🔥","${j.streak(today)} days","Streak"),Triple("🌱","Lv. ${j.level}","Level"),
        if(j.hideCost) Triple("⭐","${j.days*10}","XP") else Triple("💰","₹"+money(j.entries(m).sumOf{it.value.cost}),"Spent"))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        items.forEach{(icon,value,title)->
            Column(Modifier.weight(1f).background(card,RoundedCornerShape(18.dp)).padding(4.dp,12.dp),
                horizontalAlignment=Alignment.CenterHorizontally){
                Text(icon,fontSize=22.sp)
                Text(value,fontSize=15.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Hint(title)
            }
        }
    }
}
@Composable fun Week(j:Journal,today:LocalDate,select:(LocalDate)->Unit){
    val week=(1..7).map{today.plusDays((it-today.dayOfWeek.value).toLong())}
    Line{Bold("This week");Hint("${week.count{it in j.checks}}/7 days")}
    Row{
        week.forEach{day->
            val on=day in j.checks
            Column(Modifier.weight(1f).semantics{contentDescription=day.toString()+" weekly check-in";selected=on}
                .clickable(enabled=day<=today){select(day)},horizontalAlignment=Alignment.CenterHorizontally){
                Hint(day.dayOfWeek.name.take(1))
                Box(Modifier.padding(vertical=4.dp).size(32.dp).then(if(day==today)Modifier.border(1.dp,ink,CircleShape) else Modifier)
                    .background(if(on)lime else paper,CircleShape),contentAlignment=Alignment.Center){
                    Text(if(on)"✓" else day.dayOfMonth.toString(),fontSize=13.sp,color=if(on)pine else if(day>today)muted.copy(alpha=.6f) else ink)
                }
            }
        }
    }
}
@Composable fun Tree(days:Int,still:Boolean,modifier:Modifier){
    val step=stage(days)
    val sway=if(still||step==0)0f else rememberInfiniteTransition(label="Breeze")
        .animateFloat(-1.8f,1.8f,infiniteRepeatable(tween(2400),RepeatMode.Reverse),label="Branches").value
    Canvas(modifier.semantics{contentDescription=stages[step].second}){
        val scaleFactor=minOf(size.width/300f,size.height/156f)
        translate((size.width-300*scaleFactor)/2,(size.height-156*scaleFactor)/2){
            scale(scaleFactor,pivot=Offset.Zero){
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xffd2eedb),Color(0xfffff0b9)),endY=150f),size=Size(300f,156f),cornerRadius=CornerRadius(18f))
                drawCircle(Color(0xffffce6a),18f,Offset(246f,32f))
                for(x in listOf(45f,201f))for(i in 0..2)drawCircle(Color.White.copy(alpha=.85f),if(i==1)10f else 6f,Offset(x+10*i,if(x<100)35f else 52f))
                drawOval(Color(0xffacd999),Offset(0f,111f),Size(300f,43f))
                drawOval(Color(0xff77b17a),Offset(90f,126f),Size(120f,14f))
                val wood=Color(0xff815135)
                if(step==0)drawOval(wood,Offset(144f,120f),Size(12f,9f))
                else rotate(sway,Offset(150f,131f)){
                    val radius=8f+step*5f
                    val y=125f-step*14f
                    for(i in -1..1)drawLine(wood,Offset(150f,130f),Offset(150+i*radius,y+5),3f+step,StrokeCap.Round)
                    for(i in -1..1)drawCircle(listOf(Color(0xff369562),Color(0xff20784e),Color(0xff62b557))[i+1],radius,Offset(150+i*radius,y))
                    drawCircle(Color(0xff87ca58),radius,Offset(150f,y-radius*.75f))
                    if(step>=3)repeat(if(step==5)12 else 6){i->
                        val pos=Offset(150f+(i%4-1.5f)*radius*.78f,y+(i/4-1)*radius*.65f+(i%2)*6)
                        drawCircle(if(step==3)Color(0xffffe0ea) else Color(0xffdf4a38),4.5f,pos)
                        drawCircle(Color.White,1f,pos-Offset(1f,1f))
                    }
                }
                for(i in 0..9)drawCircle(if(i%2==0)Color.White else Color(0xffffec85),2f,Offset(22+i*28f,127f+i%3*6))
            }
        }
    }
}
@Composable fun Orchard(j:Journal,open:(()->Unit)?=null){
    val next=stages.getOrNull(stage(j.days)+1)
    val start=stages[stage(j.days)].first
    Tile{
        Line{Heading("My orchard");Hint("${j.days} days")}
        Tree(j.days,j.still,Modifier.fillMaxWidth().height(if(open==null)176.dp else 124.dp))
        Bold(stages[stage(j.days)].second+" · ${j.days*10} XP")
        LinearProgressIndicator(progress={if(next==null)1f else (j.days-start).toFloat()/(next.first-start)},modifier=Modifier.fillMaxWidth(),color=Color(0xff63b784),trackColor=paper)
        Hint(if(next==null)"Your orchard is fully grown!" else "${next.first-j.days} more check-ins until ${next.second}. Missed days never shrink your tree.")
        if(open!=null)TextButton(onClick=open){Text("View growth & badges ›")}
        else stages.drop(1).forEach{(n,s)->Line{Bold(s);Hint(if(j.days>=n)"✓ Earned" else "$n check-ins")}}
    }
}
