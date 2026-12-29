package com.example.data.model

import com.example.ui.i18n.AppLanguage

data class GeoCountry(
    val code: String,
    val nameSo: String,
    val nameEn: String,
    val phonePrefix: String = "+252"
) {
    fun displayName(language: AppLanguage) = if (language == AppLanguage.SOMALI) nameSo else nameEn
}

data class GeoRegion(
    val id: String,
    val countryCode: String,
    val nameSo: String,
    val nameEn: String
) {
    fun displayName(language: AppLanguage) = if (language == AppLanguage.SOMALI) nameSo else nameEn
}

data class GeoCity(
    val id: String,
    val regionId: String,
    val nameSo: String,
    val nameEn: String
) {
    fun displayName(language: AppLanguage) = if (language == AppLanguage.SOMALI) nameSo else nameEn
}

data class GeoDistrict(
    val id: String,
    val cityId: String,
    val nameSo: String,
    val nameEn: String
) {
    fun displayName(language: AppLanguage) = if (language == AppLanguage.SOMALI) nameSo else nameEn
}

object BloodGroups {
    val all = listOf("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+")

    fun compatibleDonorsFor(recipient: String): List<String> = when (recipient) {
        "O-" -> listOf("O-")
        "O+" -> listOf("O-", "O+")
        "A-" -> listOf("O-", "A-")
        "A+" -> listOf("O-", "O+", "A-", "A+")
        "B-" -> listOf("O-", "B-")
        "B+" -> listOf("O-", "O+", "B-", "B+")
        "AB-" -> listOf("O-", "A-", "B-", "AB-")
        "AB+" -> all
        else -> emptyList()
    }
}

object LocationCatalog {
    val countries = listOf(
        GeoCountry("SO", "Soomaaliya", "Somalia"),
        GeoCountry("SL", "Somaliland", "Somaliland"),
    )

    val regions = listOf(
        // Somalia
        GeoRegion("benadir", "SO", "Banaadir", "Banadir"),
        GeoRegion("bay", "SO", "Baay", "Bay"),
        GeoRegion("lower_shabelle", "SO", "Shabeellaha Hoose", "Lower Shabelle"),
        GeoRegion("middle_shabelle", "SO", "Shabeellaha Dhexe", "Middle Shabelle"),
        GeoRegion("lower_juba", "SO", "Jubbada Hoose", "Lower Juba"),
        GeoRegion("gedo", "SO", "Gedo", "Gedo"),
        GeoRegion("hiran", "SO", "Hiiraan", "Hiran"),
        GeoRegion("galguduud", "SO", "Galguduud", "Galguduud"),
        GeoRegion("mudug", "SO", "Mudug", "Mudug"),
        GeoRegion("nugaal", "SO", "Nugaal", "Nugaal"),
        GeoRegion("bari", "SO", "Bari", "Bari"),
        // Somaliland
        GeoRegion("maroodi_jeeh", "SL", "Maroodi Jeex", "Maroodi Jeeh"),
        GeoRegion("togdheer", "SL", "Togdheer", "Togdheer"),
        GeoRegion("awdal", "SL", "Awdal", "Awdal"),
        GeoRegion("sahil", "SL", "Saaxil", "Sahil"),
        GeoRegion("sanaag", "SL", "Sanaag", "Sanaag"),
        GeoRegion("sool", "SL", "Sool", "Sool"),
    )

    val cities = listOf(
        GeoCity("mogadishu", "benadir", "Muqdisho", "Mogadishu"),
        GeoCity("baidoa", "bay", "Baydhabo", "Baidoa"),
        GeoCity("merca", "lower_shabelle", "Marka", "Merca"),
        GeoCity("afgooye", "lower_shabelle", "Afgooye", "Afgooye"),
        GeoCity("jowhar", "middle_shabelle", "Jowhar", "Jowhar"),
        GeoCity("kismayo", "lower_juba", "Kismaayo", "Kismayo"),
        GeoCity("garbaharey", "gedo", "Garbahaarrey", "Garbaharey"),
        GeoCity("beledweyne", "hiran", "Beledweyne", "Beledweyne"),
        GeoCity("dhusamareb", "galguduud", "Dhuusamareeb", "Dhusamareb"),
        GeoCity("galkayo", "mudug", "Gaalkacyo", "Galkayo"),
        GeoCity("garowe", "nugaal", "Garoowe", "Garowe"),
        GeoCity("bosaso", "bari", "Boosaaso", "Bosaso"),
        GeoCity("hargeisa", "maroodi_jeeh", "Hargeysa", "Hargeisa"),
        GeoCity("burao", "togdheer", "Burco", "Burao"),
        GeoCity("borama", "awdal", "Boorama", "Borama"),
        GeoCity("berbera", "sahil", "Berbera", "Berbera"),
        GeoCity("erigavo", "sanaag", "Ceerigaabo", "Erigavo"),
        GeoCity("las_anod", "sool", "Laascaanood", "Las Anod"),
    )

