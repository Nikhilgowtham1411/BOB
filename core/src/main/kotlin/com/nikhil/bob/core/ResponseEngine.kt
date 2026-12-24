package com.nikhil.bob.core

data class Line(val text: String, val speech: String)

/** Wording lives behind this interface so a model-backed engine can replace it later. */
interface ResponseEngine {
    fun chat(intent: IntentResult, hour: Int, minute: Int): Line
    fun clarify(intent: IntentResult): Line
}

class RuleResponseEngine : ResponseEngine {
    override fun chat(intent: IntentResult, hour: Int, minute: Int): Line = when (intent.intent) {
        IntentType.GREETING -> when (hour) {
            in 4..11 -> Line("Good morning! Cheppu, em kavali?", "శుభోదయం! చెప్పు.")
            in 12..16 -> Line("Hi! Lunch ayyinda? Cheppu.", "హాయ్! భోజనం అయ్యిందా?")
            else -> Line("Hi! Roju ela gadichindi?", "హాయ్! రోజు ఎలా గడిచింది?")
        }
        IntentType.HELP -> Line(
            "Ivi try chey:\n• Instagram open chey, tarvatha: reels ki po\n• WhatsApp lo personal notes open chesi hi cheppu\n• next reel / back po\n• WhatsApp open chey\n• 5 minutes timer\n• 6:30 am alarm\n• call Amma\n• send hello to Rahul\n• Rahul ki late avthundi ani cheppu\n• same message to Suresh\n• torch on\n• open downloads\n• busy ga unna → reply draft\n• gurthu pettuko ... / em gurthundi",
            "ఇవి ట్రై చెయ్యి.",
        )
        IntentType.TIME -> "%d:%02d".format(hour, minute).let { Line("Ippudu time $it.", "ఇప్పుడు టైమ్ $it.") }
        IntentType.SMALL_TALK -> when (intent.slots["topic"]) {
            "how" -> Line("Nenu bagunna! Nuvvu ela unnav?", "నేను బాగున్నా! నువ్వు ఎలా ఉన్నావ్?")
            "good" -> Line("Super! Ivala em plan?", "సూపర్! ఇవాళ ఏం ప్లాన్?")
            "low" -> Line("Ayyo. Em ayyindi? Cheppu, vintunna.", "అయ్యో. ఏం అయ్యింది? చెప్పు, వింటున్నా.")
            "thanks" -> Line("Parledu dude!", "పర్లేదు!")
            else -> Line("Nenu nee personal assistant ni. Peru inka nuvve pettali.", "నేను నీ పర్సనల్ అసిస్టెంట్ ని.")
        }
        IntentType.ADVICE -> Line(
            "Adi nee decision. Nenu emi cheyyaledu. Cheyyali anukunte direct ga cheppu.",
            "అది నీ నిర్ణయం. నేను ఏమీ చెయ్యలేదు.",
        )
        IntentType.UNSUPPORTED -> when (intent.slots["what"]) {
            "reminder" -> Line("Reminders inka levu. Alarm leda timer pettagalanu.", "రిమైండర్లు ఇంకా లేవు.")
            "system" -> Line("Aa phone setting ni nenu marchalenu. Phone settings nunchi chey.", "ఆ సెట్టింగ్ నేను మార్చలేను.")
            "attachment" -> Line("Photo, file, location, money inka pampalenu. Text messages matrame.", "టెక్స్ట్ మాత్రమే పంపగలను.")
            "whatsapp_call" -> Line("WhatsApp/video call inka cheyyalenu. Normal call cheyagalanu.", "నార్మల్ కాల్ మాత్రమే చేయగలను.")
            "bulk" -> Line("Andariki okesari message pampanu. Okkokkariki draft cheyagalanu.", "అందరికీ ఒకేసారి పంపను.")
            else -> Line("Explain cheyadam inka raadu. Ippudu chinna panulu matrame.", "వివరించడం ఇంకా రాదు.")
        }
        else -> Line(
            "Nenu exact ga catch cheyyalekapoya. Inko sari simple ga cheppu — app open cheyyala, call/message cheyyala, timer/alarm pettala, leka just matladala?",
            "నువ్వు చెప్పింది సరిగ్గా అర్థం కాలేదు. ఇంకోసారి సింపుల్ గా చెప్పు.",
        )
    }

    override fun clarify(intent: IntentResult): Line {
        return when (intent.missingFields.first()) {
            "to" -> Line("Evariki? Peru leda number cheppu.", "ఎవరికి?")
            "body" -> Line("Message lo em rayali?", "మెసేజ్ లో ఏం రాయాలి?")
            "seconds" -> Line("Entha time? Example: 5 minutes.", "ఎంత టైమ్?")
            "time" -> Line("Enni gantalaki? Example: 6:30 am.", "ఎన్ని గంటలకి?")
            "app" -> Line("Ye app lo? (Instagram, YouTube, WhatsApp...)", "ఏ యాప్ లో?")
            "chat" -> Line("Ye chat open cheyyali?", "ఏ చాట్?")
            else -> Line("Em gurthu pettukovalo cheppu.", "ఏం గుర్తు పెట్టుకోవాలో చెప్పు.")
        }
    }
}
