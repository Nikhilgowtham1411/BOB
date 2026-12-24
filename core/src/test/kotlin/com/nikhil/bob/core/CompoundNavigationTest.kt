package com.nikhil.bob.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CompoundNavigationTest {
    private var status = Status.FREE
    private val bot = AssistantOrchestrator(InMemoryRepository(), { status }, { status = it })
    private fun action(text: String) = bot.handle(UserInput(text)).proposal?.action

    @Test fun severalStepsThatLeadToOnePlace() {
        val dms = Action.Navigate("instagram", "messages")
        // Exact sentence from the real phone, 2026-12-23.
        assertEquals(dms, action("insta open chedy dms open chey I want to check who texts"))
        assertEquals(dms, action("open insta and check dms"))
        assertEquals(dms, action("dms open chey"))
        assertEquals(dms, action("insta lo naa messages chudali"))
        assertEquals(Action.Navigate("youtube", "shorts"), action("youtube open chesi shorts chupinchu please"))
    }

    @Test fun sentencesFromThePhoneWithTypos() {
        assertEquals(Action.Navigate("instagram", "messages"), action("Opn Instagram and go to dms"))
        assertEquals(Action.OpenApp("instagram"), action("Instagram open CHESI"))
        assertEquals(Action.OpenApp("instagram"), action("instgram opn chey"))
    }

    @Test fun otherRequestsInTheSameSentenceAreNotNavigation() {
        assertNull(action("insta dm open chey priya ki hi pampu"))
        assertNull(action("insta open chey dms delete chey"))
        assertNull(action("insta dms open cheyaku"))
        assertNull(action("youtube open chey dms open chey"))
    }
}
