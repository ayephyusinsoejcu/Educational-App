package au.edu.jcu.assessment.studyflow.domain.logic

/**
 * Open Trivia DB returns text with HTML character codes by default
 * (e.g. `&quot;`, `&#039;`, `&eacute;`). The API documentation lists this as the
 * "Default Encoding (HTML Codes)". This decoder is plain Kotlin (no android.text.Html),
 * so it can be unit-tested on the JVM.
 */
object HtmlEntityDecoder {
    private val entityPattern = Regex("&(#[xX][0-9A-Fa-f]+|#[0-9]+|[A-Za-z][A-Za-z0-9]*);")

    private val named: Map<String, String> = mapOf(
        "quot" to "\"", "amp" to "&", "lt" to "<", "gt" to ">", "apos" to "'", "nbsp" to " ",
        "ldquo" to "\u201C", "rdquo" to "\u201D", "lsquo" to "\u2018", "rsquo" to "\u2019",
        "hellip" to "\u2026", "ndash" to "\u2013", "mdash" to "\u2014",
        "eacute" to "é", "Eacute" to "É", "egrave" to "è", "ecirc" to "ê", "euml" to "ë",
        "aacute" to "á", "agrave" to "à", "acirc" to "â", "auml" to "ä", "aring" to "å", "atilde" to "ã",
        "iacute" to "í", "icirc" to "î", "oacute" to "ó", "ocirc" to "ô", "ouml" to "ö", "oslash" to "ø",
        "uacute" to "ú", "ucirc" to "û", "uuml" to "ü", "Uuml" to "Ü", "Ouml" to "Ö", "Auml" to "Ä",
        "ntilde" to "ñ", "Ntilde" to "Ñ", "ccedil" to "ç", "szlig" to "ß",
        "deg" to "°", "micro" to "µ", "times" to "×", "divide" to "÷", "plusmn" to "±",
        "pi" to "π", "Pi" to "Π", "sigma" to "σ", "Sigma" to "Σ", "alpha" to "α", "beta" to "β",
        "gamma" to "γ", "delta" to "δ", "Delta" to "Δ", "theta" to "θ", "lambda" to "λ", "mu" to "μ",
        "omega" to "ω", "Omega" to "Ω", "infin" to "∞", "sum" to "∑", "radic" to "√",
        "le" to "≤", "ge" to "≥", "ne" to "≠", "prime" to "′", "Prime" to "″",
        "rarr" to "→", "larr" to "←", "trade" to "™", "copy" to "©", "reg" to "®",
        "euro" to "€", "pound" to "£", "sect" to "§", "sup2" to "²", "sup3" to "³", "frac12" to "½"
    )

    fun decode(input: String): String =
        entityPattern.replace(input) { match ->
            val body = match.groupValues[1]
            when {
                body.startsWith("#x") || body.startsWith("#X") ->
                    codePointToString(body.substring(2).toIntOrNull(16)) ?: match.value
                body.startsWith("#") ->
                    codePointToString(body.substring(1).toIntOrNull()) ?: match.value
                else -> named[body] ?: match.value // unknown entity: leave untouched
            }
        }.trim()

    private fun codePointToString(codePoint: Int?): String? =
        if (codePoint != null && Character.isValidCodePoint(codePoint)) String(Character.toChars(codePoint)) else null
}
