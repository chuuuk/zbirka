package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.media.CookTimerEngine
import ua.zbirka.app.data.media.CookTimerStatus
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.ui.components.formatCountdown
import ua.zbirka.app.ui.navigation.ZbirkaBackStack
import ua.zbirka.app.ui.navigation.ZbirkaRoute

class Phase4UiStateAndTimerTest {

    @Test
    fun cookTimerEngineRunsParallelTimersWithPauseResumeAndCompletion() {
        var timers = CookTimerEngine.addTimer(emptyList(), label = "Broth", durationSeconds = 5, id = "t1")
        timers = CookTimerEngine.addTimer(timers, label = "Garlic", durationSeconds = 2, id = "t2")

        assertEquals(2, timers.size)

        // Pause t1 while t2 keeps counting down
        timers = CookTimerEngine.pauseTimer(timers, "t1")
        val tick1 = CookTimerEngine.tick(timers, elapsedSeconds = 2)
        assertEquals(1, tick1.newlyFinished.size)
        assertEquals("t2", tick1.newlyFinished[0].id)

        val t1After = tick1.updatedTimers.first { it.id == "t1" }
        val t2After = tick1.updatedTimers.first { it.id == "t2" }
        assertEquals(5, t1After.remainingSeconds)
        assertEquals(CookTimerStatus.PAUSED, t1After.status)
        assertEquals(0, t2After.remainingSeconds)
        assertEquals(CookTimerStatus.FINISHED, t2After.status)

        // Resume t1 and dismiss t2
        timers = CookTimerEngine.resumeTimer(tick1.updatedTimers, "t1")
        timers = CookTimerEngine.dismissTimer(timers, "t2")
        assertEquals(1, timers.size)

        val tick2 = CookTimerEngine.tick(timers, elapsedSeconds = 5)
        assertEquals(1, tick2.newlyFinished.size)
        assertEquals("t1", tick2.newlyFinished[0].id)
        assertEquals(CookTimerStatus.FINISHED, tick2.updatedTimers[0].status)
    }

    @Test
    fun zbirkaBackStackPushesLinkedRecipesAndCookModeAndPopsCleanly() {
        val recipe = Recipe(id = RecipeId("borscht"), title = "Борщ")
        var stack = ZbirkaBackStack()
        assertFalse(stack.canNavigateBack)
        assertEquals(ZbirkaRoute.Home, stack.current)

        stack = stack.push(ZbirkaRoute.RecipeDetail(RecipeId("borscht")))
        stack = stack.push(ZbirkaRoute.RecipeDetail(RecipeId("pampushky")))
        stack = stack.push(ZbirkaRoute.CookMode(recipe))

        assertTrue(stack.canNavigateBack)
        assertTrue(stack.current is ZbirkaRoute.CookMode)

        stack = stack.pop()
        assertEquals(ZbirkaRoute.RecipeDetail(RecipeId("pampushky")), stack.current)

        stack = stack.popToHome()
        assertEquals(ZbirkaRoute.Home, stack.current)
        assertFalse(stack.canNavigateBack)
    }

    @Test
    fun formatCountdownFormatsMinutesAndHours() {
        assertEquals("00:00", formatCountdown(0))
        assertEquals("05:09", formatCountdown(309))
        assertEquals("1:05:00", formatCountdown(3900))
    }
}
