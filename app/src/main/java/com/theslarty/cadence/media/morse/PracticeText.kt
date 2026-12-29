package com.theslarty.cadence.media.morse

object PracticeText {
    private fun words(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    val WORDS = words(
        """
        the of and a to in is you that it he was for on are as with his they i at be this have
        from or one had by word but not what all were we when your can said there use an each
        which she do how their if will up other about out many then them these so some her would
        make like him into time has look two more write go see number no way could people my than
        first water been call who oil its now find long down day did get come made may part over
        new sound take only little work know place year live me back give most very after thing
        our just name good sentence man think say great where help through much before line right
        too mean old any same tell boy follow came want show also around form three small set put
        end does another well large must big even such because turn here why ask went men read need
        land different home us move try kind hand picture again change off play spell air away
        animal house point page letter mother answer found study still learn should world high
        every near add food between own below country plant last school father keep tree never
        start city earth eye light thought head under story saw left few while along might close
        something seem next hard open example begin life always those both paper together got group
        often run important until children side feet car mile night walk white sea began grow took
        river four carry state once book hear stop without second later miss idea enough eat face
        watch far really almost let above girl sometimes mountain cut young talk soon list song
        being leave family quick box zero just six fox jump yes quiet key week extra
        """
    ).distinct()

    val SHORT_WORDS = (WORDS.filter { it.length in 2..4 } + words(
        """
        am oh ok hi ace act age ago aid aim ant arc arm art ash ate awe axe bag bar bat bay bed
        bee bet bid bin bit bow bun bus buy cab cap cat cob cow cub cup dad dam den dew dig dim
        dip dot dry due dug ear egg elf elm era eve fan fee fig fin fit fix fly fog fun fur gap
        gas gem got gum guy gym ham hat hay hen hid hip hop hot hub hug hum ice ink inn ivy jam
        jar jaw jet job jog joy key kid kit lab lap lay leg let lid lip lit log lot low map mat
        mix mob mop mud mug nap net nod nor nut oak oar oat odd ore owl own pad pan pat paw pay
        pea pen pet pie pig pin pit pot pup ran raw ray red rid rim rip rod row rub rug rye sat
        saw shy sip sir sit ski sky sly son spa sum tab tag tan tap tar tax tea ten tie tin tip
        toe ton top toy tub tug van vet via wag wax web wet wig win wit won yak yet zip zoo able
        acid aged aunt baby bake ball band bank bare barn base bath bead beam bean bear beat
        beef been bell belt bend bent best bike bird bite blow blue boat body boil bold bolt
        bone born boss bowl bulb bulk bump busy cafe cage cake calm camp card care cart case
        cash cast cave cell chat chef chin chip city clay clip club coal coat code coin cold
        cook cool cope copy cord core corn cost crew crop cube cure curl dare dark data date
        dawn deal dear deck deep deer desk dial dice diet dime dish dive dock door dose down
        drag draw drew drop drum duck dull dust duty earn east easy edge exam exit fact fade
        fail fair fall fame farm fast feed feel fell felt file fill film fine fire firm fish
        flag flat flew flip flow foam fold folk fond fool fork form fort free frog fuel full
        fund gain game gate gave gear gift glad glow glue goal goat gold golf gone gray grew
        grid grin grip hail hair half hall halt hawk heal heap heat heel held hero hide hill
        hint hire hole hook hope horn host hour huge hunt icon idle inch iron item jazz join
        joke jump june july keen kick kind king kite knee knew knot lack lady laid lake lamb
        lamp lane last late lawn lazy lead leaf lean leap lend lens less lift lime lion load
        loan lock loft logo lone loop lose loss lost loud love luck lung mail main mall many
        mark mask meal meat meet melt menu mild milk mill mind mine mint mist mode mood moon
        moss moth myth nail navy neat neck nest news nice nine node none noon nose note odds
        once onto oven pace pack paid pair pale palm park pass past path peak pear peel pick
        pier pile pine pink pint pipe plan plot plug plus poem poet pole poll pond pony pool
        poor pork port pose post pour pull pump pure push quiz race rack rail rain rank rare
        rate real rear rely rent rest rice rich ride ring rise risk road roar rock role roll
        roof room root rope rose rule rush rust safe sail salt same sand sang save seal seat
        seed seek seen self sell send sent ship shoe shop shut sign silk sing sink site size
        skin skip slip slow snap snow soap sock soda sofa soft soil sold sole solo song sort
        soul soup sour spin spot star stay stem step stir suit sung sunk sure surf swim tail
        tale talk tall tank tape task taxi team tear tend tent term test text thin tide tidy
        tile till tiny tire toad told tone tool torn tour town trap tray trim trip true tube
        tune twin type unit upon used vary vast verb vest view vine visa vote wait wake wall
        warm warn wash wave weak wear weed week well west whom wide wife wild wind wine wing
        wipe wire wise wish wolf wood wool wore wrap yard yarn yeah yell zero zone
        """
    )).distinct()

    /** What's sent, and what to say for it. */
    val ON_AIR = linkedMapOf(
        "cq" to "C Q, calling anyone",
        "de" to "D E, this is",
        "k" to "K, go ahead",
        "r" to "R, received",
        "tu" to "T U, thank you",
        "tnx" to "T N X, thanks",
        "73" to "seventy three, best regards",
        "599" to "five nine nine",
        "5nn" to "five N N, meaning five nine nine",
        "559" to "five five nine",
        "579" to "five seven nine",
        "339" to "three three nine",
        "ur" to "U R, your",
        "rst" to "R S T, signal report",
        "es" to "E S, and",
        "fb" to "F B, fine business",
        "om" to "O M, old man",
        "yl" to "Y L, young lady",
        "hw" to "H W, how copy",
        "cpy" to "C P Y, copy",
        "agn" to "A G N, again",
        "pse" to "P S E, please",
        "bk" to "B K, back to you",
        "gm" to "G M, good morning",
        "ga" to "G A, good afternoon, or Georgia",
        "ge" to "G E, good evening",
        "name" to "name",
        "op" to "O P, operator",
        "qth" to "Q T H, location",
        "qrz" to "Q R Z, who is calling",
        "qsl" to "Q S L, confirmed",
        "qso" to "Q S O, contact",
        "qrm" to "Q R M, interference",
        "qrn" to "Q R N, static",
        "qsb" to "Q S B, fading",
        "qrp" to "Q R P, low power",
        "qrs" to "Q R S, send slower",
        "qsy" to "Q S Y, change frequency",
        "qrl?" to "Q R L, is this frequency in use",
        "?" to "question mark, say again",
        "test" to "test, contest",
        "pota" to "pota, parks on the air",
        "sota" to "sota, summits on the air",
        "p2p" to "P two P, park to park",
        "/p" to "slash P, portable",
        "rig" to "rig",
        "ant" to "A N T, antenna",
        "wx" to "W X, weather",
        "pwr" to "P W R, power",
        "hr" to "H R, here",
        "abt" to "A B T, about",
        "cul" to "C U L, see you later",
        "gl" to "G L, good luck",
        "bob" to "Bob", "jim" to "Jim", "john" to "John", "mike" to "Mike", "dave" to "Dave",
        "tom" to "Tom", "bill" to "Bill", "steve" to "Steve", "ann" to "Ann", "sue" to "Sue",
        "ma" to "M A, Massachusetts", "me" to "M E, Maine", "ct" to "C T, Connecticut",
        "ny" to "N Y, New York", "nj" to "N J, New Jersey", "pa" to "P A, Pennsylvania",
        "va" to "V A, Virginia", "nc" to "N C, North Carolina",
        "fl" to "F L, Florida", "tn" to "T N, Tennessee", "oh" to "O H, Ohio",
        "mi" to "M I, Michigan", "il" to "I L, Illinois", "wi" to "W I, Wisconsin",
        "mn" to "M N, Minnesota", "tx" to "T X, Texas", "co" to "C O, Colorado",
        "az" to "A Z, Arizona", "ut" to "U T, Utah", "ca" to "C A, California",
        "or" to "O R, Oregon", "wa" to "W A, Washington",
    )

    val PHRASES = """
        in the morning
        how are you
        at the end
        on the way home
        a cup of tea
        one more time
        out of the box
        up the hill
        by the river
        see you later
        good to hear
        all day long
        over and over
        what is the time
        i will be there
        it was a good run
        down the road
        next to the house
        back in an hour
        this is the one
        going for a walk
        rain all day here
        sun is out now
        we had a good time
        the dog is asleep
        just in time
        a very quick lunch
        five more minutes
        not too bad
        time to go
        thanks for the call
        name is tom
        my name is ann
        ur rst 599
        ur 5nn 5nn
        tnx for call
        tu es 73
        cq cq cq de
        cq pota de
        cq sota de
        hw cpy?
        pse agn
        ur name?
        qth is maine
        qth is ohio
        rig is qrp
        pwr is 5 watts
        ant is a dipole
        ant is a long wire
        wx is sunny
        wx hr is cold
        wx is rain
        gm es tnx
        fb om 73
        qrz de
        gl es 73
        cul 73
        good luck in the test
        solid copy here
        first time in the park
    """.trimIndent().lines()
}
