@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.layout.ContentScale
import java.text.NumberFormat

fun money(n:Double)=NumberFormat.getNumberInstance(Locale("en","IN")).format(n)

@Composable fun Header(page:Int,date:LocalDate,nickname:String,share:()->Unit){
    Row(Modifier.fillMaxWidth().padding(bottom=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
        Canvas(Modifier.size(46.dp).background(pine,CircleShape)){
            scale(size.width/48f,pivot=Offset.Zero){
                fun path(s:String)=requireNotNull(androidx.core.graphics.PathParser.createPathFromPathData(s)).asComposePath()
                drawPath(path("M24 16C4 7 9 43 24 37C39 43 44 7 24 16Z"),lime)
                drawPath(path("M24 14Q23 5 34 6Q32 14 24 14"),peach)
                drawPath(path("M18 26l4 4 8-9"),pine,style=Stroke(3f,cap=StrokeCap.Round,join=StrokeJoin.Round))
            }
        }
        Column(Modifier.weight(1f)){
            Text(if(page==0)date.format(DateTimeFormatter.ofPattern("EEEE, d MMM",Locale.ENGLISH))
                else "Bitewise  /  "+listOf("","Progress","Together","Personalize")[page],fontSize=12.sp,color=muted,fontWeight=FontWeight.SemiBold)
            Text(listOf(if(nickname.isBlank())"Bitewise" else "Hey, $nickname!","Insights","Buddy","Preferences")[page],fontSize=25.sp,
                fontWeight=FontWeight.Bold,letterSpacing=(-1).sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if(page==0)IconButton(share,Modifier.background(card,CircleShape)){Icon(Icons.Default.Share,"Share monthly card")}
    }
}
@Composable fun Hero(m:YearMonth,now:YearMonth,n:Int,max:Int,still:Boolean,show:(YearMonth)->Unit,add:()->Unit){
    Tile(pine){
        Line{
            Round("‹",m>firstMonth){show(m.minusMonths(1))}
            Bold(m.format(monthFormat))
            Round("›",m<now){show(m.plusMonths(1))}
        }
        Line{
            Column{
                Text("${(max-n).coerceAtLeast(0)}",fontSize=80.sp,lineHeight=85.sp,fontFamily=FontFamily.Serif,color=lime)
                Text(if(max-n==1)"treat left" else "treats left")
            }
            val bob=if(still)0f else rememberInfiniteTransition(label="Apple").animateFloat(
                0f,1f,infiniteRepeatable(tween(1500),RepeatMode.Reverse),label="Float").value
            Canvas(Modifier.fillMaxWidth(.42f).aspectRatio(180f/155f).graphicsLayer{
                translationY=-5.dp.toPx()*bob;rotationZ=bob*3
            }){
                drawIntoCanvas{
                    val c=it.nativeCanvas
                    c.save();c.scale(size.width/180,size.height/155);mascot(c);c.restore()
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            repeat(max){i->Box(Modifier.weight(1f).height(7.dp).background(if(i<n)peach else lime,CircleShape))}
        }
        Hint("$n of $max used"+if(n>max)" · ${n-max} over" else "",Color.White)
        Action("＋ Log a treat",click=add)
    }
}
@Composable fun Game(j:Journal,month:YearMonth,today:LocalDate,shelf:()->Unit,check:(LocalDate,Boolean)->Unit){
    var expanded by rememberSaveable{mutableStateOf(false)}
    var pending by rememberSaveable{mutableStateOf<LocalDate?>(null)}
    val current=month==YearMonth.from(today)
    val done=today in j.checks
    Tile{
        Line{
            Bold("Level ${j.level} · ${j.days*10} XP")
            TextButton(onClick=shelf,colors=ButtonDefaults.textButtonColors(containerColor=paper)){
                Text("🏅 ${badges.count{it.first<=j.days}}/8 badges ›",fontSize=13.sp)
            }
        }
        LinearProgressIndicator(progress={j.days%5/5f},modifier=Modifier.fillMaxWidth().height(8.dp),color=Color(0xff63b784),trackColor=paper)
        val next=badges.firstOrNull{it.first>j.days}
        Hint(if(next==null)"All badges collected!" else "Next badge · ${next.second.substringAfter(' ')} in ${next.first-j.days} check-in"+if(next.first-j.days==1)"" else "s")
        if(current)Week(j,today){pending=it}
        if(current)Action(if(done)"✓ Checked in today · Undo" else "Check in today · +10 XP"){
            if(done)pending=today else check(today,true)
        }
        TextButton({expanded=!expanded},Modifier.fillMaxWidth()){
            Text(if(expanded)"Hide calendar ▴" else "Check-in calendar ▾")
        }
        if(expanded){
            Bold(month.format(monthFormat))
            val offset=month.atDay(1).dayOfWeek.value-1
            Row(Modifier.fillMaxWidth()){
                for(day in listOf("M","T","W","T","F","S","S")){
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Hint(day)}
                }
            }
            repeat((offset+month.lengthOfMonth()+6)/7){week->
                Row(Modifier.fillMaxWidth()){
                    repeat(7){col->
                        val n=week*7+col-offset+1
                        if(n !in 1..month.lengthOfMonth())Spacer(Modifier.weight(1f))
                        else{
                            val date=month.atDay(n)
                            val marked=date in j.checks
                            val outline=if(date==today)Modifier.border(2.dp,ink,CircleShape) else Modifier
                            Box(Modifier.weight(1f).height(42.dp).semantics{
                                contentDescription=date.toString()
                                selected=marked
                            }.clickable(enabled=date<=today){pending=date},contentAlignment=Alignment.Center){
                                Box(Modifier.size(34.dp).then(outline).background(
                                    if(marked)lime else Color.Transparent,CircleShape
                                ),contentAlignment=Alignment.Center){
                                    Text(n.toString(),fontSize=14.sp,color=when{
                                        marked->pine
                                        date>today->muted.copy(alpha=.4f)
                                        else->ink
                                    })
                                }
                            }
                        }
                    }
                }
            }
            Hint("Green dates are checked in. Tap a date to correct it. Use the month arrows above for earlier months.")
        }
    }
    pending?.let{date->
        val removing=date in j.checks
        val label=if(date==today)"today" else date.format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH))
        AlertDialog(
            onDismissRequest={pending=null},
            title={Text(if(removing)"Undo check-in for $label?" else "Check in for $label?")},
            text={Text((if(removing)"This removes 10 XP" else "This adds 10 XP")+
                " and updates your level and badges. Your meals stay unchanged.")},
            confirmButton={TextButton(onClick={
                pending=null
                check(date,!removing)
            }){Text(if(removing)"Undo check-in" else "Add check-in")}},
            dismissButton={TextButton(onClick={pending=null}){Text("Cancel")}}
        )
    }
}
@Composable fun Confetti(finish:()->Unit){
    val t=remember{Animatable(0f)}
    LaunchedEffect(Unit){t.animateTo(1f,tween(2000,easing=LinearEasing));finish()}
    Canvas(Modifier.fillMaxSize()){
        repeat(26){i->
            val point=Offset((i*37%101)/101f*size.width, (t.value*(1.12f+i%7*.07f)-.08f)*size.height)
            rotate(t.value*600,point){
                drawRect(listOf(lime,peach,Color(0xffac97ff),Color(0xffffcf54))[i%4],point,Size(9.dp.toPx(),15.dp.toPx()))
            }
        }
    }
}
@Composable fun YearPage(j:Journal,y:Int,now:YearMonth,year:(Int)->Unit,show:(YearMonth)->Unit){
    Line{
        Round("‹",y>2000){year(y-1)}
        Heading(y.toString())
        Round("›",y<now.year){year(y+1)}
    }
    Text("${j.logs.count{it.date.year==y}} treats logged · ${j.limit(y)} per month")
    repeat(4){row->
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            repeat(3){col->
                val m=YearMonth.of(y,1+row*3+col)
                val n=j.entries(m).size
                val bg=if(n>j.limit(y))peach else if(m==now)pine else card
                Column(Modifier.weight(1f).alpha(if(m>now).35f else 1f).clip(RoundedCornerShape(18.dp))
                    .background(bg).clickable(enabled=m<=now){show(m)}.padding(vertical=24.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    CompositionLocalProvider(LocalContentColor provides when(bg){peach->pine;pine->lime;else->ink}){
                        Bold(m.format(monthFormat).take(3))
                        Spacer(Modifier.height(16.dp))
                        Heading("$n / ${j.limit(y)}")
                    }
                }
            }
        }
    }
    Hint("Choose a month to see its journal. Orange marks months over your limit.")
}
@Composable fun Badges(j:Journal){
    Tile(pine){
        Bold("LEVEL ${j.level} · ${j.days*10} XP")
        Heading("${j.days} daily check-in"+if(j.days==1)"" else "s")
        Hint("Earn 10 XP each day you check in. Five check-ins take you up a level.",Color(0xffcde8dd))
    }
    Heading("${badges.count{it.first<=j.days}} of 8 earned")
    for(pair in badges.chunked(2))Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        pair.forEach{(count,title)->
            Tile(modifier=Modifier.weight(1f)){
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(title.substringBefore(' '),Modifier.alpha(if(count>j.days).55f else 1f),fontSize=37.sp,lineHeight=48.sp)
                    Bold(title.substringAfter(' '))
                    Hint(if(count<=j.days)"✓ Earned" else "${j.days} / $count days")
                }
            }
        }
    }
}
@Composable fun Preference(icon:String,name:String,hint:String,on:Boolean,change:(Boolean)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Box(Modifier.size(42.dp).background(Color(0xffdeefcf),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
            Text(icon,color=pine,fontSize=22.sp)
        }
        Column(Modifier.weight(1f)){Bold(name);Hint(hint)}
        Switch(on,change)
    }
}
@Composable fun ThemePicker(selectedTheme:Appearance,choose:(Appearance)->Unit){
    Bold("Appearance")
    Row(Modifier.fillMaxWidth().background(paper,RoundedCornerShape(18.dp)).padding(4.dp)){
        Appearance.entries.forEach{theme->
            val active=theme==selectedTheme
            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(15.dp))
                .background(if(active)lime else Color.Transparent)
                .semantics{selected=active}
                .clickable(role=Role.RadioButton){choose(theme)},contentAlignment=Alignment.Center){
                Text(theme.title,color=if(active)pine else ink,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}
@Composable fun SettingsPage(j:Journal,y:Int,phone:Main,buddy:BuddyState,save:(Journal)->Unit){
    val limit=j.limit(y)
    Tile(pine){
        Line{
            Bold("MONTHLY GOAL")
            Text("$y",Modifier.background(lime,CircleShape).padding(12.dp,6.dp),color=pine,fontWeight=FontWeight.Bold)
        }
        Line{
            Round("−",limit>1){save(j.copy(limits=j.limits+(y to (limit-1))))}
            Text("$limit",fontSize=64.sp,lineHeight=72.sp,fontFamily=FontFamily.Serif,color=lime)
            Round("+",limit<12){save(j.copy(limits=j.limits+(y to (limit+1))))}
        }
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
            Bold(if(limit==1)"treat per month" else "treats per month")
            Hint("Applies to every month of $y",Color(0xffcde8dd))
        }
    }
    Heading("Make it yours")
    Tile{
        ThemePicker(j.appearance){save(j.copy(appearance=it))}
        HorizontalDivider()
        Preference("♧","Buddy Mode",if(buddy.enabled)"Turn off to hide your buddy and pause sync" else "Show the Buddy tab and resume any saved pairing",buddy.enabled,buddy::toggle)
        HorizontalDivider()
        Preference("✧","Playful effects","Floating mascot and confetti",!j.still){save(j.copy(still=!it))}
        HorizontalDivider()
        Preference("₹","Show spending","Display costs in your journal",!j.hideCost){save(j.copy(hideCost=!it))}
    }
    Tile{
        Bold("Bitewise")
        Hint("Version ${BuildConfig.VERSION_NAME} · GitHub Releases")
        UpdatePanel(phone)
    }
    var expanded by rememberSaveable{mutableStateOf(false)}
    Tile{
        Text((if(expanded)"▾ " else "▸ ")+"Privacy & storage",Modifier.fillMaxWidth().clickable{expanded=!expanded})
        if(expanded)Hint("Your journal stays on this device. Only the previewed image is shared. Uninstalling removes your data.")
    }
}
private data class Download(val message:String=PhoneActivity.status,val busy:Boolean=PhoneActivity.busy,
    val received:Long=PhoneActivity.received,val total:Long=PhoneActivity.total)
@Composable fun UpdatePanel(phone:Main){
    val state by produceState(Download()){
        while(true){value=Download();delay(250)}
    }
    Hint(state.message)
    if(state.total>0){
        LinearProgressIndicator(progress={state.received.toFloat()/state.total},modifier=Modifier.fillMaxWidth())
        Hint(String.format(Locale.US,"%d%% · %.2f / %.2f MB",state.received*100/state.total,state.received/1048576.0,state.total/1048576.0))
    }
    Action(if(state.busy)"Working…" else "Check for updates",!state.busy){phone.check()}
}

@Composable fun Chips(options:List<String>,chosen:List<String>,click:(String)->Unit){
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        options.forEach{item->
            val active=item in chosen
            TextButton({click(item)},shape=RoundedCornerShape(16.dp),contentPadding=PaddingValues(horizontal=10.dp),
                colors=ButtonDefaults.textButtonColors(containerColor=if(active)pine else paper,contentColor=if(active)lime else ink)){
                Text(item,fontSize=14.sp)
            }
        }
    }
}
@Composable fun Sheet(title:String,close:()->Unit,body:@Composable ColumnScope.()->Unit){
    Dialog(close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.widthIn(max=470.dp).fillMaxWidth(.94f).imePadding(),shape=RoundedCornerShape(26.dp),color=card,contentColor=ink){
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Line{Bold(title);Round("×",click=close)}
                body()
            }
        }
    }
}
@Composable fun Editor(initial:Meal,edit:Boolean,today:LocalDate,close:()->Unit,remove:()->Unit,save:(Meal)->Unit){
    var name by rememberSaveable{mutableStateOf(initial.meal)}
    var date by rememberSaveable{mutableStateOf(initial.date)}
    var cost by rememberSaveable{mutableStateOf(if(initial.cost==0.0)"" else initial.cost.toBigDecimal().stripTrailingZeros().toPlainString())}
    val context=LocalContext.current
    Sheet(if(edit)"Edit meal" else "Log a treat",close){
        Hint("One occasion counts once, even with a drink.")
        val chosen=name.split(",").map{it.trim()}.filter{it.isNotEmpty()}
        Chips(foods,chosen){item->
            val updated=(if(item in chosen)chosen-item else chosen+item).joinToString(", ")
            if(updated.length<=90)name=updated
        }
        OutlinedTextField(name,{if(it.length<=90)name=it},Modifier.fillMaxWidth(),label={Text("What did you have?")},singleLine=true)
        OutlinedButton(onClick={
            android.app.DatePickerDialog(context,{_,y,m,d->date=LocalDate.of(y,m+1,d)},date.year,date.monthValue-1,date.dayOfMonth).apply{
                datePicker.minDate=firstMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                datePicker.maxDate=today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.show()
        },modifier=Modifier.fillMaxWidth()){Text("Date   ·   $date")}
        OutlinedTextField(cost,{if(it.matches(Regex("[0-9]{0,6}([.][0-9]{0,2})?")))cost=it},Modifier.fillMaxWidth(),
            label={Text("Cost in ₹ (optional)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
        Action("Save meal",name.isNotBlank()&&(cost.isBlank()||(cost.toDoubleOrNull()?:-1.0) in 0.0..999999.0)){
            save(Meal(name.trim(),date,cost.toDoubleOrNull()?:0.0))
        }
        if(edit)TextButton(remove,Modifier.fillMaxWidth()){Text("Remove meal",color=MaterialTheme.colorScheme.error)}
    }
}
@Composable fun ShareDialog(j:Journal,m:YearMonth,style:Int,choose:(Int)->Unit,close:()->Unit,send:(android.graphics.Bitmap)->Unit){
    val image=remember(j,m,style){poster(j,m,style)}
    val options=listOf("Forest","Peach","Twilight")
    Sheet("Monthly card",close){
        Image(image.asImageBitmap(),"Monthly progress preview",Modifier.heightIn(max=350.dp).aspectRatio(.8f)
            .align(Alignment.CenterHorizontally).clip(RoundedCornerShape(18.dp)),contentScale=ContentScale.Fit)
        Chips(options,listOf(options[style])){choose(options.indexOf(it))}
        Hint("Only the card is shared. Meal details and costs stay private.")
        Action("Share image ↗"){send(image)}
    }
}
