package com.nikhil.bob.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessagingTest {
    private var granted = true
    private var channel = Channel.SMS
    private val people = listOf(
        Contact("Amma", "9000000001"),
        Contact("Rahul", "9000000002"),
        Contact("Suresh Kumar", "9000000003"),
        Contact("Priya Sharma", "9000000004", "Mobile"),
        Contact("Priya Reddy", "9000000005", "Mobile"),
    )
    private var status = Status.FREE
    private val bot = AssistantOrchestrator(
        InMemoryRepository(), { status }, { status = it },
        contacts = { if (granted) people else null }, defaultChannel = { channel },
    )

    private fun say(text: String) = bot.handle(UserInput(text))
    private fun action(text: String) = say(text).proposal?.action
    private fun sms(name: String, number: String, body: String) = Action.Send(name, number, body, Channel.SMS)
    private val rahul = "9000000002"

    @Test fun sendByNameRunsWithoutATap() {
        val p = say("Send Hello to Rahul.").proposal!!
        assertEquals(sms("Rahul", rahul, "Hello"), p.action)
        assertTrue(!p.requiresConfirmation)
        assertEquals(sms("Amma", "9000000001", "hello"), action("send hello to Mom"))
    }

    @Test fun naturalPhrasings() {
        assertEquals(sms("Rahul", rahul, "I'll be 10 minutes late"), action("Tell Rahul I'll be 10 minutes late."))
        assertEquals(sms("Rahul", rahul, "nenu late ga vasta"), action("Rahul ki nenu late ga vasta ani cheppu"))
        assertEquals(sms("Amma", "9000000001", "tinnanu"), action("amma ki tinnanu ani message pampu"))
        assertEquals(sms("Suresh Kumar", "9000000003", "call me"), action("message Suresh Kumar call me"))
        assertEquals(sms("Rahul", rahul, "don't wait"), action("tell Rahul don't wait"))
    }

    @Test fun followUps() {
        say("send hello to Rahul")
        assertEquals(sms("Rahul", rahul, "I'll come tomorrow"), action("Tell him I'll come tomorrow."))
        assertEquals(sms("Suresh Kumar", "9000000003", "I'll come tomorrow"), action("Send the same message to Suresh."))
        assertEquals(sms("Rahul", rahul, "I'll come tomorrow"), action("same message Rahul ki pampu"))
    }

    @Test fun channelCanBeNamedOrDefaulted() {
        assertEquals(Action.Send("Rahul", rahul, "hi", Channel.WHATSAPP), action("send hi to Rahul on WhatsApp"))
        assertEquals(Action.Send("Rahul", rahul, "hi", Channel.WHATSAPP), action("whatsapp lo Rahul ki hi pampu"))
        channel = Channel.WHATSAPP
        assertEquals(Action.Send("Rahul", rahul, "hi", Channel.WHATSAPP), action("send hi to Rahul"))
        assertEquals(sms("Rahul", rahul, "hi"), action("send sms hi to Rahul"))
    }

    @Test fun ambiguousNamesAreAsked() {
        val turn = say("send hi to Priya")
        assertNull(turn.proposal)
        assertEquals(2, turn.choices.size)
        assertEquals(sms("Priya Reddy", "9000000005", "hi"), action("2"))
        assertNull(say("call Priya").proposal)
        assertEquals(Action.Call("Priya Sharma", "9000000004"), action("Priya Sharma"))
    }

    @Test fun unknownNameOrMissingPartIsAsked() {
        assertNull(say("send hi to Ramesh").proposal)
        assertEquals(sms("Rahul", rahul, "hi"), action("Rahul"))
        assertNull(say("Rahul ki message pampu").proposal)
        assertEquals(sms("Rahul", rahul, "bayalderanu"), action("bayalderanu"))
    }

    @Test fun missingContactPermissionIsReported() {
        granted = false
        assertEquals("contacts", say("send hi to Rahul").permission)
        assertEquals("contacts", say("tell Rahul I am late").permission)
    }

    @Test fun refusalsAndRiskyRequestsNeverSend() {
        for (text in listOf(
            "don't send hello to Rahul", "Rahul ki hi pampaku", "send hi to Rahul vaddu", "should i send hi to Rahul",
            "Rahul ki hi pampala", "send money to Rahul", "amma ki photo pampu", "andariki hi pampu", "tell me the time",
            "repu morning 7 ki alarm pettu",
        )) assertTrue(action(text) !is Action.Send, text)
    }

    @Test fun calls() {
        assertEquals(Action.Call("Amma", "9000000001"), action("Call Mom."))
        assertEquals(Action.Call("Rahul", rahul), action("Rahul ki call chey"))
        assertEquals(Action.Call("Rahul", rahul), action("call him"))
        assertNull(say("Rahul ki whatsapp video call chey").proposal)
    }

    @Test fun phoneActions() {
        assertEquals(Action.Torch(true), action("torch on chey"))
        assertEquals(Action.Torch(false), action("torch aapu"))
        assertEquals(Action.SystemPanel(true), action("Turn on Bluetooth."))
        assertEquals(Action.Downloads, action("Open my recent downloads."))
        assertEquals(Action.Play("music", "youtube"), action("Open YouTube and play music."))
    }
}
