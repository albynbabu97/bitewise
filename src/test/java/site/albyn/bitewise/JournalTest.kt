package site.albyn.bitewise

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class JournalTest {
    @get:Rule val compose=createComposeRule()
    private val sample="""{"logs":[{"date":"2026-12-31","meal":"Porotta, Soft drink","cost":135.5}],"limits":{"2027":3},"checkins":{"2026-12-31":true},"still":true,"hideCost":true}"""
    @Test fun upgradeAndRoundTrip(){
        val j=Journal.decode(sample)
        assertEquals(j,Journal.decode(j.encode()))
        assertEquals(135.5,j.logs.single().cost,0.0)
        assertTrue(j.hideCost&&j.still)
        assertEquals(2,j.limit(2026))
        assertEquals(3,j.limit(2027))
        assertEquals(1,j.days)
        assertEquals(1,j.entries(YearMonth.of(2026,12)).size)
        assertTrue(j.entries(YearMonth.of(2027,1)).isEmpty())
        assertEquals(2,j.copy(checks=(1..5).map{LocalDate.of(2027,1,it)}.toSet()).level)
        repeat(3){
            val card=poster(j,YearMonth.of(2026,12),it)
            assertEquals(1080,card.width)
            assertEquals(1350,card.height)
        }
    }
    @Test fun growthStreakAndSummary(){
        val date=LocalDate.of(2027,1,2)
        val j=Journal.decode(sample).copy(checks=setOf(date.minusDays(1),date.minusDays(2)))
        assertEquals(2,j.streak(date))
        assertEquals(0,j.streak(date.plusDays(1)))
        assertEquals(listOf(0,1,1,2,3,4,5),listOf(0,1,6,7,30,100,365).map{stage(it)})
        val summary=j.snapshot("Test",date)
        assertEquals(summary,Snapshot.parse(summary.code()))
        assertFalse(summary.code().contains("Porotta"))
        assertFalse(summary.code().contains("135.5"))
        assertEquals(0,summary.used)
        assertEquals(3,summary.limit)
    }
    @Test fun appearance(){
        assertEquals(Appearance.LIGHT,Journal.decode(sample).appearance)
        assertFalse(Appearance.LIGHT.dark(true))
        assertTrue(Appearance.DARK.dark(false))
        assertTrue(Appearance.SYSTEM.dark(true))
        assertFalse(Appearance.SYSTEM.dark(false))
        compose.setContent{
            var theme by remember{mutableStateOf(Appearance.LIGHT)}
            ThemePicker(theme){theme=it}
        }
        Appearance.entries.forEach{
            compose.onNodeWithText(it.title).performClick().assertIsSelected()
            assertEquals(it,Journal.decode(Journal(appearance=it).encode()).appearance)
        }
    }
    @Test fun optionalBuddyMode(){
        val context=org.robolectric.RuntimeEnvironment.getApplication()
        val prefs=context.getSharedPreferences("buddy",0)
        prefs.edit().clear().commit()
        val buddy=BuddyState(context)
        assertFalse(buddy.enabled)
        buddy.toggle(true)
        assertFalse(buddy.showOnHome)
        val snapshot=Journal().snapshot("Friend",LocalDate.of(2027,1,1))
        buddy.show(snapshot)
        assertTrue(buddy.showOnHome)
        buddy.toggle(false)
        val restored=BuddyState(context)
        assertFalse(restored.enabled)
        assertFalse(restored.showOnHome)
        assertEquals(snapshot,restored.peer)
        compose.setContent{
            var current by remember{mutableIntStateOf(0)}
            Dock(current,true,restored.enabled){current=it}
        }
        compose.onNodeWithText("Buddy").assertDoesNotExist()
        compose.onNodeWithText("Settings").performClick().assertIsSelected()
        compose.runOnIdle{restored.toggle(true)}
        compose.onNodeWithText("Settings").assertIsSelected()
        compose.onNodeWithText("Buddy").performClick().assertIsSelected()
        assertTrue(restored.showOnHome)
        prefs.edit().remove("enabled").commit()
        assertTrue(BuddyState(context).enabled)
    }
    @Test fun navigation(){
        compose.setContent{
            var page by remember{mutableIntStateOf(0)}
            Dock(page,true){page=it}
        }
        tabs.forEach{compose.onNodeWithText(it).performClick().assertIsSelected()}
    }
    @Test fun correctionPreservesMealsAndRecalculatesRewards(){
        val today=LocalDate.of(2027,1,5)
        val old=Journal.decode(sample)
        val full=(1..4).fold(old){j,n->j.withCheck(today.minusDays(n.toLong()),true,today)}
        assertEquals(2,full.level)
        val corrected=full.withCheck(today.minusDays(1),false,today)
        assertEquals(1,corrected.level)
        assertEquals(4,corrected.days)
        assertEquals(old.logs,corrected.logs)
        assertEquals(old.limits,corrected.limits)
        assertEquals(corrected,Journal.decode(corrected.encode()))
        assertEquals(corrected,corrected.withCheck(today.plusDays(1),true,today))
        assertEquals(corrected,corrected.withCheck(today.minusDays(1),false,today))
        assertEquals(full,corrected.withCheck(today.minusDays(1),true,today))
    }
    @Test fun confirmAndCancelUndo(){
        compose.setContent{
            var j by remember{mutableStateOf(Journal())}
            val date=LocalDate.of(2027,1,5)
            Column(Modifier.verticalScroll(rememberScrollState())){
                Game(j,YearMonth.from(date),date,{}){d,on->j=j.withCheck(d,on,date)}
            }
        }
        val add=compose.onNodeWithText("Check in today · +10 XP")
        val undo=compose.onNodeWithText("✓ Checked in today · Undo")
        compose.onNodeWithContentDescription("2027-01-06 weekly check-in").assertIsNotEnabled()
        compose.onNodeWithContentDescription("2027-01-04 weekly check-in").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        add.performScrollTo().performClick()
        undo.performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Level 1 · 10 XP").assertExists()
        undo.performClick()
        compose.onNodeWithText("Undo check-in").performClick()
        add.assertExists()
        compose.onNodeWithText("Level 1 · 0 XP").assertExists()
        compose.onNodeWithText("Check-in calendar ▾").performScrollTo().performClick()
        val past=compose.onNodeWithContentDescription("2027-01-04")
        past.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Add check-in").performClick()
        past.assertIsSelected().performScrollTo().performClick()
        compose.onNodeWithText("Undo check-in").performClick()
        past.assertIsNotSelected()
        compose.onNodeWithContentDescription("2027-01-06").assertIsNotEnabled()
    }
}
