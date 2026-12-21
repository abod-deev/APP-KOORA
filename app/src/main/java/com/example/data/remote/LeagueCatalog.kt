package com.example.data.remote

import java.util.concurrent.ConcurrentHashMap

data class LeagueConfig(
  val slug: String,
  val arabicName: String,
  val priority: Int,
  val espnId: String? = null,
)

object LeagueCatalog {
  val trackedLeagues: List<LeagueConfig> = listOf(
    LeagueConfig("fifa.world", "كأس العالم", 0, "4"),
    LeagueConfig("uefa.champions", "دوري أبطال أوروبا", 1, "2"),
    LeagueConfig("eng.1", "الدوري الإنجليزي الممتاز", 2, "23"),
    LeagueConfig("esp.1", "الدوري الإسباني", 3, "15"),
    LeagueConfig("ksa.1", "دوري روشن السعودي", 4, "2488"),
    LeagueConfig("ita.1", "الدوري الإيطالي", 5, "12"),
    LeagueConfig("ger.1", "الدوري الألماني", 6, "10"),
    LeagueConfig("fra.1", "الدوري الفرنسي", 7, "9"),
    LeagueConfig("uefa.europa", "الدوري الأوروبي", 8, "2310"),
    LeagueConfig("uefa.europa.conf", "دوري المؤتمر الأوروبي", 9, "20296"),
    LeagueConfig("afc.champions", "دوري أبطال آسيا للنخبة", 10, "2318"),
    LeagueConfig("caf.champions", "دوري أبطال أفريقيا", 11),
    LeagueConfig("eng.fa", "كأس الاتحاد الإنجليزي", 13, "40"),
    LeagueConfig("esp.copa_del_rey", "كأس ملك إسبانيا", 14, "80"),
    LeagueConfig("por.1", "الدوري البرتغالي", 15, "14"),
    LeagueConfig("ned.1", "الدوري الهولندي", 16, "11"),
    LeagueConfig("tur.1", "الدوري التركي الممتاز", 17, "18"),
    LeagueConfig("usa.1", "الدوري الأمريكي", 18, "19"),
    LeagueConfig("bra.1", "الدوري البرازيلي", 19, "85"),
  )

  val topPresetSlugs: Set<String> = setOf(
    "fifa.world",
    "uefa.champions",
    "eng.1",
    "esp.1",
    "ksa.1",
    "ita.1",
    "ger.1",
    "fra.1",
  )

  private val stageSlugs: Set<String> = setOf(
    "league-phase",
    "league-stage",
    "knockout-phase",
    "knockout-stage",
    "knockout-round",
    "knockout-round-playoffs",
    "regular-season",
    "group-stage",
    "group-phase",
    "group-play",
    "playoffs",
    "playoff",
    "playoff-round",
    "play-in",
    "qualifying",
    "qualifiers",
    "qualification",
    "preliminary-round",
    "first-round",
    "second-round",
    "third-round",
    "fourth-round",
    "fifth-round",
    "round-of-16",
    "round-of-32",
    "quarterfinals",
    "quarter-finals",
    "semifinals",
    "semi-finals",
    "final",
    "relegation-playoffs",
    "relegation-round",
    "championship-round",
    "apertura",
    "clausura",
  )

