package com.theslarty.cadence.media.morse

import kotlin.random.Random

/** Ham radio phrases: made up where there's a callsign, report or name, and otherwise from a list. */
class HamPhrases(private val random: Random) {

    /** What to send, and how to say it when that's different. */
    data class Phrase(val text: String, val spoken: String = text)

    private fun one(vararg choices: String) = choices.random(random)
    private fun one(choices: List<String>) = choices.random(random)

    fun makeUp(): Phrase {
        val name = one(NAMES)
        val (state, stateName) = STATES.entries.random(random).toPair()
        val report = one("599", "5nn", "5nn", "559", "579", "589", "449", "339")
        val (sign, greeting) = listOf(
            "gm" to "good morning", "ga" to "good afternoon", "ge" to "good evening",
        ).random(random)

        return when (random.nextInt(30)) {
            // With a callsign
            0 -> cq("cq de ", "C Q, this is ")
            1 -> cq("cq cq de ", "C Q C Q, this is ")
            2 -> cq("cq pota de ", "C Q pota, this is ")
            3 -> cq("cq sota de ", "C Q sota, this is ")
            4 -> cq("cq test ", "C Q test ", ending = "")
            5 -> withCall("p2p de ", "park to park, this is ")
            6 -> withCall("qrz de ", "Q R Z, this is ")
            7 -> withCall("", "", " tu 73", ", thank you, best regards")
            8 -> withCall("", "", " ur $report", ", your report is ${digits(report)}")
            9 -> withCall("de ", "this is ", "/p", " portable")

            // The usual exchange
            10 -> Phrase("ur rst $report", "your report is ${digits(report)}")
            11, 12 -> Phrase("ur $report $state", "you're ${digits(report)} in $stateName")
            13 -> Phrase("tu ur $report bk", "thank you, you're ${digits(report)}, back to you")
            14 -> Phrase("bk ur $report $state", "back, you're ${digits(report)} in $stateName")
            15 -> Phrase("name is $name")
            16 -> Phrase("op $name in $state", "operator $name in $stateName")
            17 -> Phrase("qth is $state", "location is $stateName")
            18 -> one(CITIES).let { Phrase("qth nr $it", "location near $it") }
            19 -> Phrase("$sign $name", "$greeting $name")
            20 -> Phrase("$sign tnx fer call", "$greeting, thanks for the call")
            21 -> Phrase("tnx $name es 73", "thanks $name, and best regards")
            22 -> Phrase("tu $name gl 73", "thank you $name, good luck, best regards")
            23 -> Phrase("hw cpy $name?", "how do you copy, $name")

            // Chat
            24 -> one("2", "5", "10", "20", "50", "100", "500").let {
                Phrase("pwr is $it watts", "power is $it watts")
            }
            25 -> one(ANTENNAS).let { Phrase("ant is $it", "antenna is $it") }
            26 -> one(WEATHER).let { Phrase("wx is $it", "weather is $it") }
            27 -> (15 + random.nextInt(80)).let { Phrase("wx $it f", "weather, $it degrees") }
            28 -> (2 + random.nextInt(60)).let {
                Phrase("ham fer $it yrs", "ham for $it years")
            }
            else -> (100 + random.nextInt(9900)).toString().padStart(4, '0').let {
                Phrase("park is us $it", "park is U S ${digits(it)}")
            }
        }
    }

    /** Half the time, the callsign is sent twice and followed by "k", as it would be on the air. */
    private fun cq(before: String, spokenBefore: String, ending: String = " k"): Phrase {
        if (random.nextBoolean()) return withCall(before, spokenBefore)
        val call = Practice.randomCallsign(random)
        return Phrase(
            "$before$call $call$ending",
            spokenBefore + Practice.spellPhonetically(call) + if (ending.isEmpty()) "" else ", go ahead",
        )
    }

    private fun withCall(
        before: String, spokenBefore: String, after: String = "", spokenAfter: String = "",
    ): Phrase {
        val call = Practice.randomCallsign(random)
        return Phrase(
            before + call + after,
            spokenBefore + Practice.spellPhonetically(call) + spokenAfter,
        )
    }

    // "n" is short for 9 in a signal report
    private fun digits(text: String) = Practice.spellPhonetically(text.replace('n', '9'))

