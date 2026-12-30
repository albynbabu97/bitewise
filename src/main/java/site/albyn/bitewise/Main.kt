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

val pine=Color(0xff103d31)
val lime=Color(0xffc7f68c)
val peach=Color(0xffffb58a)
val paper @Composable get()=MaterialTheme.colorScheme.background
val card @Composable get()=MaterialTheme.colorScheme.surface
val ink @Composable get()=MaterialTheme.colorScheme.onSurface
val muted @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val tabs=listOf("Home","Insights","Buddy","Settings")
val firstMonth=YearMonth.of(2000,1)

class Main:PhoneActivity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        enableEdgeToEdge()
        setContent{
            var journal by remember {mutableStateOf<Journal?>(null)}
            var failure by remember {mutableStateOf(false)}
            var attempt by remember {mutableIntStateOf(0)}
            val scope=rememberCoroutineScope()
            LaunchedEffect(attempt){
                failure=false
                try{
                    val stored=store.data.first()[key]
                    if(stored!=null)journal=Journal.decode(stored)
                    else{
                        val info=packageManager.getPackageInfo(packageName,0)
                        val initial=if(info.firstInstallTime!=info.lastUpdateTime ||
                            java.io.File(applicationInfo.dataDir,"app_webview").exists()) readLegacy(this@Main) else Journal()
                        store.edit{it[key]=initial.encode()}
                        journal=initial
                    }
                }catch(e:Exception){failure=true}
            }
            val dark=(journal?.appearance?:Appearance.LIGHT).dark(isSystemInDarkTheme())
            SideEffect {
                val bars=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
                bars.isAppearanceLightStatusBars=!dark
                bars.isAppearanceLightNavigationBars=false
                if(android.os.Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false
            }
            val colors=if(dark)darkColorScheme(background=Color(0xff0c1c18),surface=Color(0xff20352e),
                onSurface=Color(0xffeff9e9),onSurfaceVariant=Color(0xffadc3b5),primary=lime)
                else lightColorScheme(background=Color(0xfff6f6ee),surface=Color.White,onSurface=pine,
                    onSurfaceVariant=Color(0xff5c7066),primary=pine)
            MaterialTheme(colorScheme=colors){
                Surface(Modifier.fillMaxSize(),color=paper,contentColor=ink){
                    val current=journal
                    if(current!=null) Home(current,this@Main){next->
                        journal=next
                        scope.launch{
                            try{ store.edit{it[key]=next.encode()} }
                            catch(e:java.io.IOException){note("Saving failed. Check available storage.")}
                        }
                    } else Box(Modifier.safeDrawingPadding(),contentAlignment=Alignment.Center){
                        if(failure)Column(Modifier.padding(24.dp)){
                            Text("Couldn't load your journal. The original data is unchanged.")
                            TextButton(onClick={attempt++}){Text("Retry")}
                        } else CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

@Composable fun Tile(bg:Color=card,modifier:Modifier=Modifier,body:@Composable ColumnScope.()->Unit){
    val green=bg==pine
    CompositionLocalProvider(LocalContentColor provides if(green)Color.White else ink){
        Column(modifier.fillMaxWidth().background(bg,RoundedCornerShape(if(green)30.dp else 22.dp))
            .padding(if(green)21.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
    }
}
@Composable fun Line(body:@Composable RowScope.()->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,content=body)
}
@Composable fun Heading(s:String)=Text(s,fontSize=21.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp)
@Composable fun Bold(s:String)=Text(s,fontWeight=FontWeight.SemiBold)
@Composable fun Hint(s:String,color:Color=muted)=Text(s,fontSize=14.sp,lineHeight=20.sp,color=color)
@Composable fun Action(label:String,enabled:Boolean=true,click:()->Unit){
    Button(click,Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=enabled,shape=RoundedCornerShape(18.dp),
        colors=ButtonDefaults.buttonColors(containerColor=lime,contentColor=pine)){
        Text(label,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
    }
}
@Composable fun Round(label:String,enabled:Boolean=true,click:()->Unit){
    Box(Modifier.size(46.dp).alpha(if(enabled)1f else .35f).clip(CircleShape)
        .background(LocalContentColor.current.copy(alpha=.1f)).clickable(enabled=enabled,onClick=click),contentAlignment=Alignment.Center){
        Text(label,fontSize=23.sp)
    }
}
@Composable fun Dock(page:Int,still:Boolean,buddyEnabled:Boolean=true,go:(Int)->Unit){
    val visible=if(buddyEnabled)listOf(0,1,2,3) else listOf(0,1,3)
    val slot=visible.indexOf(page).coerceAtLeast(0)
    val pos by animateFloatAsState((slot+.5f)/visible.size,if(still)snap() else tween(255),label="Curve")
    val paths=remember{listOf(
        "M3 10L12 3L21 10V21H15V14H9V21H3Z","M4 20V13M12 20V4M20 20V9",
        "M2 20Q2 13 9 13Q16 13 16 20M5 7A4 4 0 1 0 13 7A4 4 0 1 0 5 7M16 4Q22 7 16 10M18 14Q22 15 22 20",
        "M3 6H10M14 6H21M10 4V8H14V4ZM3 17H6M10 17H21M6 15V19H10V15Z"
    ).map{requireNotNull(androidx.core.graphics.PathParser.createPathFromPathData(it)).asComposePath()}}
    Box(Modifier.fillMaxWidth().height(90.dp)){
        Canvas(Modifier.matchParentSize()){
            val x=10.dp.toPx()+(size.width-20.dp.toPx())*pos
            val h=minOf(43.dp.toPx(),x,size.width-x)
            val y=24.dp.toPx();val top=5.dp.toPx();val r=18.dp.toPx()
            val w=size.width;val b=size.height
            drawPath(Path().apply{
                moveTo(0f,y);lineTo(x-h,y)
                cubicTo(x-h*.51f,y,x-r,top,x,top)
                cubicTo(x+r,top,x+h*.51f,y,x+h,y)
                lineTo(w,y);lineTo(w,b);lineTo(0f,b);close()
            },Color(0xff0c352e))
            drawCircle(lime,21.dp.toPx(),Offset(x,31.dp.toPx()))
        }
        Row(Modifier.fillMaxSize().padding(horizontal=10.dp)){
            visible.forEach{i->
                val name=tabs[i]
                val on=i==page
                val y by animateDpAsState(if(on)19.dp else 31.dp,if(still)snap() else tween(220),label="Lift")
                Box(Modifier.weight(1f).fillMaxHeight().semantics{selected=on}.clickable{go(i)}){
                    Canvas(Modifier.align(Alignment.TopCenter).offset(y=y).size(24.dp)){
                        scale(size.width/24f,pivot=Offset.Zero){
                            drawPath(paths[i],if(on)pine else Color.White,style=Stroke(2f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                        }
                    }
                    Text(name,Modifier.align(Alignment.BottomCenter).padding(bottom=9.dp),fontSize=12.sp,
                        color=if(on)lime else Color(0xffd2e5dc),fontWeight=if(on)FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Home(j:Journal,phone:Main,save:(Journal)->Unit){
    var today by remember{mutableStateOf(LocalDate.now())}
    val now=YearMonth.from(today)
    val buddy=remember{BuddyState(phone)}
    var orchard by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(buddy.enabled,buddy.token,j.logs,j.checks,j.limits,buddy.nickname,today){
        while(buddy.enabled && buddy.token.isNotEmpty()){
            if(phone.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){
                buddy.sync(j.snapshot(buddy.nickname,today))
            }
            delay(30000)
        }
    }
    var selectedPage by rememberSaveable{mutableIntStateOf(0)}
    val page=if(selectedPage==2 && !buddy.enabled)0 else selectedPage
    var month by rememberSaveable{mutableStateOf(now)}
    var year by rememberSaveable{mutableIntStateOf(month.year)}
    var editor by rememberSaveable{mutableStateOf<Int?>(null)}
    var preset by rememberSaveable{mutableStateOf("")}
    var sharing by rememberSaveable{mutableStateOf(false)}
    var style by rememberSaveable{mutableIntStateOf(0)}
    var removed by remember{mutableStateOf<IndexedValue<Meal>?>(null)}
    var party by remember{mutableStateOf(false)}
    val scroll=rememberScrollState()
    val scope=rememberCoroutineScope()
    fun go(i:Int){orchard=false;selectedPage=i;scope.launch{scroll.scrollTo(0)}}
    fun show(m:YearMonth){month=m;year=m.year;go(0)}
    BackHandler(page!=0||month!=now){show(now)}
    LaunchedEffect(Unit){
        while(true){
            val date=LocalDate.now()
            if(date!=today){
                if(month==YearMonth.from(today)&&month!=YearMonth.from(date)){month=YearMonth.from(date);year=month.year}
                today=date
            }
            delay(15000)
        }
    }
    val bottomInset=WindowInsets.navigationBars.getBottom(androidx.compose.ui.platform.LocalDensity.current)
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0x3875d4bb),Color(0x40ffbc6c),Color.Transparent,paper)))
        .drawWithContent {
            drawContent()
            val bottom=bottomInset.toFloat()
            if(bottom>0) drawRect(Color(0xff0c352e),Offset(0f,size.height-bottom),Size(size.width,bottom))
        }.safeDrawingPadding(),contentAlignment=Alignment.TopCenter){
        Box(Modifier.widthIn(max=560.dp).fillMaxSize()){
            CompositionLocalProvider(LocalOverscrollConfiguration provides null){
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start=18.dp,end=18.dp,top=16.dp,bottom=102.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)){
                Header(page,today,buddy.nickname){sharing=true}
                when(page){
                    0->{
                        val entries=j.entries(month)
                        Hero(month,now,entries.size,j.limit(month.year),j.still,::show){preset="";editor=-1}
                        Stats(j,today,month)
                        Game(j,month,today,{go(1);orchard=true}){date,checked->
                            val next=j.withCheck(date,checked,LocalDate.now())
                            if(next!=j){
                                save(next)
                                if(!checked){
                                    party=false
                                    phone.note("Check-in removed · −10 XP")
                                }else{
                                val badge=badges.find{it.first==next.days}
                                phone.note(when{
                                    badge!=null->"${badge.second} unlocked!"
                                    next.days%5==0->"Level ${next.level} reached!"
                                    else->"+10 XP · Checked in!"
                                })
                                party=!j.still && android.animation.ValueAnimator.areAnimatorsEnabled()
                                }
                            }
                        }
                        if(month==now && buddy.showOnHome)BuddyCard(buddy){go(2)}
                        Orchard(j){go(1);orchard=true}
                        Line{
                            Heading("Meal journal")
                            if(!j.hideCost)Hint("₹${money(entries.sumOf{it.value.cost})} logged")
                        }
                        if(entries.isEmpty())Tile{
                            Bold("No treats logged yet")
                            Hint("Choose a favourite to start. Add a drink or another dish to the same meal.")
                            Chips(listOf("Porotta","Shawarma","Biriyani"),emptyList()){preset=it;editor=-1}
                        }
                        removed?.let{old->
                            TextButton(onClick={
                                save(j.copy(logs=j.logs.toMutableList().apply{add(old.index.coerceAtMost(size),old.value)}))
                                removed=null
                            }){Text("Undo removal")}
                        }
                        entries.forEach{(i,m)->Tile{
                            Line{
                                Column(Modifier.weight(1f)){
                                    Bold(m.meal)
                                    Hint(m.date.toString()+if(j.hideCost)"" else "  ·  ₹${money(m.cost)}")
                                }
                                TextButton(onClick={editor=i}){Text("Edit")}
                            }
                        }}
                        if(month!=now)TextButton(onClick={show(now)}){Text("Back to this month")}
                    }
                    1->{
                        Chips(listOf("Year","Orchard & badges"),listOf(if(orchard)"Orchard & badges" else "Year")){
                            orchard=it!="Year"
                        }
                        if(orchard){Orchard(j);Badges(j)}
                        else YearPage(j,year,now,{year=it},::show)
                    }
                    2->BuddyPage(buddy,j,today)
                    else->{Profile(buddy);SettingsPage(j,year,phone,buddy,save)}
                }
            }
            }
            // Let content scroll behind the curve instead of clipping at the top of a rectangular footer.
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to paper.copy(alpha=0f), .26f to paper, 1f to paper))){
                Dock(page,j.still,buddy.enabled,::go)
            }
        }
        if(party)Confetti{party=false}
    }
    editor?.let{i->
        val initial=j.logs.getOrNull(i)?:Meal(preset,if(month==now)today else month.atDay(1))
        Editor(initial,i>=0,today,{editor=null},{
            removed=IndexedValue(i,initial)
            save(j.copy(logs=j.logs.toMutableList().apply{removeAt(i)}))
            editor=null;go(0)
        }){meal->
            save(j.copy(logs=j.logs.toMutableList().apply{if(i<0)add(meal) else set(i,meal)}))
            editor=null;removed=null;show(YearMonth.from(meal.date))
            phone.note(if(i<0)"Meal saved" else "Meal updated")
        }
    }
    if(sharing)ShareDialog(j,month,style,{style=it},{sharing=false}){phone.shareCard(it)}
}