  private val leagueArabicBySlug: Map<String, LeagueConfig> =
    trackedLeagues.associateBy { it.slug } + mapOf(
      "eng.2" to LeagueConfig("eng.2", "دوري البطولة الإنجليزية", 21, "24"),
      "eng.3" to LeagueConfig("eng.3", "دوري الدرجة الأولى الإنجليزي", 36, "25"),
      "eng.4" to LeagueConfig("eng.4", "دوري الدرجة الثانية الإنجليزي", 37, "26"),
      "eng.league_cup" to LeagueConfig("eng.league_cup", "كأس رابطة المحترفين الإنجليزية", 22, "41"),
      "eng.charity" to LeagueConfig("eng.charity", "الدرع الخيرية الإنجليزية", 22, "43"),
      "esp.2" to LeagueConfig("esp.2", "دوري الدرجة الثانية الإسباني", 36, "16"),
      "esp.super_cup" to LeagueConfig("esp.super_cup", "كأس السوبر الإسباني", 22, "8102"),
      "ita.2" to LeagueConfig("ita.2", "دوري الدرجة الثانية الإيطالي", 36, "13"),
      "ita.super_cup" to LeagueConfig("ita.super_cup", "كأس السوبر الإيطالي", 23, "2314"),
      "ger.2" to LeagueConfig("ger.2", "دوري الدرجة الثانية الألماني", 36, "2059"),
      "ger.super_cup" to LeagueConfig("ger.super_cup", "كأس السوبر الألماني", 24, "2313"),
      "fra.2" to LeagueConfig("fra.2", "دوري الدرجة الثانية الفرنسي", 36, "183"),
      "fra.trophee_des_champions" to LeagueConfig("fra.trophee_des_champions", "كأس الأبطال الفرنسي", 25, "2315"),
      "ned.2" to LeagueConfig("ned.2", "دوري الدرجة الثانية الهولندي", 38, "3933"),
      "esp.w.1" to LeagueConfig("esp.w.1", "الدوري الإسباني للسيدات", 39, "20956"),
      "uefa.wchampions" to LeagueConfig("uefa.wchampions", "دوري أبطال أوروبا للسيدات", 26, "2307"),
      "uefa.champions_qual" to LeagueConfig("uefa.champions_qual", "تصفيات دوري أبطال أوروبا", 20, "2304"),
      "uefa.super_cup" to LeagueConfig("uefa.super_cup", "كأس السوبر الأوروبي", 22, "2306"),
      "fifa.cwc" to LeagueConfig("fifa.cwc", "كأس العالم للأندية", 22, "350"),
      "fifa.intercontinental" to LeagueConfig("fifa.intercontinental", "كأس القارات للأندية", 22),
      "ksa.kings.cup" to LeagueConfig("ksa.kings.cup", "كأس خادم الحرمين الشريفين", 15, "22357"),
      "ksa.super_cup" to LeagueConfig("ksa.super_cup", "كأس السوبر السعودي", 22),
      "afc.champions.two" to LeagueConfig("afc.champions.two", "دوري أبطال آسيا الثاني", 24, "2466"),
      "afc.cup" to LeagueConfig("afc.cup", "كأس آسيا", 29),
      "caf.confed" to LeagueConfig("caf.confed", "كأس الكونفدرالية الأفريقية", 25),
      "caf.nations" to LeagueConfig("caf.nations", "كأس أمم أفريقيا", 28),
      "ita.coppa_italia" to LeagueConfig("ita.coppa_italia", "كأس إيطاليا", 23, "2192"),
      "ger.dfb_pokal" to LeagueConfig("ger.dfb_pokal", "كأس ألمانيا", 24, "2061"),
      "fra.coupe_de_france" to LeagueConfig("fra.coupe_de_france", "كأس فرنسا", 25, "182"),
      "uefa.nations" to LeagueConfig("uefa.nations", "دوري الأمم الأوروبية", 26, "22501"),
      "uefa.euro" to LeagueConfig("uefa.euro", "كأس أمم أوروبا", 27, "60"),
      "uefa.euroq" to LeagueConfig("uefa.euroq", "تصفيات كأس أمم أوروبا", 27),
      "conmebol.america" to LeagueConfig("conmebol.america", "كوبا أمريكا", 30),
      "conmebol.libertadores" to LeagueConfig("conmebol.libertadores", "كأس ليبرتادوريس", 31, "73"),
      "conmebol.sudamericana" to LeagueConfig("conmebol.sudamericana", "كوبا سود أمريكانا", 32),
      "concacaf.champions" to LeagueConfig("concacaf.champions", "كأس أبطال الكونكاكاف", 30, "75"),
      "concacaf.gold" to LeagueConfig("concacaf.gold", "الكأس الذهبية للكونكاكاف", 31),
      "concacaf.nations" to LeagueConfig("concacaf.nations", "دوري أمم الكونكاكاف", 32),
      "sco.1" to LeagueConfig("sco.1", "الدوري الإسكتلندي الممتاز", 32, "45"),
      "bel.1" to LeagueConfig("bel.1", "الدوري البلجيكي الممتاز", 33, "63"),
      "mex.1" to LeagueConfig("mex.1", "الدوري المكسيكي", 34, "22"),
      "arg.1" to LeagueConfig("arg.1", "الدوري الأرجنتيني", 35, "1"),
      "egy.1" to LeagueConfig("egy.1", "الدوري المصري الممتاز", 12),
      "mar.1" to LeagueConfig("mar.1", "الدوري المغربي", 12),
      "tun.1" to LeagueConfig("tun.1", "الدوري التونسي", 12),
      "alg.1" to LeagueConfig("alg.1", "الدوري الجزائري", 12),
      "qat.1" to LeagueConfig("qat.1", "دوري نجوم قطر", 12),
      "uae.1" to LeagueConfig("uae.1", "دوري أدنوك الإماراتي", 12),
      "irq.1" to LeagueConfig("irq.1", "دوري نجوم العراق", 14),
      "jor.1" to LeagueConfig("jor.1", "الدوري الأردني للمحترفين", 14),
      "fifa.worldq" to LeagueConfig("fifa.worldq", "تصفيات كأس العالم", 10),
      "fifa.friendly" to LeagueConfig("fifa.friendly", "مباريات ودية دولية", 40, "5"),
      "club.friendly" to LeagueConfig("club.friendly", "مباريات ودية للأندية", 41, "19834"),
    )

  private val slugAliases: Map<String, String> = mapOf(
    "sau.1" to "ksa.1",
    "ksa.pro" to "ksa.1",
    "uefa.conference" to "uefa.europa.conf",
    "uefa.europa_conf" to "uefa.europa.conf",
    "uefa.champions-qual" to "uefa.champions_qual",
    "uefa.ucl" to "uefa.champions",
    "uefa.el" to "uefa.europa",
    "uefa.ecl" to "uefa.europa.conf",
    "uefa.super-cup" to "uefa.super_cup",
    "afc.champions_elite" to "afc.champions",
    "afc.champions.elite" to "afc.champions",
    "afc.champions.2" to "afc.champions.two",
    "afc.champions2" to "afc.champions.two",
    "afc.champions_two" to "afc.champions.two",
    "afc.cup_two" to "afc.champions.two",
    "caf.champions_league" to "caf.champions",
    "caf.confederation" to "caf.confed",
    "esp.copa-del-rey" to "esp.copa_del_rey",
    "esp.super-cup" to "esp.super_cup",
    "ita.coppa-italia" to "ita.coppa_italia",
    "ita.coppa" to "ita.coppa_italia",
    "ita.super-cup" to "ita.super_cup",
    "ger.dfb-pokal" to "ger.dfb_pokal",
    "ger.super-cup" to "ger.super_cup",
    "fra.coupe-de-france" to "fra.coupe_de_france",
    "fra.trophee-des-champions" to "fra.trophee_des_champions",
    "eng.league-cup" to "eng.league_cup",
    "eng.carabao" to "eng.league_cup",
    "eng.efl" to "eng.league_cup",
  )

  private val leaguesByEspnId: Map<String, LeagueConfig> =
    leagueArabicBySlug.values
      .mapNotNull { cfg -> cfg.espnId?.let { it to cfg } }
      .toMap()

