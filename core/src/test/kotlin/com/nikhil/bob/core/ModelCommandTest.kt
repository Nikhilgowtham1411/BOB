package com.nikhil.bob.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelCommandTest {
    private var status = Status.FREE
    private val bot = AssistantOrchestrator(
        InMemoryRepository(), { status }, { status = it },
        contacts = { listOf(Contact("Rahul", "9000000002")) },
    )

    @Test fun parsesRepliesAndCommands() {
        assertEquals("torch on", ModelText.parse("COMMAND: torch on").command)
        assertEquals("call Rahul", ModelText.parse("<think>x</think>\n**COMMAND: call Rahul**").command)
        assertNull(ModelText.parse("Bagunna dude!").command)
    }

    @Test fun modelCommandsUseTheSameRulesButExternalOnesWaitForATap() {
        val weak = bot.handle(UserInput("cheekati ga undi emaina chey"))
        assertTrue(weak.needsModel)
        assertTrue(!bot.acceptCommand(weak.turnId, "torch on")!!.proposal!!.requiresConfirmation)
        val again = bot.handle(UserInput("vaadiki okasari cheppu bayya"))
        val sent = bot.acceptCommand(again.turnId, "send hi to Rahul")!!
        assertTrue(sent.proposal!!.requiresConfirmation)
    }

    @Test fun staleOrUselessCommandsAreDropped() {
        val old = bot.handle(UserInput("cheekati ga undi emaina chey"))
        bot.handle(UserInput("torch on"))
        assertNull(bot.acceptCommand(old.turnId, "torch off"))
        val weak = bot.handle(UserInput("emito teliyani vishayam"))
        assertNull(bot.acceptCommand(weak.turnId, "blah blah blah"))
    }
}
