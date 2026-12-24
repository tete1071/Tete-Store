package com.example.data.radio

data class RadioStation(
    val id: String,
    val name: String,
    val category: String,
    val country: String,
    val genre: String,
    val streamUrl: String,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false
)

fun countryFlagFor(country: String): String {
    return when (country.trim().lowercase()) {
        "türkiye", "turkiye", "turkey", "tr" -> "🇹🇷"
        "ingiltere", "birleşik krallık", "birlesik krallik", "uk", "united kingdom", "gb" -> "🇬🇧"
        "almanya", "germany", "de" -> "🇩🇪"
        "fransa", "france", "fr" -> "🇫🇷"
        "abd", "amerika", "usa", "united states", "us" -> "🇺🇸"
        "italya", "İtalya".lowercase(), "italy", "it" -> "🇮🇹"
        "ispanya", "İspanya".lowercase(), "spain", "es" -> "🇪🇸"
        "hollanda", "netherlands", "nl" -> "🇳🇱"
        "isviçre", "İsviçre".lowercase(), "isvicre", "switzerland", "ch" -> "🇨🇭"
        "avusturya", "austria", "at" -> "🇦🇹"
        "isveç", "İsveç".lowercase(), "isvec", "sweden", "se" -> "🇸🇪"
        "japonya", "japan", "jp" -> "🇯🇵"
        "kanada", "canada", "ca" -> "🇨🇦"
        "norveç", "norvec", "norway", "no" -> "🇳🇴"
        "danimarka", "denmark", "dk" -> "🇩🇰"
        "belçika", "belcika", "belgium", "be" -> "🇧🇪"
        "portekiz", "portugal", "pt" -> "🇵🇹"
        "yunanistan", "greece", "gr" -> "🇬🇷"
        "polonya", "poland", "pl" -> "🇵🇱"
        "azerbaycan", "azerbaijan", "az" -> "🇦🇿"
        "rusya", "russia", "ru" -> "🇷🇺"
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

val RadioStation.countryFlag: String
    get() = countryFlagFor(country)

val RadioStation.countryWithFlag: String
    get() = "$countryFlag $country".trim()