  private val extraConfigByEspnId: Map<String, LeagueConfig> = buildMap {
    leagueArabicBySlug["eng.2"]?.let { put("3914", it) }
    leagueArabicBySlug["ita.2"]?.let { put("3931", it) }
    leagueArabicBySlug["afc.champions"]?.let { put("3902", it) }
    leagueArabicBySlug["afc.champions.two"]?.let { put("2466", it) }
    leagueArabicBySlug["uefa.champions"]?.let { put("775", it) }
  }

  private val alternateEspnIdsBySlug: Map<String, List<String>> = buildMap<String, MutableList<String>> {
    extraConfigByEspnId.forEach { (espnId, cfg) ->
      if (cfg.espnId != espnId) {
        getOrPut(cfg.slug) { mutableListOf() }.add(espnId)
      }
    }
  }

  private val learnedLogoUrlsBySlug = ConcurrentHashMap<String, List<String>>()

  private val arabicLeagueNameToSlug: Map<String, String> by lazy {
    buildMap {
      leagueArabicBySlug.forEach { (slug, cfg) ->
        put(normalizeArabicCompetitionKey(cfg.arabicName), slug)
      }
      put("كاس العالم", "fifa.world")
      put("دوري ابطال اوروبا", "uefa.champions")
      put("الدوري الانجليزي", "eng.1")
      put("الدوري الاسباني", "esp.1")
      put("دوري روشن السعودي", "ksa.1")
      put("الدوري السعودي", "ksa.1")
      put("الدوري الايطالي", "ita.1")
      put("الدوري الالماني", "ger.1")
      put("الدوري الفرنسي", "fra.1")
      put("الدوري الاوروبي", "uefa.europa")
      put("دوري المؤتمر الاوروبي", "uefa.europa.conf")
      put("دوري المؤتمر", "uefa.europa.conf")
      put("دوري ابطال اسيا للنخبه", "afc.champions")
      put("دوري ابطال اسيا", "afc.champions")
      put("دوري ابطال اسيا 2", "afc.champions.two")
      put("دوري ابطال اسيا الثاني", "afc.champions.two")
      put("دوري ابطال افريقيا", "caf.champions")
      put("كاس الكونفدراليه الافريقيه", "caf.confed")
      put("كاس الكونفدراليه", "caf.confed")
      put("كاس امم افريقيا", "caf.nations")
      put("كاس اسيا", "afc.cup")
      put("كاس الملك", "ksa.kings.cup")
      put("كاس خادم الحرمين الشريفين", "ksa.kings.cup")
      put("كاس السوبر السعودي", "ksa.super_cup")
      put("كاس الاتحاد الانجليزي", "eng.fa")
      put("كاس الرابطه الانجليزيه", "eng.league_cup")
      put("كاس كاراباو", "eng.league_cup")
      put("كاس ملك اسبانيا", "esp.copa_del_rey")
      put("كاس السوبر الاسباني", "esp.super_cup")
      put("كاس ايطاليا", "ita.coppa_italia")
      put("كاس السوبر الايطالي", "ita.super_cup")
      put("كاس المانيا", "ger.dfb_pokal")
      put("كاس فرنسا", "fra.coupe_de_france")
      put("كاس السوبر الاوروبي", "uefa.super_cup")
      put("كاس العالم للانديه", "fifa.cwc")
      put("كاس القارات للانديه", "fifa.intercontinental")
      put("كاس الانتركونتيننتال", "fifa.intercontinental")
      put("الدوري المصري الممتاز", "egy.1")
      put("الدوري المصري", "egy.1")
      put("الدوري المغربي", "mar.1")
      put("البطوله المغربيه", "mar.1")
      put("الدوري التونسي", "tun.1")
      put("الدوري الجزائري", "alg.1")
      put("دوري نجوم قطر", "qat.1")
      put("الدوري القطري", "qat.1")
      put("دوري ادنوك الاماراتي", "uae.1")
      put("الدوري الاماراتي", "uae.1")
      put("دوري نجوم العراق", "irq.1")
      put("الدوري الاردني", "jor.1")
      put("الدوري البرتغالي", "por.1")
      put("الدوري الهولندي", "ned.1")
      put("الدوري التركي", "tur.1")
      put("الدوري الامريكي", "usa.1")
      put("الدوري البرازيلي", "bra.1")
      put("الدوري الارجنتيني", "arg.1")
      put("الدوري المكسيكي", "mex.1")
      put("الدوري البلجيكي", "bel.1")
      put("الدوري الاسكتلندي", "sco.1")
      put("دوري الامم الاوروبيه", "uefa.nations")
      put("كاس امم اوروبا", "uefa.euro")
      put("كوبا امريكا", "conmebol.america")
      put("كاس ليبرتادوريس", "conmebol.libertadores")
      put("كوبا سود امريكانا", "conmebol.sudamericana")
    }
  }

  private val ESPN_LEAGUE_LOGO_ID_REGEX = Regex("/i/leaguelogos/soccer/\\d+/(\\d+)\\.png", RegexOption.IGNORE_CASE)

  private fun normalizeArabicCompetitionKey(raw: String): String {
    return raw.trim()
      .replace('أ', 'ا')
      .replace('إ', 'ا')
      .replace('آ', 'ا')
      .replace('ة', 'ه')
      .replace('ى', 'ي')
      .replace(Regex("\\s+"), " ")
  }

