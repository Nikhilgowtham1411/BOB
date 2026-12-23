package com.nikhil.bob.core

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class OrchestratorTest {
    private var status = Status.FREE
    private val memory = InMemoryRepository()
    private val bot = AssistantOrchestrator(memory, { status }, { status = it })

    private fun say(text: String) = bot.handle(UserInput(text))
    private fun action(text: String) = say(text).proposal?.action

    @Test fun deviceActionsBecomeProposals() {
        assertEquals(Action.OpenApp("camera"), action("camera open chey"))
        assertEquals(Action.OpenApp("youtube"), action("youtube open cheyyi"))
        assertEquals(Action.OpenApp("camera"), action("Open the camera"))
        assertEquals(Action.Timer(300), action("5 minutes timer start chey"))
        assertEquals(Action.Alarm(7, 0), action("repu morning 7 ki alarm pettu"))
        assertEquals(Action.Dial("9876543210"), action("call 98765 43210"))
        assertEquals(Action.Sms("9876543210", "Nenu 5 mins lo vasta"), action("sms 9876543210 Nenu 5 mins lo vasta"))
    }

    @Test fun negationNeverProposes() {
        for (text in listOf(
            "amma ki call cheyyaku", "camera open chey ani cheppaledu", "YouTube open chey, actually vaddu",
            "call 9876543210 cheyoddu", "don't open camera", "అమ్మకి కాల్ చేయకు",
        )) assertNull(say(text).proposal)
    }

    @Test fun negatedSleepDoesNotChangeStatus() {
        say("charging lo undi kabatti nidrapotunnadu ani cheppaku")
        assertEquals(Status.FREE, status)
        say("phone charging lo undi")
        assertEquals(Status.CHARGING, status)
    }

    @Test fun adviceAndExplanationDoNotAct() {
        assertNull(say("amma ki call cheyala vadha").proposal)
        assertNull(say("camera gurinchi explain chey").proposal)
        assertNull(say("andariki automatic ga message pampu").proposal)
    }

    @Test fun missingSlotsAreAskedThenFilled() {
        assertNull(say("amma ki call chey").proposal)
        assertEquals(Action.Dial("9876543210"), action("9876543210"))
        assertNull(say("message pampu").proposal)
        assertNull(say("9123456780").proposal)
        assertEquals(Action.Sms("9123456780", "Intiki vastunna"), action("Intiki vastunna"))
        assertNull(say("timer pettu").proposal)
        assertEquals(Action.Timer(600), action("10"))
    }

    @Test fun correctionReplacesTheValue() {
        say("5 minutes timer")
        assertEquals(Action.Timer(900), action("5 kaadu 15 minutes"))
        assertEquals(Action.Timer(1200), action("timer 2 kaadu 20 minutes"))
    }

    @Test fun cancelDropsTheProposal() {
        val id = say("call 9876543210").proposal!!.id
        assertNull(say("vaddu, cancel").proposal)
        assertNull(bot.confirm(id))
    }

    @Test fun confirmationIsSingleUseAndNeverImplied() {
        val first = say("call 9876543210").proposal!!
        assertTrue(first.requiresConfirmation)
        assertEquals(SessionState.AWAITING_CONFIRMATION, bot.session.state)
        assertEquals(first.id, say("sare").proposal?.id)
        assertEquals(Action.Dial("9876543210"), bot.confirm(first.id))
        assertNull(bot.confirm(first.id))
    }

    @Test fun newTurnMakesOldProposalStale() {
        val id = say("call 9876543210").proposal!!.id
        say("ela unnav")
        assertNull(bot.confirm(id))
    }

    @Test fun followUpsUseContext() {
        say("youtube open chey")
        assertEquals(Action.OpenApp("youtube"), action("adi open chey"))
        say("amma ki call chey")
        say("9876543210")
        assertEquals(Action.Dial("9876543210"), action("same person ki call chey"))
        assertNull(say("nanna ki call chey").proposal)
        assertNull(say("same person ki call chey").proposal)
    }

    @Test fun memoryIsExplicitAndPausable() {
        say("naa bike key table meeda undi gurthu pettuko")
        assertEquals("naa bike key table meeda undi", memory.items().single().value)
        say("nenu ivala market ki vella")
        assertEquals(1, memory.items().size)
        memory.paused = true
        say("remember that x")
        assertEquals(1, memory.items().size)
        assertTrue(say("em gurthundi").replyText.contains("bike key"))
        memory.delete(memory.items().single().id)
        assertEquals(0, memory.items().size)
    }

    @Test fun chatForgetDoesNotDeleteByItself() {
        say("remember that x")
        say("anni marchipo")
        assertEquals(1, memory.items().size)
    }

    @Test fun draftNeedsAStatus() {
        assertNull(say("reply draft prepare chey").proposal)
        say("nenu busy ga unna")
        assertEquals(Action.Share(Status.BUSY.template), action("reply draft prepare chey"))
    }

    @Test fun messageBodyMayContainRefusalWords() {
        assertEquals(Action.Sms("9876543210", "ivala raavaddu, don't wait"), action("sms 9876543210 ivala raavaddu, don't wait"))
        assertEquals(Action.Sms("9876543210", "alarm pettu"), action("sms 9876543210 alarm pettu"))
        assertNull(say("sms 9876543210 pampaku").proposal)
        assertNull(say("don't send message to 9876543210").proposal)
    }

    @Test fun rememberingARefusalIsNotACancel() {
        say("naaku sweets vaddu gurthu pettuko")
        assertEquals("naaku sweets vaddu", memory.items().single().value)
        say("don't remember that")
        assertEquals(1, memory.items().size)
    }

    @Test fun stopWordsCancel() {
        for (text in listOf("aapu", "stop", "reply ivvu vaddu cancel")) assertNull(say(text).proposal)
    }

    @Test fun replyCanNameItsStatus() {
        val proposal = say("busy ani reply ivvu").proposal!!
        assertEquals(Action.Share(Status.BUSY.template), proposal.action)
        assertTrue(proposal.requiresConfirmation)
        assertEquals(Status.FREE, status)
    }

    @Test fun navigatesInsideAnApp() {
        assertEquals(Action.OpenApp("instagram"), action("Instagram open chey"))
        assertEquals(Action.Navigate("instagram", "reels"), action("Reels loki po"))
        assertEquals(Action.Navigate("instagram", "search"), action("search ki po"))
        assertEquals(Action.Navigate("instagram", "reels"), action("ఇన్స్టాగ్రామ్ లో రీల్స్ ఓపెన్ చెయ్యి"))
        assertEquals(Action.Navigate("youtube", "shorts"), action("shorts chupinchu"))
        assertEquals(Action.Scroll(true), action("next reel"))
        assertEquals(Action.Back, action("back po"))
        assertNull(say("reels ki vellaku").proposal)
    }

    @Test fun lowRiskRunsWithoutATapButDraftsDoNot() {
        assertTrue(!say("reels ki po").proposal!!.requiresConfirmation)
        assertTrue(!say("5 minutes timer").proposal!!.requiresConfirmation)
        assertTrue(say("call 9876543210").proposal!!.requiresConfirmation)
    }

    @Test fun whatsAppChatWithDraft() {
        val screenshot = "WhatsApp lo personal notes ani untadhi adhi open CHESI say hi"
        val proposal = say(screenshot).proposal!!
        assertEquals(Action.OpenChat("personal notes", "hi"), proposal.action)
        assertTrue(proposal.requiresConfirmation)
        assertEquals(Action.OpenChat("amma", null), action("whatsapp lo amma chat open chey"))
        assertEquals(Action.OpenChat("ravi", "Vastunna"), action("WhatsApp lo ravi open chesi Vastunna ani cheppu"))
    }

    @Test fun busyWithAConditionIsAStatus() {
        say("nenu busy ga unna important aithe message cheyamanu")
        assertEquals(Status.BUSY, status)
    }

    @Test fun modelCommandsAreValidatedConfirmedAndDroppedWhenStale() {
        val turn = say("naaku oka joke cheppu")
        assertTrue(turn.needsModel)
        val line = Line("ok", "ok")
        val accepted = bot.acceptModel(turn.turnId, line, ModelCommand("open_app", mapOf("app" to "camera")))!!
        assertTrue(accepted.proposal!!.requiresConfirmation)
        assertNull(bot.acceptModel(turn.turnId, line, ModelCommand("delete_everything", emptyMap()))!!.proposal)
        assertNull(ModelCommand("navigate", mapOf("app" to "instagram", "destination" to "pay")).toAction())
        assertNull(ModelCommand("call", mapOf("number" to "amma")).toAction())
        say("vere vishayam")
        assertNull(bot.acceptModel(turn.turnId, line, null))
    }

    @Test fun privateTurnsAreMarked() {
        assertTrue(say("remember that pin box lo undi").private)
        assertTrue(say("call 9876543210").private)
        assertTrue(!say("ela unnav").private)
    }

    @Test fun resultsAreReportedTruthfully() {
        val id = say("camera open chey").proposal!!.id
        bot.confirm(id)
        assertEquals(SessionState.EXECUTING, bot.session.state)
        bot.report(ActionResult(ActionStatus.FAILED, "Open avvaledu."))
        assertEquals(SessionState.ERROR, bot.session.state)
    }

    @Test fun commonPresencePhrasesAreRecognized() {
        assertTrue(say("unava").replyText.contains("Nenu bagunna"))
        assertTrue(say("unnava").replyText.contains("Nenu bagunna"))
        assertTrue(say("are you there").replyText.contains("Nenu bagunna"))
    }
}