    companion object {
        private fun list(text: String) = text.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }

        private val WEATHER = list(
            """sunny, cold, warm, windy, rainy, foggy, hot, cloudy, dry, clear, wet, very cold,
            quite warm, cool, a bit windy, nice"""
        )
        private val NAMES = list(
            """bob, jim, john, mike, dave, tom, bill, steve, ann, sue, al, ed, joe, ken, ron, dan, rick,
            paul, mark, gary, don, frank, jack, sam, ben, pete, fred, carl, ray, amy, kate, mary, jane,
            lisa, beth, karen, ruth, max, leo, rob"""
        )
        private val STATES = mapOf(
            "ma" to "Massachusetts", "me" to "Maine", "nh" to "New Hampshire", "vt" to "Vermont",
            "ct" to "Connecticut", "ri" to "Rhode Island", "ny" to "New York", "nj" to "New Jersey",
            "pa" to "Pennsylvania", "md" to "Maryland", "va" to "Virginia", "nc" to "North Carolina",
            "sc" to "South Carolina", "ga" to "Georgia", "fl" to "Florida", "al" to "Alabama",
            "tn" to "Tennessee", "ky" to "Kentucky", "oh" to "Ohio", "mi" to "Michigan",
            "in" to "Indiana", "il" to "Illinois", "wi" to "Wisconsin", "mn" to "Minnesota",
            "ia" to "Iowa", "mo" to "Missouri", "ar" to "Arkansas", "la" to "Louisiana",
            "ks" to "Kansas", "ok" to "Oklahoma", "tx" to "Texas", "co" to "Colorado",
            "nm" to "New Mexico", "az" to "Arizona", "ut" to "Utah", "nv" to "Nevada",
            "id" to "Idaho", "mt" to "Montana", "wy" to "Wyoming", "ca" to "California",
            "or" to "Oregon", "wa" to "Washington",
        )
        private val CITIES = list(
            """boston, denver, austin, dallas, chicago, seattle, portland, atlanta, miami, albany,
            buffalo, detroit, omaha, phoenix, tampa, reno, tulsa, boise, memphis, houston, toledo"""
        )
        private val ANTENNAS = list(
            """a dipole, a vertical, a long wire, a yagi, a loop, a whip, an end fed, up 30 ft, up 50 ft,
            in a tree, in the attic"""
        )
        /** What's sent, and what to say for it. */
        val SAYINGS = mapOf(
            "tnx fer qso" to "thanks for the contact",
            "tu es 73" to "thank you and best regards",
            "ur call?" to "your call?",
            "ur name?" to "your name?",
            "agn pse" to "again please",
            "ur call agn?" to "your call again?",
            "qrl?" to "is this frequency in use?",
            "qrs pse" to "slower please",
            "qsb hr" to "fading here",
            "qrm hr agn pse" to "interference here, again please",
            "solid cpy hr" to "solid copy here",
            "fb sig om" to "fine signal, old man",
            "gl in test" to "good luck in the contest",
            "hpe cuagn" to "hope to see you again",
            "cul es 73" to "see you later, and best regards",
            "nice sig hr" to "nice signal here",
            "tnx fer park" to "thanks for the park",
            "qrp hr" to "low power here",
            "new rig hr" to "new rig here",
            "all ok tu" to "all okay, thank you",
            "ur qth?" to "your location?",
            "ur rst?" to "my signal report?",
            "wat rig?" to "what rig?",
            "wat ant?" to "what antenna?",
            "sri no cpy" to "sorry, no copy",
            "sri qrm" to "sorry, interference",
            "sri om agn?" to "sorry old man, again?",
            "qsy up 2" to "move up two",
            "qsy dn 1" to "move down one",
            "up 1 pse" to "up one please",
            "qrx 5 min" to "wait five minutes",
            "qrx pse" to "wait please",
            "qrt nw" to "shutting down now",
            "qrt fer lunch" to "shutting down for lunch",
            "gud dx om" to "good distance, old man",
            "fb dx" to "great distance",
            "fb cpy om" to "fine copy, old man",
            "fb on ur rig" to "fine business on your rig",
            "fb on qrp" to "fine business on low power",
            "1st qso hr" to "first contact here",
            "1st sota" to "first summit",
            "1st pota today" to "first park today",
            "2nd park today" to "second park today",
            "new park fer me" to "new park for me",
            "new state tu" to "new state, thank you",
            "rig is hb" to "rig is homebrew",
            "rig is old" to "rig is old",
            "key is hb" to "key is homebrew",
            "using a bug" to "using a bug",
            "straight key hr" to "straight key here",
            "paddle hr" to "paddle here",
            "op is new" to "operator is new",
            "new to cw" to "new to C W",
            "cw is fun" to "C W is fun",
            "cw only hr" to "C W only here",
            "band is up" to "the band is up",
            "band is dead" to "the band is dead",
            "band is noisy" to "the band is noisy",
            "cndx gud" to "conditions are good",
            "cndx poor" to "conditions are poor",
            "qrn vy bad" to "static is very bad",
            "sig vy strong" to "signal is very strong",
            "ur sig is weak" to "your signal is weak",
            "ur vy loud hr" to "you're very loud here",
            "ur armchair cpy" to "you're armchair copy",
            "sig up nw" to "signal is up now",
            "sig dn nw" to "signal is down now",
            "es hw is wx?" to "and how is the weather?",
            "wx fb hr" to "weather is great here",
            "snow hr" to "snow here",
            "rain es wind hr" to "rain and wind here",
            "qsl via buro" to "confirm through the bureau",
            "qsl via lotw" to "confirm on logbook of the world",
            "qsl sure" to "confirmation is sure",
            "log is ok" to "the log is okay",
            "ur in log" to "you're in the log",
            "in log tu" to "in the log, thank you",
            "not in log" to "not in the log",
            "dupe b4" to "worked before",
            "qso b4" to "contact before",
            "wkd u b4" to "worked you before",
            "gud to cu agn" to "good to see you again",
            "cu on 40" to "see you on forty",
            "cu on 20m" to "see you on twenty meters",
            "qsy to 30m?" to "move to thirty meters?",
            "try 15m?" to "try fifteen meters?",
            "40m is open" to "forty meters is open",
            "20m is open" to "twenty meters is open",
            "10m is hot" to "ten meters is hot",
            "on the air nw" to "on the air now",
            "on batt pwr" to "on battery power",
            "batt is low" to "battery is low",
            "solar pwr hr" to "solar power here",
            "ant fell dn" to "antenna fell down",
            "ant in tree" to "antenna in a tree",
            "swr is ok" to "S W R is okay",
            "swr is high" to "S W R is high",
            "op in tent" to "operator in a tent",
            "op on summit" to "operator on the summit",
            "at picnic table" to "at a picnic table",
            "cold fingers hr" to "cold fingers here",
            "nr trail" to "near the trail",
            "need 1 more" to "need one more",
            "need 3 more" to "need three more",
            "got 10 tu" to "got ten, thank you",
            "last call" to "last call",
            "any more?" to "any more?",
            "only u om" to "only you, old man",
            "partial call agn" to "partial call again",
            "w6? agn" to "W six, again",
            "k4? pse" to "K four, please",
            "r r tu" to "roger roger, thank you",
            "r fb" to "roger, fine business",
            "r solid" to "roger, solid",
            "bk to u" to "back to you",
            "ok on all" to "okay on all",
            "ok om tnx" to "okay old man, thanks",
            "tnx info" to "thanks for the info",
            "tnx rprt" to "thanks for the report",
            "tnx nice chat" to "thanks, nice chat",
            "enjoyed qso" to "enjoyed the contact",
            "gl on hunt" to "good luck on the hunt",
            "gl es dx" to "good luck and distance",
            "best 73" to "best regards",
            "73 to family" to "best regards to the family",
            "88 es gn" to "love and kisses, and good night",
            "gn om" to "good night, old man",
            "gb es 73" to "goodbye, and best regards",
            "must go nw" to "must go now",
            "xyl calling" to "wife calling",
            "dinner hr" to "dinner here",
            "age hr 60" to "age here sixty",
            "retired hr" to "retired here",
            "wrk in it" to "work in I T",
            "kids asleep hr" to "kids asleep here",
        )
    }
}