    val districts = listOf(
        // Mogadishu
        GeoDistrict("hodan", "mogadishu", "Hodan", "Hodan"),
        GeoDistrict("wadajir", "mogadishu", "Wadajir", "Wadajir"),
        GeoDistrict("yaqshid", "mogadishu", "Yaaqshiid", "Yaqshid"),
        GeoDistrict("abdi_aziz", "mogadishu", "Cabdicasiis", "Abdiaziz"),
        GeoDistrict("hamar_weyne", "mogadishu", "Xamar Weyne", "Hamar Weyne"),
        GeoDistrict("waberi", "mogadishu", "Waaberi", "Waberi"),
        GeoDistrict("karaan", "mogadishu", "Kaaraan", "Karaan"),
        GeoDistrict("daynile", "mogadishu", "Dayniile", "Daynile"),
        GeoDistrict("heliwa", "mogadishu", "Hiliwaa", "Heliwa"),
        // Hargeisa
        GeoDistrict("26_june", "hargeisa", "26 June", "26 June"),
        GeoDistrict("ibrahim_koodbuur", "hargeisa", "Ibraahim Koodbuur", "Ibrahim Koodbuur"),
        GeoDistrict("gacan_libah", "hargeisa", "Gacan Libaax", "Gacan Libaax"),
        GeoDistrict("mohamoud_haybe", "hargeisa", "Maxamuud Haybe", "Mohamoud Haybe"),
        GeoDistrict("ahmed_dhagah", "hargeisa", "Axmed Dhagax", "Ahmed Dhagah"),
        GeoDistrict("koodbuur_macalin", "hargeisa", "Macalin Haaruun", "Maalin Harun"),
        // Burao
        GeoDistrict("burao_central", "burao", "Bartamaha Burco", "Burao Central"),
        GeoDistrict("burao_west", "burao", "Galbeedka Burco", "Burao West"),
        // Borama
        GeoDistrict("borama_central", "borama", "Bartamaha Boorama", "Borama Central"),
        // Garowe
        GeoDistrict("garowe_central", "garowe", "Bartamaha Garoowe", "Garowe Central"),
        GeoDistrict("wadajir_garowe", "garowe", "Wadajir", "Wadajir"),
        // Bosaso
        GeoDistrict("bosaso_central", "bosaso", "Bartamaha Boosaaso", "Bosaso Central"),
        // Kismayo
        GeoDistrict("calanley", "kismayo", "Calanley", "Calanley"),
        GeoDistrict("farjano", "kismayo", "Farjano", "Farjano"),
        // Baidoa
        GeoDistrict("ishaa", "baidoa", "Isha", "Isha"),
        GeoDistrict("berdaale", "baidoa", "Berdaale", "Berdale"),
        // Galkayo
        GeoDistrict("galkayo_north", "galkayo", "Waqooyiga Gaalkacyo", "North Galkayo"),
        GeoDistrict("galkayo_south", "galkayo", "Koonfurta Gaalkacyo", "South Galkayo"),
    )

    fun countryName(code: String, language: AppLanguage): String =
        countries.firstOrNull { it.code == code }?.displayName(language) ?: code

    fun regionName(id: String, language: AppLanguage): String =
        regions.firstOrNull { it.id == id }?.displayName(language) ?: id

    fun cityName(id: String, language: AppLanguage): String =
        cities.firstOrNull { it.id == id }?.displayName(language) ?: id

    fun districtName(id: String?, language: AppLanguage): String =
        if (id.isNullOrBlank()) "" else districts.firstOrNull { it.id == id }?.displayName(language) ?: id

    fun regionsFor(countryCode: String): List<GeoRegion> =
        if (countryCode.isBlank()) regions else regions.filter { it.countryCode == countryCode }

    fun citiesFor(regionId: String): List<GeoCity> =
        if (regionId.isBlank()) cities else cities.filter { it.regionId == regionId }

    fun districtsFor(cityId: String): List<GeoDistrict> =
        if (cityId.isBlank()) emptyList() else districts.filter { it.cityId == cityId }

    fun formatLocation(cityId: String, regionId: String, countryCode: String, districtId: String?, language: AppLanguage): String {
        val parts = listOfNotNull(
            districtId?.takeIf { it.isNotBlank() }?.let { districtName(it, language) },
            cityId.takeIf { it.isNotBlank() }?.let { cityName(it, language) },
            regionId.takeIf { it.isNotBlank() }?.let { regionName(it, language) },
            countryCode.takeIf { it.isNotBlank() }?.let { countryName(it, language) },
        )
        return parts.joinToString(", ")
    }

    fun maskPhone(phone: String): String {
        val clean = phone.trim()
        if (clean.length <= 4) return "****"
        val prefix = clean.take(4)
        val suffix = clean.takeLast(2)
        return "$prefix *** *$suffix"
    }
}
