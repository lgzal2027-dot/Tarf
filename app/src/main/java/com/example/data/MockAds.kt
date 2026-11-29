package com.example.data

data class CountryOption(
  val name: String,
  val flag: String,
  val dialCode: String,
)

val arabCountries =
  listOf(
    CountryOption("السعودية", "🇸🇦", "+966"),
    CountryOption("اليمن", "🇾🇪", "+967"),
    CountryOption("الإمارات", "🇦🇪", "+971"),
    CountryOption("مصر", "🇪🇬", "+20"),
    CountryOption("الكويت", "🇰🇼", "+965"),
    CountryOption("قطر", "🇶🇦", "+974"),
    CountryOption("البحرين", "🇧🇭", "+973"),
    CountryOption("عُمان", "🇴🇲", "+968"),
    CountryOption("الأردن", "🇯🇴", "+962"),
    CountryOption("العراق", "🇮🇶", "+964"),
    CountryOption("سوريا", "🇸🇾", "+963"),
    CountryOption("لبنان", "🇱🇧", "+961"),
    CountryOption("فلسطين", "🇵🇸", "+970"),
    CountryOption("المغرب", "🇲🇦", "+212"),
    CountryOption("الجزائر", "🇩🇿", "+213"),
    CountryOption("تونس", "🇹🇳", "+216"),
    CountryOption("ليبيا", "🇱🇾", "+218"),
    CountryOption("السودان", "🇸🇩", "+249"),
    CountryOption("موريتانيا", "🇲🇷", "+222"),
    CountryOption("الصومال", "🇸🇴", "+252"),
    CountryOption("جيبوتي", "🇩🇯", "+253"),
    CountryOption("جزر القمر", "🇰🇲", "+269"),
  )
