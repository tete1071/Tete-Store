package com.example.data.radio

data class RadioStation(
    val id: String,
    val name: String,
    val category: String,
    val country: String,
    val genre: String,
    val streamUrl: String,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false,
    val countryCode: String = "",
    val bitrateKbps: Int = 0,
    val codec: String = ""
)

fun countryFlagFor(country: String): String {
    return when (country.trim().lowercase()) {
        "türkiye", "turkiye", "turkey", "tr" -> "🇹🇷"
        "ingiltere", "birleşik krallık", "birlesik krallik", "uk", "united kingdom", "gb" -> "🇬🇧"
        "almanya", "germany", "de" -> "🇩🇪"
        "fransa", "france", "fr" -> "🇫🇷"
        "abd", "amerika", "amerika birleşik devletleri", "usa", "united states", "united states of america", "the united states of america", "us" -> "🇺🇸"
        "italya", "italy", "it" -> "🇮🇹"
        "ispanya", "spain", "es" -> "🇪🇸"
        "hollanda", "netherlands", "the netherlands", "nl" -> "🇳🇱"
        "isviçre", "isvicre", "switzerland", "ch" -> "🇨🇭"
        "avusturya", "austria", "at" -> "🇦🇹"
        "isveç", "isvec", "sweden", "se" -> "🇸🇪"
        "japonya", "japan", "jp" -> "🇯🇵"
        "kanada", "canada", "ca" -> "🇨🇦"
        "norveç", "norvec", "norway", "no" -> "🇳🇴"
        "danimarka", "denmark", "dk" -> "🇩🇰"
        "belçika", "belcika", "belgium", "be" -> "🇧🇪"
        "portekiz", "portugal", "pt" -> "🇵🇹"
        "yunanistan", "greece", "gr" -> "🇬🇷"
        "polonya", "poland", "pl" -> "🇵🇱"
        "azerbaycan", "azerbaijan", "az" -> "🇦🇿"
        "rusya", "russia", "russian federation", "ru" -> "🇷🇺"
        "brezilya", "brazil", "br" -> "🇧🇷"
        "arjantin", "argentina", "ar" -> "🇦🇷"
        "meksika", "mexico", "mx" -> "🇲🇽"
        "avustralya", "australia", "au" -> "🇦🇺"
        "güney kore", "guney kore", "south korea", "kr" -> "🇰🇷"
        "mısır", "misir", "egypt", "eg" -> "🇪🇬"
        "özel", "ozel", "m3u liste" -> "📻"
        else -> "🌍"
    }
}

fun countryNameToIsoFallback(country: String): String {
    return when (country.trim().lowercase()) {
        "türkiye", "turkiye", "turkey" -> "TR"
        "ingiltere", "birleşik krallık", "uk", "united kingdom" -> "GB"
        "almanya", "germany" -> "DE"
        "fransa", "france" -> "FR"
        "abd", "amerika", "usa", "united states" -> "US"
        "italya", "italy" -> "IT"
        "ispanya", "spain" -> "ES"
        "hollanda", "netherlands" -> "NL"
        "isviçre", "isvicre", "switzerland" -> "CH"
        "avusturya", "austria" -> "AT"
        "isveç", "isvec", "sweden" -> "SE"
        "japonya", "japan" -> "JP"
        "kanada", "canada" -> "CA"
        "norveç", "norvec", "norway" -> "NO"
        "danimarka", "denmark" -> "DK"
        "belçika", "belcika", "belgium" -> "BE"
        "portekiz", "portugal" -> "PT"
        "yunanistan", "greece" -> "GR"
        "polonya", "poland" -> "PL"
        "azerbaycan", "azerbaijan" -> "AZ"
        "rusya", "russia" -> "RU"
        "brezilya", "brazil" -> "BR"
        "arjantin", "argentina" -> "AR"
        "meksika", "mexico" -> "MX"
        "avustralya", "australia" -> "AU"
        "güney kore", "guney kore", "south korea" -> "KR"
        "mısır", "misir", "egypt" -> "EG"
        else -> ""
    }
}

val RadioStation.countryFlag: String
    get() = if (countryCode.length == 2) isoCodeToFlag(countryCode) else countryFlagFor(country)

val RadioStation.countryWithFlag: String
    get() = "$countryFlag $country".trim()

val RadioStation.qualityBadge: String
    get() = listOfNotNull(
        bitrateKbps.takeIf { it > 0 }?.let { "$it kbps" },
        codec.takeIf { it.isNotBlank() }
    ).joinToString(" • ")
