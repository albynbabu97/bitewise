package site.albyn.bitewise

import androidx.compose.runtime.*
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
    @Test fun navigation(){
        compose.setContent{
            var page by remember{mutableIntStateOf(0)}
            Dock(page,true){page=it}
        }
        tabs.forEach{compose.onNodeWithText(it).performClick().assertIsSelected()}
    }
    @Test fun checkInOnlyOnce(){
        compose.setContent{
            var j by remember{mutableStateOf(Journal())}
            val date=LocalDate.of(2027,1,1)
            Game(j,true,date,{}){j=j.copy(checks=j.checks+date)}
        }
        compose.onNodeWithText("Check in today · +10 XP").performClick()
        compose.onNodeWithText("✓ Checked in today").assertIsNotEnabled()
        compose.onNodeWithText("Level 1 · 10 XP").assertExists()
    }
}
