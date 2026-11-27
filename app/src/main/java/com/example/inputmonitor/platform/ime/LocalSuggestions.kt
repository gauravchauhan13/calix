package com.example.inputmonitor.platform.ime

/** Small offline fallback when the device has no enabled spell checker. */
internal object LocalSuggestions {
    private val words = ("the be to of and a in that have I it for not on with he as you do at this but his by from " +
        "they we say her she or an will my one all would there their what so up out if about who get which go me " +
        "when make can like time no just him know take people into year your good some could them see other than " +
        "then now look only come its over think also back after use two how our work first well way even new want " +
        "because any these give day most us hello help here happy home hope how are thanks thank tomorrow today " +
        "please sorry welcome morning evening night yes okay love really right great going getting meeting message " +
        "friend family phone keyboard suggestion autocorrect emoji beautiful wonderful where why before again " +
        "about above across actually almost alone along already always among another answer around ask away " +
        "become began begin behind believe best better between both bring build call came change check child " +
        "city clean clear close cold color come company complete could country course cover create dark data " +
        "decide deep different dinner does done down dream drive early earth east easy eat end enough every " +
        "example eye face fact fall far fast feel few find fine finish fire food form found four free full " +
        "game gave general girl give glass goes gone great green ground group grow hand happen hard head hear " +
        "heart heavy high hold hour house however human idea important include inside interest keep kind knew " +
        "known land large last late later laugh learn leave left less letter life light line list listen little " +
        "live long love made main make many matter maybe mean might mind minute miss moment money month more " +
        "most mother move much must name near need never next nice night north nothing notice number often " +
        "open order other outside own page paper part pass past person picture place plan play point possible " +
        "power present problem program provide public question quick quite rain read ready real reason remember " +
        "report result return right river road room round rule run said same school sea second seem send sense " +
        "serve set several shall short should show side since six size sleep small smile snow some someone " +
        "something sometimes soon sound south space speak special stand start state stay step still stop story " +
        "street strong study such summer sun sure system table take talk teach tell ten test than thank that " +
        "their them then there these they thing think third this those though thought three through time today " +
        "together told tomorrow tonight too took top toward town tree true try turn under understand until upon " +
        "used very voice wait walk want warm watch water way week well went were what when where whether which " +
        "while white whole whom whose why wide will wind window wish with within without woman women word work " +
        "world would write wrong wrote year yellow yes yesterday yet young your").split(" ").distinct()

    private val wordSet = words.map { it.lowercase() }.toHashSet()

    private val typos = mapOf("teh" to "the", "adn" to "and", "thier" to "their", "recieve" to "receive",
        "becuase" to "because", "wiht" to "with", "helo" to "hello", "tommorow" to "tomorrow",
        "definately" to "definitely", "dont" to "don't", "cant" to "can't", "im" to "I'm",
        "seperate" to "separate", "occured" to "occurred", "untill" to "until", "alot" to "a lot",
        "acheive" to "achieve", "beleive" to "believe", "freind" to "friend", "goverment" to "government",
        "happend" to "happened", "knowlege" to "knowledge", "neccessary" to "necessary", "publically" to "publicly",
        "truely" to "truly", "wierd" to "weird", "writting" to "writing", "woudl" to "would", "shoudl" to "should",
        "coudl" to "could", "taht" to "that", "waht" to "what", "jsut" to "just", "knwo" to "know")

    fun correction(word: String): String? {
        val lower = word.lowercase()
        typos[lower]?.let { return matchCase(word, it) }
        if (word.length < 4 || lower in wordSet) return null
        val fuzzy = words.firstOrNull { candidate ->
            candidate.length >= 4 && editDistanceAtMostOne(lower, candidate.lowercase())
        } ?: return null
        return matchCase(word, fuzzy)
    }

    fun suggest(word: String): List<String> {
        if (word.length < 2) return emptyList()
        return (listOfNotNull(correction(word)) + words.filter {
            it.startsWith(word, ignoreCase = true) && !it.equals(word, ignoreCase = true)
        }.map { matchCase(word, it) }).distinct().take(3)
    }

    private fun editDistanceAtMostOne(a: String, b: String): Boolean {
        val lenDiff = kotlin.math.abs(a.length - b.length)
        if (lenDiff > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                when {
                    a.length > b.length -> i++
                    a.length < b.length -> j++
                    else -> {
                        // Also allow adjacent transposition (e.g., "frmo" -> "from")
                        if (i + 1 < a.length && j + 1 < b.length && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                            i += 2
                            j += 2
                        } else {
                            i++
                            j++
                        }
                    }
                }
            }
        }
        if (i < a.length || j < b.length) edits++
        return edits <= 1
    }
    private fun matchCase(word: String, value: String): String = when {
        word.all { it.isUpperCase() } -> value.uppercase()
        word.firstOrNull()?.isUpperCase() == true -> value.replaceFirstChar { it.uppercase() }
        else -> value
    }
}