  private val leagueArabicByNameFragment: List<Pair<String, String>> = listOf(
    "uefa women's champions" to "دوري أبطال أوروبا للسيدات",
    "women's champions league" to "دوري أبطال أوروبا للسيدات",
    "uefa champions league qualifying" to "تصفيات دوري أبطال أوروبا",
    "uefa champions" to "دوري أبطال أوروبا",
    "afc champions league two" to "دوري أبطال آسيا الثاني",
    "afc champions league 2" to "دوري أبطال آسيا الثاني",
    "afc champions" to "دوري أبطال آسيا للنخبة",
    "caf champions" to "دوري أبطال أفريقيا",
    "caf confederation" to "كأس الكونفدرالية الأفريقية",
    "concacaf champions" to "كأس أبطال الكونكاكاف",
    "champions league" to "دوري أبطال أوروبا",
    "conference league" to "دوري المؤتمر الأوروبي",
    "europa league" to "الدوري الأوروبي",
    "uefa super cup" to "كأس السوبر الأوروبي",
    "club world cup" to "كأس العالم للأندية",
    "intercontinental cup" to "كأس القارات للأندية",
    "king's cup" to "كأس خادم الحرمين الشريفين",
    "kings cup" to "كأس خادم الحرمين الشريفين",
    "saudi super cup" to "كأس السوبر السعودي",
    "roshn saudi league" to "دوري روشن السعودي",
    "premier league" to "الدوري الإنجليزي الممتاز",
    "english championship" to "دوري البطولة الإنجليزية",
    "efl championship" to "دوري البطولة الإنجليزية",
    "efl league one" to "دوري الدرجة الأولى الإنجليزي",
    "efl league two" to "دوري الدرجة الثانية الإنجليزي",
    "carabao cup" to "كأس رابطة المحترفين الإنجليزية",
    "efl cup" to "كأس رابطة المحترفين الإنجليزية",
    "community shield" to "الدرع الخيرية الإنجليزية",
    "fa cup" to "كأس الاتحاد الإنجليزي",
    "laliga 2" to "دوري الدرجة الثانية الإسباني",
    "segunda division" to "دوري الدرجة الثانية الإسباني",
    "laliga" to "الدوري الإسباني",
    "la liga" to "الدوري الإسباني",
    "copa del rey" to "كأس ملك إسبانيا",
    "supercopa" to "كأس السوبر الإسباني",
    "serie b" to "دوري الدرجة الثانية الإيطالي",
    "serie a" to "الدوري الإيطالي",
    "coppa italia" to "كأس إيطاليا",
    "supercoppa" to "كأس السوبر الإيطالي",
    "2. bundesliga" to "دوري الدرجة الثانية الألماني",
    "bundesliga" to "الدوري الألماني",
    "dfb-pokal" to "كأس ألمانيا",
    "dfb pokal" to "كأس ألمانيا",
    "dfl-supercup" to "كأس السوبر الألماني",
    "ligue 2" to "دوري الدرجة الثانية الفرنسي",
    "ligue 1" to "الدوري الفرنسي",
    "coupe de france" to "كأس فرنسا",
    "trophee des champions" to "كأس الأبطال الفرنسي",
    "saudi pro league" to "دوري روشن السعودي",
    "egyptian premier" to "الدوري المصري الممتاز",
    "qatar stars" to "دوري نجوم قطر",
    "uae pro league" to "دوري أدنوك الإماراتي",
    "adnoc pro league" to "دوري أدنوك الإماراتي",
    "botola" to "الدوري المغربي",
    "iraq stars" to "دوري نجوم العراق",
    "jordanian pro" to "الدوري الأردني للمحترفين",
    "algerian ligue" to "الدوري الجزائري",
    "tunisian ligue" to "الدوري التونسي",
    "scottish premiership" to "الدوري الإسكتلندي الممتاز",
    "belgian pro" to "الدوري البلجيكي الممتاز",
    "primeira liga" to "الدوري البرتغالي",
    "liga portugal" to "الدوري البرتغالي",
    "eredivisie" to "الدوري الهولندي",
    "super lig" to "الدوري التركي الممتاز",
    "major league soccer" to "الدوري الأمريكي",
    "mls" to "الدوري الأمريكي",
    "liga mx" to "الدوري المكسيكي",
    "brasileirao" to "الدوري البرازيلي",
    "liga profesional" to "الدوري الأرجنتيني",
    "world cup qualifying" to "تصفيات كأس العالم",
    "world cup" to "كأس العالم",
    "nations league" to "دوري الأمم الأوروبية",
    "euro qualifying" to "تصفيات كأس أمم أوروبا",
    "european championship" to "كأس أمم أوروبا",
    "uefa euro" to "كأس أمم أوروبا",
    "africa cup" to "كأس أمم أفريقيا",
    "asian cup" to "كأس آسيا",
    "copa america" to "كوبا أمريكا",
    "sudamericana" to "كوبا سود أمريكانا",
    "libertadores" to "كأس ليبرتادوريس",
    "gold cup" to "الكأس الذهبية للكونكاكاف",
    "greek super league" to "الدوري اليوناني",
    "swiss super league" to "الدوري السويسري",
    "austrian bundesliga" to "الدوري النمساوي",
    "danish superliga" to "الدوري الدنماركي",
    "russian premier" to "الدوري الروسي",
    "uefa youth league" to "دوري أبطال أوروبا للشباب",
    "club friendly" to "مباريات ودية للأندية",
    "friendly" to "مباريات ودية",
  )

  private val statArabicLabels: Map<String, String> = mapOf(
    "possessionPct" to "الاستحواذ",
    "possession" to "الاستحواذ",
    "shotsOnTarget" to "التسديدات على المرمى",
    "totalShots" to "إجمالي التسديدات",
    "shotsOffTarget" to "تسديدات خارج المرمى",
    "blockedShots" to "تسديدات مصدودة",
    "shotsInsideBox" to "تسديدات داخل المنطقة",
    "shotsOutsideBox" to "تسديدات خارج المنطقة",
    "hitWoodwork" to "تسديدات في العارضة",
    "shotPct" to "دقة التسديد",
    "expectedGoals" to "الأهداف المتوقعة",
    "xg" to "الأهداف المتوقعة",
    "wonCorners" to "الركنيات",
    "cornerKicks" to "الركنيات",
    "foulsCommitted" to "الأخطاء",
    "foulsSuffered" to "أخطاء مكتسبة",
    "yellowCards" to "البطاقات الصفراء",
    "redCards" to "البطاقات الحمراء",
    "accuratePasses" to "التمريرات الصحيحة",
    "totalPasses" to "إجمالي التمريرات",
    "passPct" to "دقة التمرير",
    "accurateCrosses" to "العرضيات الناجحة",
    "totalCrosses" to "إجمالي العرضيات",
    "accurateLongBalls" to "الكرات الطويلة الناجحة",
    "longBalls" to "الكرات الطويلة",
    "throughBalls" to "التمريرات البينية",
    "bigChances" to "الفرص المحققة",
    "bigChancesMissed" to "الفرص المهدرة",
    "offsides" to "التسلل",
    "saves" to "التصديات",
    "goalKicks" to "ركلات المرمى",
    "throwIns" to "رميات التماس",
    "freeKicks" to "الركلات الحرة",
    "effectiveTackles" to "التدخلات الناجحة",
    "totalTackles" to "إجمالي التدخلات",
    "tackles" to "التدخلات",
    "interceptions" to "الاعتراضات",
    "effectiveClearance" to "التشتيت الناجح",
    "totalClearance" to "إجمالي التشتيت",
    "clearances" to "التشتيت",
    "duelsWon" to "المواجهات الثنائية",
    "aerialsWon" to "الصراعات الهوائية",
    "dribblesCompleted" to "المراوغات الناجحة",
    "totalGoals" to "الأهداف المسجلة",
    "goalsConceded" to "الأهداف المستقبلة",
    "goalAssists" to "صناعة الأهداف",
    "goalDifference" to "فارق الأهداف",
    "points" to "النقاط في الدوري",
  )

  private val statArabicLabelsLower: Map<String, String> =
    statArabicLabels.entries.associate { (k, v) -> k.lowercase() to v }

  fun isStageSlug(slug: String?): Boolean {
    val clean = slug?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
    val hyphenated = clean.replace(' ', '-')
    if (clean in stageSlugs || hyphenated in stageSlugs) return true
    if ('.' in clean || ' ' in clean || clean == "all") return false
    return clean.contains("phase") ||
      clean.contains("knockout") ||
      clean.contains("group-stage") ||
      clean.contains("regular-season") ||
      clean.startsWith("round-of-")
  }

  fun configByEspnId(espnId: String?): LeagueConfig? {
    val clean = espnId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return leaguesByEspnId[clean] ?: extraConfigByEspnId[clean]
  }

  fun slugByEspnId(espnId: String?): String? = configByEspnId(espnId)?.slug

  fun canonicalSlugOrSelf(rawSlug: String?): String {
    val trimmed = rawSlug?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    slugAliases[lower]?.let { return it }
    if (lower in leagueArabicBySlug) return lower
    return canonicalSlugFromSeason(trimmed, null) ?: lower
  }

  fun canonicalSlugFromName(rawName: String?): String? {
    val clean = rawName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = clean.lowercase()
    if (lower in leagueArabicBySlug) return lower
    slugAliases[lower]?.let { return it }
    arabicLeagueNameToSlug[normalizeArabicCompetitionKey(clean)]?.let { return it }
    return canonicalSlugFromSeason(null, clean)
  }

  fun canonicalSlugByLogoUrl(logoUrl: String?): String? {
    val clean = logoUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val espnId = ESPN_LEAGUE_LOGO_ID_REGEX.find(clean)?.groupValues?.getOrNull(1)
    if (espnId != null) {
      slugByEspnId(espnId)?.let { return it }
      return "espn.$espnId"
    }
    return null
  }

  fun rememberLeagueLogo(slug: String?, rawUrl: String?): Boolean {
    val canonical = canonicalSlugOrSelf(slug)
    if (canonical.isBlank() || canonical == "all" || canonical == "soccer" || isStageSlug(canonical)) {
      return false
    }
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return false
    val normalized = when {
      trimmed.startsWith("//") -> "https:$trimmed"
      trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
      trimmed.startsWith("/i/") -> "https://a.espncdn.com$trimmed"
      else -> trimmed
    }
    if (normalized.contains("/i/leaguelogos/soccer/500/0.png") ||
      normalized.contains("/i/leaguelogos/soccer/500/46.png")
    ) {
      return false
    }
    val current = learnedLogoUrlsBySlug[canonical].orEmpty()
    if (normalized in current) return false
    learnedLogoUrlsBySlug[canonical] = (current + normalized).distinct().take(6)
    return true
  }

  internal fun clearLearnedLogosForTesting() {
    learnedLogoUrlsBySlug.clear()
  }

  fun allLogoCandidatesForLeague(slug: String?, primaryUrl: String?): List<String> {
    val canonical = canonicalSlugOrSelf(slug)
      .takeIf { it.isNotBlank() && it != "all" }
      ?: canonicalSlugByLogoUrl(primaryUrl)
      .orEmpty()

    val candidates = LinkedHashSet<String>()
    primaryUrl?.trim()?.takeIf { it.isNotBlank() }?.let { candidates += it }

    if (canonical.isNotBlank() && canonical != "all") {
      leagueArabicBySlug[canonical]?.espnId?.let { id ->
        candidates += "https://a.espncdn.com/i/leaguelogos/soccer/500/$id.png"
      }
      alternateEspnIdsBySlug[canonical].orEmpty().forEach { altId ->
        candidates += "https://a.espncdn.com/i/leaguelogos/soccer/500/$altId.png"
      }
      if (canonical.startsWith("espn.", ignoreCase = true)) {
        val rawId = canonical.substringAfter("espn.", "").trim()
        if (rawId.isNotEmpty() && rawId.all(Char::isDigit) && rawId != "0" && rawId != "46") {
          candidates += "https://a.espncdn.com/i/leaguelogos/soccer/500/$rawId.png"
        }
      }
      learnedLogoUrlsBySlug[canonical].orEmpty().forEach { learned ->
        candidates += learned
      }
    }

    return candidates.toList()
  }

  fun fallbackLeagueLogoUrl(slug: String): String? {
    val canonical = canonicalSlugOrSelf(slug)
    leagueArabicBySlug[canonical]?.espnId?.let { espnId ->
      return "https://a.espncdn.com/i/leaguelogos/soccer/500/$espnId.png"
    }
    if (canonical.startsWith("espn.", ignoreCase = true)) {
      val rawId = canonical.substringAfter("espn.", "").trim()
      if (rawId.isNotEmpty() && rawId.all(Char::isDigit) && rawId != "0" && rawId != "46") {
        return "https://a.espncdn.com/i/leaguelogos/soccer/500/$rawId.png"
      }
    }
    return learnedLogoUrlsBySlug[canonical]?.firstOrNull()
  }

  fun arabicLeagueName(slug: String, fallbackName: String): String {
    val canonical = canonicalSlugOrSelf(slug)
    leagueArabicBySlug[canonical]?.let { return it.arabicName }
    leagueArabicBySlug[slug]?.let { return it.arabicName }
    leagueArabicBySlug[slug.lowercase()]?.let { return it.arabicName }

    val cleanRawFallback = fallbackName.trim()
    val isGenericIdFallback = cleanRawFallback.isBlank() ||
      cleanRawFallback.equals("all", ignoreCase = true) ||
      cleanRawFallback.equals("soccer", ignoreCase = true) ||
      (cleanRawFallback.equals(slug, ignoreCase = true) && slug.startsWith("espn.", ignoreCase = true))

    val cleanedFallback = if (isGenericIdFallback) {
      ""
    } else {
      ArabicFootballTranslator.cleanLeagueSourceName(cleanRawFallback)
    }
    val candidates = if (isGenericIdFallback) {
      emptyList()
    } else {
      listOf(cleanRawFallback.lowercase(), cleanedFallback.lowercase())
        .filter { it.isNotBlank() }
    }
    for (candidate in candidates) {
      for ((fragment, arabic) in leagueArabicByNameFragment) {
        if (candidate.contains(fragment)) return arabic
      }
    }

    val lowerSlug = canonical.lowercase().replace('-', ' ').replace('_', ' ')
    for ((fragment, arabic) in leagueArabicByNameFragment) {
      if (lowerSlug.contains(fragment)) return arabic
    }
    if (!isGenericIdFallback && (isStageSlug(slug) || isStageSlug(cleanRawFallback))) {
      translateStandingGroupName(cleanRawFallback)?.let { return it }
    }
    if (isGenericIdFallback) {
      return if (slug.startsWith("espn.", ignoreCase = true)) "بطولة دولية" else "بطولة كرة قدم"
    }
    val translated = ArabicFootballTranslator.translateLeagueNameFallback(
      cleanedFallback.ifBlank { cleanRawFallback },
    )
    return translated.replace(Regex("[\\d٠-٩]+"), "").replace(Regex("\\s+"), " ").trim()
      .ifBlank { "بطولة كرة قدم" }
  }

  fun leaguePriority(slug: String): Int {
    val canonical = canonicalSlugOrSelf(slug)
    return leagueArabicBySlug[canonical]?.priority ?: 50
  }

  fun arabicTeamName(rawName: String, shortDisplayName: String?): String {
    return ArabicFootballTranslator.translateTeamName(rawName, shortDisplayName)
  }

  fun canonicalSlugFromSeason(
    seasonSlug: String?,
    seasonDisplayName: String? = null,
  ): String? {
    val cleanSlug = seasonSlug?.trim()?.lowercase().orEmpty()
    val cleanDisplay = seasonDisplayName?.trim()?.lowercase().orEmpty()
    if (cleanSlug in leagueArabicBySlug) return cleanSlug
    if (cleanDisplay in leagueArabicBySlug) return cleanDisplay

    val raw = listOf(cleanSlug, cleanDisplay)
      .filter { it.isNotBlank() }
      .joinToString(" ")
    if (raw.isBlank()) return null

    if (cleanSlug == "ucl" || cleanDisplay == "ucl") return "uefa.champions"
    if (cleanSlug == "uel" || cleanDisplay == "uel") return "uefa.europa"
    if (cleanSlug == "uecl" || cleanDisplay == "uecl") return "uefa.europa.conf"
    if (cleanSlug == "epl" || cleanDisplay == "epl") return "eng.1"
    if (cleanSlug == "spl" || cleanDisplay == "spl") return "ksa.1"

    return when {
      raw.contains("afc-champions-league-two") || raw.contains("afc champions league two") || raw.contains("afc champions league 2") || raw.contains("afc-cup") -> "afc.champions.two"
      raw.contains("afc-champions") || raw.contains("afc champions") -> "afc.champions"
      raw.contains("caf-champions") || raw.contains("caf champions") -> "caf.champions"
      raw.contains("caf-confed") || raw.contains("caf confederation") -> "caf.confed"
      raw.contains("concacaf-champions") || raw.contains("concacaf champions") -> "concacaf.champions"
      raw.contains("women") && (raw.contains("uefa") || raw.contains("champions")) -> "uefa.wchampions"
      raw.contains("women") -> null
      raw.contains("uefa-champions") && raw.contains("qualif") -> "uefa.champions_qual"
      raw.contains("uefa-super-cup") || raw.contains("uefa super cup") -> "uefa.super_cup"
      raw.contains("uefa-champions") || (raw.contains("champions-league") && !raw.contains("concacaf")) || raw.contains("uefa champions") || raw == "champions league" -> "uefa.champions"
      raw.contains("europa-conference") || raw.contains("conference-league") || raw.contains("conference league") -> "uefa.europa.conf"
      raw.contains("europa-league") || raw.contains("europa league") -> "uefa.europa"
      raw.contains("club-world-cup") || raw.contains("club world cup") -> "fifa.cwc"
      raw.contains("world-cup-qualifying") || raw.contains("world cup qualifying") -> "fifa.worldq"
      raw.contains("world-cup") && !raw.contains("club") && !raw.contains("u20") && !raw.contains("u17") -> "fifa.world"
      raw.contains("world cup") && !raw.contains("club") && !raw.contains("u20") && !raw.contains("u17") -> "fifa.world"
      (raw.contains("nations-league") || raw.contains("nations league")) && raw.contains("uefa") -> "uefa.nations"
      raw.contains("european-championship") || raw.contains("uefa-euro") || raw.contains("uefa euro") -> "uefa.euro"
      raw.contains("africa-cup") || raw.contains("africa cup") -> "caf.nations"
      raw.contains("asian-cup") || raw.contains("asian cup") -> "afc.cup"
      raw.contains("copa-america") || raw.contains("copa america") -> "conmebol.america"
      raw.contains("libertadores") -> "conmebol.libertadores"
      raw.contains("sudamericana") -> "conmebol.sudamericana"
      raw.contains("egyptian-premier") || raw.contains("egyptian premier") -> "egy.1"
      raw.contains("scottish-premiership") || raw.contains("scottish premiership") -> "sco.1"
      raw.contains("belgian-pro") || raw.contains("belgian pro") -> "bel.1"
      raw.contains("english-premier-league") ||
        ((raw.contains("premier-league") || raw.contains("premier league")) && !raw.contains("russian") && !raw.contains("ukrainian") && !raw.contains("egyptian")) -> "eng.1"
      raw.contains("english-championship") || raw.contains("efl-championship") || raw.contains("efl championship") || raw.contains("league-championship") -> "eng.2"
      raw.contains("carabao-cup") || raw.contains("carabao cup") || raw.contains("efl-cup") || raw.contains("efl cup") || raw.contains("english-league-cup") -> "eng.league_cup"
      raw.contains("community-shield") || raw.contains("community shield") -> "eng.charity"
      raw.contains("fa-cup") || raw.contains("fa cup") -> "eng.fa"
      raw.contains("laliga-2") || raw.contains("laliga 2") || raw.contains("segunda division") -> "esp.2"
      raw.contains("laliga") || raw.contains("la-liga") || raw.contains("la liga") || raw.contains("spanish-laliga") -> "esp.1"
      raw.contains("copa-del-rey") || raw.contains("copa del rey") -> "esp.copa_del_rey"
      raw.contains("supercopa") -> "esp.super_cup"
      raw.contains("king-cup") || raw.contains("kings-cup") || raw.contains("king's cup") || raw.contains("kings cup") -> "ksa.kings.cup"
      raw.contains("saudi-super") || raw.contains("saudi super") -> "ksa.super_cup"
      raw.contains("saudi-pro-league") || raw.contains("saudi-arabian-pro") || raw.contains("saudi pro") || raw.contains("roshn saudi") -> "ksa.1"
      raw.contains("italian-serie-a") || ((raw.contains("serie-a") || raw.contains("serie a")) && !raw.contains("brazil") && !raw.contains("ecuador")) -> "ita.1"
      raw.contains("coppa-italia") || raw.contains("coppa italia") -> "ita.coppa_italia"
      raw.contains("supercoppa") -> "ita.super_cup"
      raw.contains("2. bundesliga") || raw.contains("2-bundesliga") -> "ger.2"
      raw.contains("german-bundesliga") || (raw.contains("bundesliga") && !raw.contains("austrian") && !raw.contains("2.")) -> "ger.1"
      raw.contains("dfb-pokal") || raw.contains("dfb pokal") -> "ger.dfb_pokal"
      raw.contains("ligue-2") || raw.contains("ligue 2") -> "fra.2"
      raw.contains("french-ligue-1") || raw.contains("ligue-1") || raw.contains("ligue 1") -> "fra.1"
      raw.contains("coupe-de-france") || raw.contains("coupe de france") -> "fra.coupe_de_france"
      raw.contains("primeira-liga") || raw.contains("primeira liga") || raw.contains("liga portugal") -> "por.1"
      raw.contains("eredivisie") -> "ned.1"
      raw.contains("super-lig") || raw.contains("super lig") -> "tur.1"
      raw.contains("major-league-soccer") || raw.contains("major league soccer") || raw.contains("mls") -> "usa.1"
      raw.contains("brasileirao") || raw.contains("brazilian-serie-a") -> "bra.1"
      raw.contains("liga-mx") || raw.contains("liga mx") -> "mex.1"
      raw.contains("liga-profesional") || raw.contains("argentine") -> "arg.1"
      raw.contains("qatar stars") || raw.contains("qatar-stars") -> "qat.1"
      raw.contains("adnoc pro") || raw.contains("uae pro") -> "uae.1"
      raw.contains("botola") -> "mar.1"
      raw.contains("club-friendly") || raw.contains("club friendly") -> "club.friendly"
      raw.contains("friendly") -> "fifa.friendly"
      else -> null
    }
  }

  fun arabicStatLabel(statName: String?, fallbackLabel: String?): String {
    if (!statName.isNullOrBlank()) {
      statArabicLabels[statName]?.let { return it }
      statArabicLabelsLower[statName.trim().lowercase()]?.let { return it }
    }
    if (!fallbackLabel.isNullOrBlank()) {
      statArabicLabelsLower[fallbackLabel.trim().lowercase()]?.let { return it }
    }
    val raw = fallbackLabel ?: statName.orEmpty()
    return ArabicFootballTranslator.toArabicText(raw, stripClubCodes = false)
  }

  fun resolveStandingZoneColorHex(
    description: String?,
    rawColor: String?,
  ): String? {
    val lower = description?.trim()?.lowercase().orEmpty()
    val semanticColor = when {
      lower.contains("champions league") && lower.contains("qualif") -> "#06B6D4"
      lower.contains("champions league") -> "#3B82F6"
      lower.contains("afc champions league two") || lower.contains("afc cup") -> "#A855F7"
      lower.contains("afc champions") -> "#3B82F6"
      lower.contains("conference league") -> "#A855F7"
      lower.contains("europa league") -> "#F97316"
      lower.contains("relegation") && lower.contains("playoff") -> "#F59E0B"
      lower.contains("relegation") -> "#EF4444"
      lower.contains("promotion") && lower.contains("playoff") -> "#14B8A6"
      lower.contains("promotion") -> "#22C55E"
      lower.contains("round of 16") -> "#22C55E"
      lower.contains("playoff") || lower.contains("play-off") || lower.contains("knockout") -> "#14B8A6"
      else -> null
    }
    if (semanticColor != null) return semanticColor
    val clean = rawColor?.trim()?.removePrefix("#")?.takeIf { it.length == 6 || it.length == 8 } ?: return null
    return if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
      "#$clean"
    } else {
      null
    }
  }

  fun translateStandingNote(description: String?): String? {
    val raw = description?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = raw.lowercase()
    return when {
      lower.contains("champions league") && lower.contains("qualif") -> "تصفيات دوري أبطال أوروبا"
      lower.contains("champions league") -> "دوري أبطال أوروبا"
      lower.contains("europa league") && lower.contains("qualif") -> "تصفيات الدوري الأوروبي"
      lower.contains("europa league") -> "الدوري الأوروبي"
      lower.contains("conference league") && lower.contains("qualif") -> "تصفيات دوري المؤتمر الأوروبي"
      lower.contains("conference league") -> "دوري المؤتمر الأوروبي"
      lower.contains("round of 16") -> "تأهل مباشر لدور الـ 16"
      lower.contains("quarterfinal") || lower.contains("quarter-final") -> "ربع النهائي"
      lower.contains("semifinal") || lower.contains("semi-final") -> "نصف النهائي"
      lower.contains("knockout") && lower.contains("play") -> "ملحق الأدوار الإقصائية"
      lower.contains("play-in") -> "تصفيات الملحق"
      lower.contains("mls cup") && lower.contains("playoff") -> "تصفيات كأس الدوري الأمريكي"
      lower.contains("playoff") || lower.contains("play-off") || lower.contains("knockout") -> "الملحق المؤهل"
      lower.contains("relegation") && lower.contains("playoff") -> "ملحق الهبوط"
      lower.contains("relegation") -> "الهبوط"
      lower.contains("promotion") && lower.contains("playoff") -> "ملحق الصعود"
      lower.contains("promotion") -> "الصعود"
      lower.contains("libertadores") && lower.contains("qualif") -> "تصفيات كأس ليبرتادوريس"
      lower.contains("libertadores") -> "كأس ليبرتادوريس"
      lower.contains("sudamericana") -> "كوبا سود أمريكانا"
      lower.contains("afc champions league two") || lower.contains("afc cup") -> "دوري أبطال آسيا الثاني"
      lower.contains("afc champions") -> "دوري أبطال آسيا للنخبة"
      lower.contains("caf champions") -> "دوري أبطال أفريقيا"
      lower.contains("confederation") -> "كأس الكونفدرالية"
      lower.contains("advance") || lower.contains("next round") || lower.contains("qualif") -> "التأهل للدور القادم"
      else -> ArabicFootballTranslator.toArabicText(raw, stripClubCodes = false)
    }
  }

  fun translateStandingGroupName(rawName: String?): String? {
    val trimmed = rawName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = trimmed.lowercase()
    return when {
      lower == "league phase" || lower == "league stage" -> "مرحلة الدوري"
      lower == "knockout phase" || lower == "knockout stage" -> "مرحلة خروج المغلوب"
      lower == "regular season" -> "الموسم المنتظم"
      lower == "apertura" -> "بطولة الذهاب (أبيرتورا)"
      lower == "clausura" -> "بطولة الإياب (كلاوسورا)"
      lower == "championship group" || lower == "championship round" -> "مجموعة البطولة"
      lower == "relegation group" || lower == "relegation round" -> "مجموعة الهبوط"
      lower == "eastern conference" -> "القسم الشرقي"
      lower == "western conference" -> "القسم الغربي"
      lower.startsWith("group ") -> "المجموعة ${trimmed.substringAfter("group ", missingDelimiterValue = "").ifBlank { trimmed.substringAfter("Group ") }.trim()}"
      lower == "overall" || lower == "standings" || lower == "table" -> null
      lower.contains("east") && lower.contains("west").not() -> "مجموعة الشرق"
      lower.contains("west") && lower.contains("east").not() -> "مجموعة الغرب"
      else -> ArabicFootballTranslator.toArabicText(trimmed, stripClubCodes = false)
    }
  }
}
