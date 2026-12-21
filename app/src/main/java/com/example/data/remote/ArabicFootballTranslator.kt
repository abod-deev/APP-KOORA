package com.example.data.remote

import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

object ArabicFootballTranslator {

  private const val MAX_CACHE_ENTRIES = 2000
  private val AL_EL_PREFIX_REGEX = Regex("(?i)\\b(al|el)[\\s-]+")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
  private val PARENS_BRACKETS_REGEX = Regex("\\s*[(\\[{][^)\\]}]*[)\\]}]")
  private val UNMATCHED_BRACKET_REGEX = Regex("[()\\[\\]{}]")
  private val LEADING_DIVISION_NUMBER_REGEX = Regex("^(?:\\d+\\.|\\d{1,2})\\s+")
  private val NUMERIC_TOKEN_REGEX = Regex("^[\\d٠-٩]+(?:[./-][\\d٠-٩]+)*\\.?$")
  private val TRAILING_SHORT_DIGITS_REGEX = Regex("\\s+[\\d٠-٩]+\\.?$")
  private val DIGITS_ANYWHERE_REGEX = Regex("[\\d٠-٩]+")
  private val LEAGUE_SEASON_YEAR_REGEX = Regex("\\b(19|20)\\d{2}(?:[/-]\\d{2,4})?\\b")
  private val LEAGUE_STAGE_SUFFIX_REGEX = Regex("(?i)\\s*[-–•:]\\s*(?:league phase|league stage|knockout phase|knockout stage|knockout round(?: playoffs)?|group stage|group phase|regular season|playoffs?|play-offs?)\\s*$")
  private val LEAGUE_SPONSOR_REGEX = Regex("(?i)\\b(?:ea sports|mcdonald'?s|enilive|sky bet|uber eats|barclays|bwin|betclic|ing|santander|aramco|abanca|hypermotion|cinch|william hill|ladbrokes|jupiler|rakuten)\\b")
  private val TRAILING_SEPARATOR_REGEX = Regex("\\s*[-–•:]\\s*$")

  private val teamCache = ConcurrentHashMap<String, String>()
  private val personCache = ConcurrentHashMap<String, String>()
  private val textCache = ConcurrentHashMap<String, String>()
  private val cleanLeagueCache = ConcurrentHashMap<String, String>()

  private val teamDictionary: Map<String, String> = buildMap {
    // England (Premier League & EFL)
    put("arsenal", "أرسنال")
    put("aston villa", "أستون فيلا")
    put("afc bournemouth", "بورنموث")
    put("bournemouth", "بورنموث")
    put("brentford", "برينتفورد")
    put("brighton & hove albion", "برايتون")
    put("brighton", "برايتون")
    put("burnley", "بيرنلي")
    put("chelsea", "تشيلسي")
    put("crystal palace", "كريستال بالاس")
    put("everton", "إيفرتون")
    put("fulham", "فولهام")
    put("ipswich town", "إبسويتش تاون")
    put("ipswich", "إبسويتش تاون")
    put("leeds united", "ليدز يونايتد")
    put("leeds", "ليدز يونايتد")
    put("leicester city", "ليستر سيتي")
    put("leicester", "ليستر سيتي")
    put("liverpool", "ليفربول")
    put("luton town", "لوتون تاون")
    put("manchester city", "مانشستر سيتي")
    put("man city", "مانشستر سيتي")
    put("manchester united", "مانشستر يونايتد")
    put("man utd", "مانشستر يونايتد")
    put("newcastle united", "نيوكاسل يونايتد")
    put("newcastle", "نيوكاسل يونايتد")
    put("nottingham forest", "نوتنغهام فورست")
    put("nottm forest", "نوتنغهام فورست")
    put("sheffield united", "شيفيلد يونايتد")
    put("southampton", "ساوثهامبتون")
    put("sunderland", "سندرلاند")
    put("tottenham hotspur", "توتنهام")
    put("tottenham", "توتنهام")
    put("west ham united", "وست هام يونايتد")
    put("west ham", "وست هام يونايتد")
    put("wolverhampton wanderers", "وولفرهامبتون")
    put("wolves", "وولفرهامبتون")
    put("coventry city", "كوفنتري سيتي")
    put("middlesbrough", "ميدلزبره")
    put("norwich city", "نورويتش سيتي")
    put("west bromwich albion", "وست بروميتش")
    put("watford", "واتفورد")
    put("blackburn rovers", "بلاكبيرن روفرز")
    put("stoke city", "ستوك سيتي")
    put("hull city", "هال سيتي")
    put("swansea city", "سوانزي سيتي")
    put("birmingham city", "برمنغهام سيتي")
    put("wrexham", "ريكسهام")

    // Spain (La Liga)
    put("real madrid", "ريال مدريد")
    put("barcelona", "برشلونة")
    put("fc barcelona", "برشلونة")
    put("atletico madrid", "أتلتيكو مدريد")
    put("athletic club", "أتلتيك بيلباو")
    put("athletic bilbao", "أتلتيك بيلباو")
    put("real sociedad", "ريال سوسيداد")
    put("villarreal", "فياريال")
    put("real betis", "ريال بيتيس")
    put("sevilla", "إشبيلية")
    put("valencia", "فالنسيا")
    put("girona", "جيرونا")
    put("osasuna", "أوساسونا")
    put("celta vigo", "سيلتا فيغو")
    put("mallorca", "مايوركا")
    put("rcd mallorca", "مايوركا")
    put("rayo vallecano", "رايو فاييكانو")
    put("getafe", "خيتافي")
    put("deportivo alaves", "ألافيس")
    put("alaves", "ألافيس")
    put("las palmas", "لاس بالماس")
    put("espanyol", "إسبانيول")
    put("leganes", "ليغانيس")
    put("real valladolid", "بلد الوليد")
    put("valladolid", "بلد الوليد")
    put("elche", "إلتشي")
    put("levante", "ليفانتي")
    put("real oviedo", "ريال أوفييدو")
    put("cadiz", "قادش")
    put("granada", "غرناطة")
    put("almeria", "ألميريا")

    // Italy (Serie A)
    put("inter milan", "إنتر ميلان")
    put("internazionale", "إنتر ميلان")
    put("inter", "إنتر ميلان")
    put("ac milan", "ميلان")
    put("milan", "ميلان")
    put("juventus", "يوفنتوس")
    put("napoli", "نابولي")
    put("atalanta", "أتالانتا")
    put("as roma", "روما")
    put("roma", "روما")
    put("lazio", "لاتسيو")
    put("fiorentina", "فيورنتينا")
    put("bologna", "بولونيا")
    put("torino", "تورينو")
    put("udinese", "أودينيزي")
    put("genoa", "جنوى")
    put("cagliari", "كالياري")
    put("hellas verona", "هيلاس فيرونا")
    put("verona", "هيلاس فيرونا")
    put("empoli", "إمبولي")
    put("lecce", "ليتشي")
    put("monza", "مونزا")
    put("parma", "بارما")
    put("como", "كومو")
    put("venezia", "فينيزيا")
    put("sassuolo", "ساسولو")
    put("cremonese", "كريمونيزي")
    put("pisa", "بيزا")

    // Germany (Bundesliga)
    put("bayern munich", "بايرن ميونخ")
    put("fc bayern munchen", "بايرن ميونخ")
    put("bayer leverkusen", "باير ليفركوزن")
    put("borussia dortmund", "بوروسيا دورتموند")
    put("dortmund", "بوروسيا دورتموند")
    put("rb leipzig", "لايبزيغ")
    put("vfb stuttgart", "شتوتغارت")
    put("stuttgart", "شتوتغارت")
    put("eintracht frankfurt", "آينتراخت فرانكفورت")
    put("frankfurt", "فرانكفورت")
    put("sc freiburg", "فرايبورغ")
    put("freiburg", "فرايبورغ")
    put("vfl wolfsburg", "فولفسبورغ")
    put("wolfsburg", "فولفسبورغ")
    put("tsg hoffenheim", "هوفنهايم")
    put("hoffenheim", "هوفنهايم")
    put("borussia monchengladbach", "بوروسيا مونشنغلادباخ")
    put("werder bremen", "فيردر بريمن")
    put("1. fc union berlin", "يونيون برلين")
    put("union berlin", "يونيون برلين")
    put("fc augsburg", "أوغسبورغ")
    put("augsburg", "أوغسبورغ")
    put("mainz", "ماينز")
    put("1. fsv mainz 05", "ماينز")
    put("1. fc heidenheim 1846", "هايدنهايم")
    put("heidenheim", "هايدنهايم")
    put("fc st. pauli", "سانت باولي")
    put("st. pauli", "سانت باولي")
    put("vfl bochum", "بوخوم")
    put("bochum", "بوخوم")
    put("holstein kiel", "هولشتاين كيل")
    put("fc koln", "كولن")
    put("1. fc koln", "كولن")
    put("hamburger sv", "هامبورغ")

    // France (Ligue 1)
    put("paris saint-germain", "باريس سان جيرمان")
    put("psg", "باريس سان جيرمان")
    put("as monaco", "موناكو")
    put("monaco", "موناكو")
    put("marseille", "مارسيليا")
    put("olympique marseille", "أولمبيك مارسيليا")
    put("lille", "ليل")
    put("losc lille", "ليل")
    put("lyon", "ليون")
    put("olympique lyonnais", "أولمبيك ليون")
    put("nice", "نيس")
    put("ogc nice", "نيس")
    put("lens", "لانس")
    put("rc lens", "لانس")
    put("rennes", "رين")
    put("stade rennais", "رين")
    put("brest", "بريست")
    put("stade brestois", "بريست")
    put("reims", "ريمس")
    put("strasbourg", "ستراسبورغ")
    put("toulouse", "تولوز")
    put("nantes", "نانت")
    put("montpellier", "مونبلييه")
    put("auxerre", "أوكسير")
    put("angers", "أنجيه")
    put("saint-etienne", "سانت إتيان")
    put("le havre", "لوهافر")
    put("paris fc", "باريس إف سي")
    put("lorient", "لوريان")
    put("metz", "ميتز")

    // Saudi Pro League & Gulf Clubs
    put("al hilal", "الهلال")
    put("al-hilal", "الهلال")
    put("al nassr", "النصر")
    put("al-nassr", "النصر")
    put("al ittihad", "الاتحاد")
    put("al-ittihad", "الاتحاد")
    put("al ahli", "الأهلي")
    put("al-ahli", "الأهلي")
    put("al ahli saudi", "الأهلي السعودي")
    put("al shabab", "الشباب")
    put("al-shabab", "الشباب")
    put("al ettifaq", "الاتفاق")
    put("al-ettifaq", "الاتفاق")
    put("al taawoun", "التعاون")
    put("al-taawoun", "التعاون")
    put("al fateh", "الفتح")
    put("al-fateh", "الفتح")
    put("al fayha", "الفيحاء")
    put("al-fayha", "الفيحاء")
    put("damac", "ضمك")
    put("al raed", "الرائد")
    put("al-raed", "الرائد")
    put("al riyadh", "الرياض")
    put("al-riyadh", "الرياض")
    put("al khaleej", "الخليج")
    put("al-khaleej", "الخليج")
    put("al okhdood", "الأخدود")
    put("al-okhdood", "الأخدود")
    put("al qadsiah", "القادسية")
    put("al-qadsiah", "القادسية")
    put("al qadisiyah", "القادسية")
    put("al kholood", "الخلود")
    put("al-kholood", "الخلود")
    put("al orobah", "العروبة")
    put("al-orobah", "العروبة")
    put("al wehda", "الوحدة")
    put("al-wehda", "الوحدة")
    put("al hazem", "الحزم")
    put("al-hazem", "الحزم")
    put("neom", "نيوم")
    put("al diriyah", "الدرعية")
    put("al-diriyah", "الدرعية")
    put("abha", "أبها")
    put("al ain", "العين")
    put("al sadd", "السد")
    put("al duhail", "الدحيل")
    put("al rayyan", "الريان")
    put("al gharafa", "الغرافة")
    put("al wasl", "الوصل")
    put("shabab al ahli", "شباب الأهلي")
    put("al jazira", "الجزيرة")

    // Egypt & North Africa
    put("al ahly", "الأهلي المصري")
    put("al-ahly", "الأهلي المصري")
    put("zamalek", "الزمالك")
    put("pyramids", "بيراميدز")
    put("pyramids fc", "بيراميدز")
    put("al masry", "المصري")
    put("ismaily", "الإسماعيلي")
    put("ceramica cleopatra", "سيراميكا كليوباترا")
    put("enppi", "إنبي")
    put("al ittihad alexandria", "الاتحاد السكندري")
    put("smouha", "سموحة")
    put("modern sport", "مودرن سبورت")
    put("wydad ac", "الوداد")
    put("wydad casablanca", "الوداد")
    put("raja casablanca", "الرجاء")
    put("rs berkane", "نهضة بركان")
    put("as far", "الجيش الملكي")
    put("esperance", "الترجي")
    put("esperance tunis", "الترجي التونسي")
    put("etoile du sahel", "النجم الساحلي")
    put("club africain", "النادي الإفريقي")
    put("cr belouizdad", "شباب بلوزداد")
    put("mc alger", "مولودية الجزائر")
    put("usm alger", "اتحاد العاصمة")
    put("mamelodi sundowns", "ماميلودي صن داونز")
    put("orlando pirates", "أورلاندو بايرتس")
    put("tp mazembe", "مازيمبي")

    // Portugal, Netherlands, Turkey, Europe & Rest of World
    put("benfica", "بنفيكا")
    put("sl benfica", "بنفيكا")
    put("fc porto", "بورتو")
    put("porto", "بورتو")
    put("sporting cp", "سبورتينغ لشبونة")
    put("sporting lisbon", "سبورتينغ لشبونة")
    put("braga", "سبورتينغ براغا")
    put("sc braga", "سبورتينغ براغا")
    put("ajax", "أياكس")
    put("psv eindhoven", "آيندهوفن")
    put("psv", "آيندهوفن")
    put("feyenoord", "فينورد")
    put("az alkmaar", "ألكمار")
    put("fc twente", "تفينتي")
    put("galatasaray", "غلطة سراي")
    put("fenerbahce", "فنربخشة")
    put("besiktas", "بشكتاش")
    put("trabzonspor", "طرابزون سبور")
    put("club brugge", "كلوب بروج")
    put("anderlecht", "أندرلخت")
    put("union saint-gilloise", "يونيون سانت جيلواز")
    put("celtic", "سيلتيك")
    put("rangers", "رينجرز")
    put("red bull salzburg", "ريد بول سالزبورغ")
    put("rb salzburg", "سالزبورغ")
    put("sturm graz", "شتورم غراتس")
    put("shakhtar donetsk", "شاختار دونيتسك")
    put("dynamo kyiv", "دينامو كييف")
    put("sparta prague", "سبارتا براغ")
    put("slavia prague", "سلافيا براغ")
    put("red star belgrade", "النجم الأحمر")
    put("dinamo zagreb", "دينامو زغرب")
    put("olympiacos", "أولمبياكوس")
    put("paok", "باوك")
    put("panathinaikos", "باناثينايكوس")
    put("aek athens", "آيك أثينا")
    put("young boys", "يانغ بويز")
    put("basel", "بازل")
    put("fc copenhagen", "كوبنهاغن")
    put("fc midtjylland", "ميتيلاند")
    put("bodo/glimt", "بودو/غليمت")
    put("malmo ff", "مالمو")
    put("qarabag", "قره باغ")
    put("ferencvaros", "فرينكفاروزي")
    put("slovan bratislava", "سلوفان براتيسلافا")
    put("inter miami", "إنتر ميامي")
    put("inter miami cf", "إنتر ميامي")
    put("la galaxy", "لوس أنجلوس غالاكسي")
    put("lafc", "لوس أنجلوس إف سي")
    put("flamengo", "فلامنغو")
    put("palmeiras", "بالميراس")
    put("botafogo", "بوتافوغو")
    put("sao paulo", "ساو باولو")
    put("corinthians", "كورينثيانز")
    put("river plate", "ريفر بليت")
    put("boca juniors", "بوكا جونيورز")

    // National Teams
    put("saudi arabia", "السعودية")
    put("egypt", "مصر")
    put("morocco", "المغرب")
    put("algeria", "الجزائر")
    put("tunisia", "تونس")
    put("qatar", "قطر")
    put("united arab emirates", "الإمارات")
    put("uae", "الإمارات")
    put("iraq", "العراق")
    put("jordan", "الأردن")
    put("oman", "عُمان")
    put("bahrain", "البحرين")
    put("kuwait", "الكويت")
    put("syria", "سوريا")
    put("lebanon", "لبنان")
    put("palestine", "فلسطين")
    put("libya", "ليبيا")
    put("sudan", "السودان")
    put("yemen", "اليمن")
    put("mauritania", "موريتانيا")
    put("argentina", "الأرجنتين")
    put("brazil", "البرازيل")
    put("france", "فرنسا")
    put("spain", "إسبانيا")
    put("england", "إنجلترا")
    put("germany", "ألمانيا")
    put("italy", "إيطاليا")
    put("portugal", "البرتغال")
    put("netherlands", "هولندا")
    put("belgium", "بلجيكا")
    put("croatia", "كرواتيا")
    put("switzerland", "سويسرا")
    put("denmark", "الدنمارك")
    put("austria", "النمسا")
    put("turkey", "تركيا")
    put("poland", "بولندا")
    put("scotland", "إسكتلندا")
    put("wales", "ويلز")
    put("ireland", "أيرلندا")
    put("norway", "النرويج")
    put("sweden", "السويد")
    put("uruguay", "أوروغواي")
    put("colombia", "كولومبيا")
    put("chile", "تشيلي")
    put("ecuador", "الإكوادور")
    put("mexico", "المكسيك")
    put("united states", "الولايات المتحدة")
    put("usa", "الولايات المتحدة")
    put("canada", "كندا")
    put("japan", "اليابان")
    put("south korea", "كوريا الجنوبية")
    put("australia", "أستراليا")
    put("iran", "إيران")
    put("senegal", "السنغال")
    put("nigeria", "نيجيريا")
    put("ivory coast", "ساحل العاج")
    put("cote d'ivoire", "ساحل العاج")
    put("cameroon", "الكاميرون")
    put("ghana", "غانا")
    put("south africa", "جنوب أفريقيا")
    put("new zealand", "نيوزيلندا")
    put("philippines", "الفلبين")

    // Additional European, Asian & Arab Clubs
    put("villarreal cf", "فياريال")
    put("ssc napoli", "نابولي")
    put("napoli ssc", "نابولي")
    put("bayer 04 leverkusen", "باير ليفركوزن")
    put("b. leverkusen", "باير ليفركوزن")
    put("fc schalke 04", "شالكه")
    put("schalke 04", "شالكه")
    put("schalke", "شالكه")
    put("hannover 96", "هانوفر")
    put("sv darmstadt 98", "دارمشتات")
    put("darmstadt 98", "دارمشتات")
    put("darmstadt", "دارمشتات")
    put("sc paderborn 07", "بادربورن")
    put("paderborn 07", "بادربورن")
    put("paderborn", "بادربورن")
    put("fortuna dusseldorf", "فورتونا دوسلدورف")
    put("fortuna dusseldorf 1895", "فورتونا دوسلدورف")
    put("tsv 1860 munich", "ميونخ")
    put("1860 munich", "ميونخ")
    put("1. fc nurnberg", "نورنبرغ")
    put("fc nurnberg", "نورنبرغ")
    put("nurnberg", "نورنبرغ")
    put("1. fc kaiserslautern", "كايزرسلاوترن")
    put("kaiserslautern", "كايزرسلاوترن")
    put("1. fc magdeburg", "ماغديبورغ")
    put("magdeburg", "ماغديبورغ")
    put("karlsruher sc", "كارلسروه")
    put("hertha bsc", "هيرتا برلين")
    put("hertha berlin", "هيرتا برلين")
    put("fsv mainz 05", "ماينز")
    put("mainz 05", "ماينز")
    put("b. dortmund", "بوروسيا دورتموند")
    put("borussia m'gladbach", "بوروسيا مونشنغلادباخ")
    put("man. city", "مانشستر سيتي")
    put("man. united", "مانشستر يونايتد")
    put("man. utd", "مانشستر يونايتد")
    put("nott'm forest", "نوتنغهام فورست")
    put("atl. madrid", "أتلتيكو مدريد")
    put("atletico de madrid", "أتلتيكو مدريد")
    put("ath bilbao", "أتلتيك بيلباو")
    put("athletic club bilbao", "أتلتيك بيلباو")
    put("deportivo la coruna", "ديبورتيفو لا كورونيا")
    put("cd leganes", "ليغانيس")
    put("rcd espanyol", "إسبانيول")
    put("rc strasbourg alsace", "ستراسبورغ")
    put("rc strasbourg", "ستراسبورغ")
    put("como 1907", "كومو")
    put("parma calcio 1913", "بارما")
    put("us cremonese", "كريمونيزي")
    put("hellas verona fc", "هيلاس فيرونا")
    put("torino fc", "تورينو")
    put("al ahli saudi fc", "الأهلي السعودي")
    put("al-ahli saudi fc", "الأهلي السعودي")
    put("al hilal sfc", "الهلال")
    put("al-hilal sfc", "الهلال")
    put("al nassr fc", "النصر")
    put("al-nassr fc", "النصر")
    put("al ittihad club", "الاتحاد")
    put("al-ettifaq fc", "الاتفاق")
    put("al-taawoun fc", "التعاون")
    put("al-ahly sc", "الأهلي المصري")
    put("al ahly sc", "الأهلي المصري")
    put("tsg 1899 hoffenheim", "هوفنهايم")
    put("club brugge kv", "كلوب بروج")
    put("sk sturm graz", "شتورم غراتس")
    put("fk bodo/glimt", "بودو/غليمت")
    put("crvena zvezda", "النجم الأحمر")
    put("gnk dinamo zagreb", "دينامو زغرب")
    put("bsc young boys", "يانغ بويز")
    put("ac sparta prague", "سبارتا براغ")
    put("sk slavia prague", "سلافيا براغ")
    put("fc salzburg", "سالزبورغ")
    put("girona fc", "جيرونا")
    put("stade brestois 29", "بريست")
    put("bologna fc 1909", "بولونيا")
    put("atalanta bc", "أتالانتا")
    put("real betis balompie", "ريال بيتيس")
    put("celta de vigo", "سيلتا فيغو")
    put("pafos", "بافوس")
    put("kairat", "كايرات")
    put("kairat almaty", "كايرات ألماتي")
    put("qatar sc", "نادي قطر")
    put("al wakrah", "الوكرة")
    put("al arabi", "العربي")
    put("al khor", "الخور")
    put("al shahania", "الشحانية")
    put("al ahly", "الأهلي")
    put("al wahda", "الوحدة")
    put("al nasr", "النصر الإماراتي")
    put("sharjah", "الشارقة")
    put("al sharjah", "الشارقة")
    put("shabab al ahli dubai", "شباب الأهلي")
    put("persepolis", "برسبوليس")
    put("esteghlal", "استقلال طهران")
    put("tractor", "تراكتور")
    put("sepahan", "سباهان")
    put("pakhtakor", "باختاكور")
    put("nasaf", "ناساف")
    put("al shorta", "الشرطة")
    put("al quwa al jawiya", "القوة الجوية")
    put("vissel kobe", "فيسيل كوبي")
    put("yokohama f. marinos", "يوكوهاما مارينوس")
    put("kawasaki frontale", "كاواساكي فرونتال")
    put("ulsan hd", "أولسان")
    put("pohang steelers", "بوهانغ ستيلرز")
    put("gwangju fc", "غوانغجو")
    put("shanghai port", "شنغهاي بورت")
    put("shanghai shenhua", "شنغهاي شينهوا")
    put("shandong taishan", "شاندونغ تايشان")
    put("johor darul ta'zim", "جوهور دار التعظيم")
    put("buriram united", "بوريرام يونايتد")
  }

  private val wordReplacements: Map<String, String> = mapOf(
    "real" to "ريال",
    "united" to "يونايتد",
    "city" to "سيتي",
    "town" to "تاون",
    "rovers" to "روفرز",
    "wanderers" to "واندررز",
    "athletic" to "أتلتيك",
    "atletico" to "أتلتيكو",
    "sporting" to "سبورتينغ",
    "olympic" to "أولمبيك",
    "olympique" to "أولمبيك",
    "dynamo" to "دينامو",
    "sparta" to "سبارتا",
    "slavia" to "سلافيا",
    "inter" to "إنتر",
    "club" to "كلوب",
    "union" to "يونيون",
    "saint" to "سانت",
    "st." to "سانت",
    "san" to "سان",
    "deportivo" to "ديبورتيفو",
    "racing" to "راسينغ",
    "royal" to "رويال",
    "national" to "ناسيونال",
    "youth" to "الشباب",
    "women" to "سيدات",
    "women's" to "السيدات",
    "league" to "الدوري",
    "phase" to "مرحلة",
    "stage" to "مرحلة",
    "knockout" to "خروج المغلوب",
    "round" to "دور",
    "playoff" to "الملحق",
    "playoffs" to "الملحق",
    "qualifying" to "التصفيات",
    "qualification" to "التصفيات",
    "qualifier" to "تصفيات",
    "qualifiers" to "تصفيات",
    "regular" to "المنتظم",
    "season" to "الموسم",
    "group" to "المجموعة",
    "groups" to "المجموعات",
    "conference" to "القسم",
    "europa" to "أوروبا",
    "europe" to "أوروبا",
    "european" to "الأوروبية",
    "world" to "العالم",
    "asia" to "آسيا",
    "asian" to "آسيا",
    "africa" to "أفريقيا",
    "african" to "أفريقيا",
    "america" to "أمريكا",
    "american" to "الأمريكية",
    "arab" to "العربية",
    "elite" to "النخبة",
    "championship" to "البطولة",
    "premiership" to "الدوري الممتاز",
    "challenge" to "التحدي",
    "federation" to "الاتحاد",
    "confederation" to "الكونفدرالية",
    "continental" to "القارية",
    "final" to "النهائي",
    "semifinal" to "نصف النهائي",
    "semifinals" to "نصف النهائي",
    "quarterfinal" to "ربع النهائي",
    "quarterfinals" to "ربع النهائي",
    "first" to "الأول",
    "second" to "الثاني",
    "third" to "الثالث",
    "fourth" to "الرابع",
    "fifth" to "الخامس",
    "leg" to "جولة",
    "north" to "الشمال",
    "south" to "الجنوب",
    "east" to "الشرق",
    "west" to "الغرب",
    "eastern" to "الشرقي",
    "western" to "الغربي",
    "advance" to "تأهل",
    "advances" to "يتأهل",
    "relegation" to "الهبوط",
    "promotion" to "الصعود",
    "cup" to "كأس",
    "super" to "سوبر",
    "champions" to "الأبطال",
    "premier" to "الممتاز",
    "division" to "الدرجة",
    "stadium" to "ملعب",
    "arena" to "ساحة",
    "park" to "بارك",
    "field" to "فيلد",
    "london" to "لندن",
    "madrid" to "مدريد",
    "barcelona" to "برشلونة",
    "manchester" to "مانشستر",
    "liverpool" to "ليفربول",
    "paris" to "باريس",
    "rome" to "روما",
    "milan" to "ميلان",
    "turin" to "تورينو",
    "munich" to "ميونخ",
    "berlin" to "برلين",
    "riyadh" to "الرياض",
    "jeddah" to "جدة",
    "dammam" to "الدمام",
    "khobar" to "الخبر",
    "cairo" to "القاهرة",
    "alexandria" to "الإسكندرية",
    "doha" to "الدوحة",
    "dubai" to "دبي",
    "abu" to "أبو",
    "dhabi" to "ظبي",
    "casablanca" to "الدار البيضاء",
    "rabat" to "الرباط",
    "tunis" to "تونس",
    "algiers" to "الجزائر",
    "lisbon" to "لشبونة",
    "porto" to "بورتو",
    "amsterdam" to "أمستردام",
    "istanbul" to "إسطنبول",
    "seville" to "إشبيلية",
    "naples" to "نابولي",
    "florence" to "فلورنسا",
    "dortmund" to "دورتموند",
    "frankfurt" to "فرانكفورت",
    "lyon" to "ليون",
    "marseille" to "مارسيليا",
    "england" to "إنجلترا",
    "spain" to "إسبانيا",
    "italy" to "إيطاليا",
    "germany" to "ألمانيا",
    "france" to "فرنسا",
    "portugal" to "البرتغال",
    "netherlands" to "هولندا",
    "turkey" to "تركيا",
    "saudi" to "السعودية",
    "arabia" to "العربية",
    "egypt" to "مصر",
    "morocco" to "المغرب",
  )

  private val locationDictionary: Map<String, String> = mapOf(
    "santiago bernabeu" to "سانتياغو برنابيو",
    "estadio santiago bernabeu" to "ملعب سانتياغو برنابيو",
    "camp nou" to "كامب نو",
    "spotify camp nou" to "سبوتيفاي كامب نو",
    "estadi olimpic lluis companys" to "ملعب لويس كومبانيس الأولمبي",
    "riyadh air metropolitano" to "طيران الرياض ميتروبوليتانو",
    "civitas metropolitano" to "سيفيتاس ميتروبوليتانو",
    "estadio metropolitano" to "ملعب ميتروبوليتانو",
    "anfield" to "أنفيلد",
    "old trafford" to "أولد ترافورد",
    "etihad stadium" to "ملعب الاتحاد",
    "emirates stadium" to "ملعب الإمارات",
    "stamford bridge" to "ستامفورد بريدج",
    "tottenham hotspur stadium" to "ملعب توتنهام هوتسبير",
    "st. james' park" to "سانت جيمس بارك",
    "villa park" to "فيلا بارك",
    "london stadium" to "ملعب لندن الأولمبي",
    "goodison park" to "غوديسون بارك",
    "san siro" to "سان سيرو",
    "giuseppe meazza" to "جوزيبي مياتسا",
    "stade de france" to "ملعب فرنسا",
    "parc des princes" to "حديقة الأمراء",
    "orange velodrome" to "ملعب فيلودروم",
    "allianz arena" to "أليانز أرينا",
    "signal iduna park" to "سيغنال إيدونا بارك",
    "bayarena" to "باي أرينا",
    "deutsche bank park" to "دويتشه بنك بارك",
    "allianz stadium" to "ملعب أليانز",
    "stadio olimpico" to "ملعب الأولمبيكو",
    "stadio diego armando maradona" to "ملعب دييغو أرماندو مارادونا",
    "estadio da luz" to "ملعب النور",
    "estadio do dragao" to "ملعب التنين",
    "johan cruijff arena" to "ملعب يوهان كرويف",
    "kingdom arena" to "المملكة أرينا",
    "al-awwal park" to "الأول بارك",
    "al awwal park" to "الأول بارك",
    "king abdullah sports city" to "مدينة الملك عبدالله الرياضية",
    "prince faisal bin fahd stadium" to "ملعب الأمير فيصل بن فهد",
    "prince abdullah al faisal stadium" to "ملعب الأمير عبدالله الفيصل",
    "cairo international stadium" to "ستاد القاهرة الدولي",
    "lusail stadium" to "ملعب لوسيل",
    "wembley stadium" to "ملعب ويمبلي",
    "wembley" to "ويمبلي",
  )

  private val personNameDictionary: Map<String, String> = mapOf(
    "mohamed salah" to "محمد صلاح",
    "muhammad salah" to "محمد صلاح",
    "salah" to "صلاح",
    "omar marmoush" to "عمر مرموش",
    "marmoush" to "مرموش",
    "riyad mahrez" to "رياض محرز",
    "mahrez" to "محرز",
    "achraf hakimi" to "أشرف حكيمي",
    "hakimi" to "حكيمي",
    "noussair mazraoui" to "نصير مزراوي",
    "mazraoui" to "مزراوي",
    "hakim ziyech" to "حكيم زياش",
    "ziyech" to "زياش",
    "yassine bounou" to "ياسين بونو",
    "bounou" to "بونو",
    "salem al-dawsari" to "سالم الدوسري",
    "salem al dawsari" to "سالم الدوسري",
    "kylian mbappe" to "كيليان مبابي",
    "mbappe" to "مبابي",
    "ousmane dembele" to "عثمان ديمبيلي",
    "dembele" to "ديمبيلي",
    "jules kounde" to "جول كوندي",
    "kounde" to "كوندي",
    "lamine yamal" to "لامين يامال",
    "yamal" to "يامال",
    "jude bellingham" to "جود بيلينغهام",
    "bellingham" to "بيلينغهام",
    "vinicius junior" to "فينيسيوس جونيور",
    "vinicius jr" to "فينيسيوس جونيور",
    "vinicius" to "فينيسيوس",
    "rodrygo" to "رودريغو",
    "federico valverde" to "فيديريكو فالفيردي",
    "valverde" to "فالفيردي",
    "thibaut courtois" to "تيبو كورتوا",
    "courtois" to "كورتوا",
    "antonio rudiger" to "أنطونيو روديغر",
    "rudiger" to "روديغر",
    "aurelien tchouameni" to "أوريلين تشواميني",
    "tchouameni" to "تشواميني",
    "eduardo camavinga" to "إدواردو كامافينغا",
    "camavinga" to "كامافينغا",
    "robert lewandowski" to "روبرت ليفاندوفسكي",
    "lewandowski" to "ليفاندوفسكي",
    "raphinha" to "رافينيا",
    "pedri" to "بيدري",
    "gavi" to "غافي",
    "dani olmo" to "داني أولمو",
    "pau cubarsi" to "باو كوبارسي",
    "alejandro balde" to "أليخاندرو بالدي",
    "frenkie de jong" to "فرينكي دي يونغ",
    "de jong" to "دي يونغ",
    "virgil van dijk" to "فيرجيل فان دايك",
    "van dijk" to "فان دايك",
    "kevin de bruyne" to "كيفين دي بروين",
    "de bruyne" to "دي بروين",
    "erling haaland" to "إيرلينغ هالاند",
    "haaland" to "هالاند",
    "phil foden" to "فيل فودين",
    "foden" to "فودين",
    "cole palmer" to "كول بالمر",
    "palmer" to "بالمر",
    "bukayo saka" to "بوكايو ساكا",
    "saka" to "ساكا",
    "declan rice" to "ديكلان رايس",
    "rice" to "رايس",
    "martin odegaard" to "مارتن أوديغارد",
    "odegaard" to "أوديغارد",
    "william saliba" to "ويليام ساليبا",
    "saliba" to "ساليبا",
    "david raya" to "ديفيد رايا",
    "harry kane" to "هاري كين",
    "kane" to "كين",
    "jamal musiala" to "جمال موسيالا",
    "musiala" to "موسيالا",
    "florian wirtz" to "فلوريان فيرتز",
    "wirtz" to "فيرتز",
    "joshua kimmich" to "جوشوا كيميش",
    "kimmich" to "كيميش",
    "cristiano ronaldo" to "كريستيانو رونالدو",
    "ronaldo" to "رونالدو",
    "lionel messi" to "ليونيل ميسي",
    "messi" to "ميسي",
    "neymar" to "نيمار",
    "karim benzema" to "كريم بنزيما",
    "benzema" to "بنزيما",
    "luka modric" to "لوكا مودريتش",
    "modric" to "مودريتش",
    "bruno fernandes" to "برونو فيرنانديز",
    "fernandes" to "فيرنانديز",
    "marcus rashford" to "ماركوس راشفورد",
    "heung-min son" to "هيونغ مين سون",
    "son heung-min" to "سون هيونغ مين",
    "alisson" to "أليسون",
    "ederson" to "إيدرسون",
    "gianluigi donnarumma" to "جيانلويجي دوناروما",
    "donnarumma" to "دوناروما",
    "manuel neuer" to "مانويل نوير",
    "lautaro martinez" to "لاوتارو مارتينيز",
    "julian alvarez" to "جوليان ألفاريز",
    "alexis mac allister" to "أليكسيس ماك أليستر",
    "trent alexander-arnold" to "ترينت ألكسندر أرنولد",
    "alexander-arnold" to "ألكسندر أرنولد",
    "enzo fernandez" to "إنزو فرنانديز",
    "moises caicedo" to "مويسيس كايسيدو",
    "alexander isak" to "ألكسندر إيزاك",
    "viktor gyokeres" to "فيكتور غيوكيريس",
    "michael olise" to "مايكل أوليز",
    "bernardo silva" to "برناردو سيلفا",
    "ruben dias" to "روبن دياز",
    "rodrigo" to "رودريغو",
    "rodri" to "رودري",
  )

  private val personParticleReplacements: Map<String, String> = mapOf(
    "van" to "فان",
    "de" to "دي",
    "da" to "دا",
    "do" to "دو",
    "dos" to "دوس",
    "das" to "داس",
    "del" to "دل",
    "di" to "دي",
    "ben" to "بن",
    "bin" to "بن",
    "ibn" to "بن",
    "ait" to "آيت",
    "ou" to "أو",
    "la" to "لا",
    "le" to "لو",
    "el" to "ال",
    "al" to "ال",
    "mac" to "ماك",
    "mc" to "ماك",
    "jr" to "جونيور",
    "jr." to "جونيور",
  )

  private val ignoredClubTokens = setOf(
    "fc", "f.c.", "cf", "c.f.", "sc", "s.c.", "ac", "a.c.", "afc", "sfc", "rc", "rcd", "cd",
    "ud", "sd", "fk", "sk", "bk", "if", "ik", "sv", "tsv", "bv", "bvb", "rb", "tsg", "vfb",
    "vfl", "fsv", "ogc", "losc", "as", "ss", "ssc", "us", "ca", "bc", "kv", "osc", "bsc", "ksc",
    "nk", "gnk", "hnk", "krc", "kaa", "rs", "cr", "mc", "usm", "js", "es", "sl", "gd", "ec", "se",
    "sg", "spvgg", "sfc", "sa", "sad", "srl", "spa", "ag", "gmbh", "ev", "e.v.", "club", "de",
    "calcio", "balompie", "futebol", "clube", "ksa", "uae", "egy", "eng", "esp", "ita", "ger",
    "fra", "1.", "2.", "04", "05", "06", "07", "08", "09", "10", "29", "96", "98", "99",
    "1846", "1860", "1892", "1893", "1894", "1895", "1896", "1899", "1900", "1904", "1907",
    "1909", "1910", "1913", "1920",
  )

  fun sanitizeTeamDisplayName(rawName: String): String {
    val noBrackets = rawName
      .replace(PARENS_BRACKETS_REGEX, " ")
      .replace(UNMATCHED_BRACKET_REGEX, " ")
      .replace(LEADING_DIVISION_NUMBER_REGEX, "")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
    val noDigits = noBrackets
      .replace(DIGITS_ANYWHERE_REGEX, " ")
      .replace(TRAILING_SHORT_DIGITS_REGEX, "")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
      .trim('-', '•', '.', ':', '/')
      .trim()
    return if (noDigits.isNotBlank()) noDigits else "فريق"
  }

  private fun cleanTeamSource(rawName: String): String {
    return rawName
      .replace(PARENS_BRACKETS_REGEX, " ")
      .replace(UNMATCHED_BRACKET_REGEX, " ")
      .replace(LEADING_DIVISION_NUMBER_REGEX, "")
      .split(WHITESPACE_REGEX)
      .filter { token ->
        val trimmed = token.trim(',', '.', '/', '-')
        trimmed.isNotEmpty() && !NUMERIC_TOKEN_REGEX.matches(trimmed)
      }
      .joinToString(" ")
      .trim()
  }

  fun translateTeamName(rawName: String, shortDisplayName: String?): String {
    val cacheKey = if (shortDisplayName.isNullOrBlank()) rawName else "$rawName|$shortDisplayName"
    teamCache[cacheKey]?.let { return it }

    if (containsArabic(rawName)) {
      val cleanArabic = sanitizeTeamDisplayName(rawName)
      if (teamCache.size >= MAX_CACHE_ENTRIES) teamCache.clear()
      teamCache[cacheKey] = cleanArabic
      return cleanArabic
    }

    val cleanedRaw = cleanTeamSource(rawName)
    val cleanedShort = shortDisplayName?.takeIf { it.isNotBlank() }?.let(::cleanTeamSource)

    val normRaw = normalizeKey(rawName)
    val normCleanedRaw = normalizeKey(cleanedRaw)
    val normShort = shortDisplayName?.takeIf { it.isNotBlank() }?.let(::normalizeKey)
    val normCleanedShort = cleanedShort?.takeIf { it.isNotBlank() }?.let(::normalizeKey)

    val dictionaryHit = teamDictionary[normRaw]
      ?: teamDictionary[normCleanedRaw]
      ?: normShort?.let { teamDictionary[it] }
      ?: normCleanedShort?.let { teamDictionary[it] }
      ?: stripClubTokensAndLookup(normRaw)
      ?: stripClubTokensAndLookup(normCleanedRaw)
      ?: normShort?.let(::stripClubTokensAndLookup)
      ?: normCleanedShort?.let(::stripClubTokensAndLookup)

    val fallbackCandidate = cleanedShort?.takeIf { it.isNotBlank() }
      ?: cleanedRaw.takeIf { it.isNotBlank() }
      ?: shortDisplayName?.takeIf { it.isNotBlank() }
      ?: rawName

    val resolved = sanitizeTeamDisplayName(
      dictionaryHit ?: toArabicText(fallbackCandidate, stripClubCodes = true),
    )

    if (teamCache.size >= MAX_CACHE_ENTRIES) teamCache.clear()
    teamCache[cacheKey] = resolved
    return resolved
  }

  private fun stripClubTokensAndLookup(normalizedName: String): String? {
    val stripped = normalizedName
      .split(WHITESPACE_REGEX)
      .filter { token ->
        val clean = token.trim(',', '.', '/', '-')
        clean.isNotBlank() && clean !in ignoredClubTokens && !NUMERIC_TOKEN_REGEX.matches(clean)
      }
      .joinToString(" ")
    if (stripped.isBlank() || stripped == normalizedName) return null
    return teamDictionary[stripped]
  }

  fun cleanLeagueSourceName(rawName: String): String {
    cleanLeagueCache[rawName]?.let { return it }
    val cleaned = stripDiacritics(rawName)
      .replace(PARENS_BRACKETS_REGEX, " ")
      .replace(UNMATCHED_BRACKET_REGEX, " ")
      .replace(LEAGUE_STAGE_SUFFIX_REGEX, "")
      .replace(LEAGUE_SEASON_YEAR_REGEX, " ")
      .replace(LEAGUE_SPONSOR_REGEX, " ")
      .replace(LEADING_DIVISION_NUMBER_REGEX, "")
      .split(WHITESPACE_REGEX)
      .filter { token ->
        val clean = token.trim(',', '.', '/', '-')
        clean.isNotEmpty() && !NUMERIC_TOKEN_REGEX.matches(clean)
      }
      .joinToString(" ")
      .replace(TRAILING_SEPARATOR_REGEX, "")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
    if (cleanLeagueCache.size >= MAX_CACHE_ENTRIES) cleanLeagueCache.clear()
    cleanLeagueCache[rawName] = cleaned
    return cleaned
  }

  fun translateLeagueNameFallback(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isBlank()) return "بطولة كرة قدم"
    if (containsArabic(trimmed)) {
      return sanitizeTeamDisplayName(trimmed).takeIf { it != "فريق" } ?: "بطولة كرة قدم"
    }

    val cleaned = cleanLeagueSourceName(trimmed)
    val lowerClean = cleaned.lowercase()
    if (cleaned.isBlank() ||
      lowerClean == "all" ||
      lowerClean == "soccer" ||
      lowerClean.startsWith("espn.") ||
      lowerClean == "league phase" ||
      lowerClean == "league stage" ||
      lowerClean == "league-phase"
    ) {
      return "بطولة كرة قدم"
    }

    val translated = toArabicText(cleaned, stripClubCodes = true)
      .replace(PARENS_BRACKETS_REGEX, " ")
      .replace(UNMATCHED_BRACKET_REGEX, " ")
      .replace(DIGITS_ANYWHERE_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
    return if (translated.isBlank() || translated.contains("ليغويفاس")) {
      "بطولة كرة قدم"
    } else {
      translated
    }
  }

  fun translatePersonName(rawName: String): String {
    val trimmed = rawName
      .replace(PARENS_BRACKETS_REGEX, " ")
      .replace(UNMATCHED_BRACKET_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
    if (trimmed.isBlank()) return ""
    if (containsArabic(trimmed)) {
      return trimmed.replace(DIGITS_ANYWHERE_REGEX, "").replace(WHITESPACE_REGEX, " ").trim()
    }
    personCache[trimmed]?.let { return it }

    val normalizedFull = normalizeKey(trimmed)
    personNameDictionary[normalizedFull]?.let { hit ->
      if (personCache.size >= MAX_CACHE_ENTRIES) personCache.clear()
      personCache[trimmed] = hit
      return hit
    }

    // Split hyphens cleanly so compound names like "Alexander-Arnold" translate word-by-word
    val cleanedTokens = trimmed
      .replace(AL_EL_PREFIX_REGEX, "ال")
      .replace('-', ' ')
      .split(WHITESPACE_REGEX)
      .filter { it.isNotBlank() && !NUMERIC_TOKEN_REGEX.matches(it.trim(',', '.', '#')) }

    val translatedTokens = mutableListOf<String>()
    var idx = 0
    while (idx < cleanedTokens.size) {
      val token = cleanedTokens[idx]
      val normToken = normalizeKey(token).trim(',', '.', '(', ')', '#')
      if (normToken.isEmpty() || NUMERIC_TOKEN_REGEX.matches(normToken)) {
        idx++
        continue
      }
      // Check two-word combination (e.g., "van dijk", "de bruyne", "de jong")
      val nextToken = cleanedTokens.getOrNull(idx + 1)
      if (nextToken != null) {
        val twoWordKey = "$normToken ${normalizeKey(nextToken).trim(',', '.', '(', ')', '#')}"
        val twoWordHit = personNameDictionary[twoWordKey]
        if (twoWordHit != null) {
          translatedTokens += twoWordHit
          idx += 2
          continue
        }
      }
      when {
        normToken in personNameDictionary -> translatedTokens += personNameDictionary.getValue(normToken)
        normToken in personParticleReplacements -> translatedTokens += personParticleReplacements.getValue(normToken)
        !containsLatin(token) -> {
          val noNums = token.replace(DIGITS_ANYWHERE_REGEX, "").trim()
          if (noNums.isNotEmpty()) translatedTokens += noNums
        }
        token.length == 2 && token[1] == '.' && token[0].isLetter() -> {
          // Preserve single-letter initial as concise Arabic initial only when needed
          translatedTokens += "${transliterateWord(token[0].toString())}."
        }
        else -> {
          val accentedEnding = hasPronouncedTrailingAccent(token)
          translatedTokens += transliterateWord(token, preserveTrailingAccent = accentedEnding)
        }
      }
      idx++
    }

    val resolved = translatedTokens.joinToString(" ").ifBlank { trimmed }
    if (personCache.size >= MAX_CACHE_ENTRIES) personCache.clear()
    personCache[trimmed] = resolved
    return resolved
  }

  private fun hasPronouncedTrailingAccent(token: String): Boolean {
    val clean = token.trimEnd(',', '.', ')', ' ')
    val last = clean.lastOrNull() ?: return false
    return last in charArrayOf('é', 'è', 'ê', 'ë', 'á', 'à', 'í', 'ì', 'ó', 'ò', 'ú', 'ù', 'É', 'È')
  }

  fun translateLocation(rawName: String?): String? {
    val trimmed = rawName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (containsArabic(trimmed)) return trimmed
    val norm = normalizeKey(trimmed)
    locationDictionary[norm]?.let { return it }
    wordReplacements[norm]?.let { return it }
    return toArabicText(trimmed, stripClubCodes = false)
  }

  fun toArabicText(input: String, stripClubCodes: Boolean): String {
    if (input.isBlank() || containsArabic(input)) return input
    val cacheKey = "${if (stripClubCodes) '1' else '0'}|$input"
    textCache[cacheKey]?.let { return it }

    val preCleaned = if (stripClubCodes) {
      stripDiacritics(input)
        .replace(PARENS_BRACKETS_REGEX, " ")
        .replace(UNMATCHED_BRACKET_REGEX, " ")
        .replace(AL_EL_PREFIX_REGEX, "ال")
    } else {
      stripDiacritics(input)
        .replace(AL_EL_PREFIX_REGEX, "ال")
    }

    // Split whitespace and hyphens so dashed slugs or compound terms never mash into one word
    val tokens = preCleaned
      .replace('-', ' ')
      .split(WHITESPACE_REGEX)
      .filter { it.isNotBlank() }
    val translated = tokens.mapNotNull { token ->
      val lower = token.lowercase().trim(',', '.', '(', ')', '[', ']')
      if (lower.isEmpty()) return@mapNotNull null
      if (stripClubCodes && (lower in ignoredClubTokens || NUMERIC_TOKEN_REGEX.matches(lower))) {
        return@mapNotNull null
      }
      if (lower.all { it.isDigit() || it == '-' || it == '/' }) {
        return@mapNotNull if (stripClubCodes) null else token
      }
      if (!containsLatin(token)) {
        return@mapNotNull if (stripClubCodes) {
          token.replace(DIGITS_ANYWHERE_REGEX, "").takeIf { it.isNotBlank() }
        } else {
          token
        }
      }
      teamDictionary[lower]?.let { return@mapNotNull it }
      wordReplacements[lower]?.let { return@mapNotNull it }

      // Handle initial like "K." or "M."
      if (token.length == 2 && token[1] == '.' && token[0].isLetter()) {
        return@mapNotNull "${transliterateWord(token[0].toString())}."
      }

      val rawTranslit = transliterateWord(token)
      if (stripClubCodes) {
        rawTranslit.replace(DIGITS_ANYWHERE_REGEX, "").takeIf { it.isNotBlank() }
      } else {
        rawTranslit
      }
    }

    val result = translated.joinToString(" ").ifBlank {
      if (stripClubCodes) "" else input
    }
    if (textCache.size >= MAX_CACHE_ENTRIES) textCache.clear()
    textCache[cacheKey] = result
    return result
  }

  private fun transliterateWord(
    word: String,
    preserveTrailingAccent: Boolean = false,
  ): String {
    // Preserve any existing Arabic prefix like "ال"
    var prefix = ""
    var rest = word
    if (word.startsWith("ال") && word.length > 2) {
      prefix = "ال"
      rest = word.substring(2)
    }

    val s = stripDiacritics(rest).lowercase()
    val sb = StringBuilder(prefix)
    var i = 0
    while (i < s.length) {
      when {
        s.startsWith("sch", i) -> { sb.append("ش"); i += 3 }
        s.startsWith("tion", i) -> { sb.append("شن"); i += 4 }
        s.startsWith("sion", i) -> { sb.append("جن"); i += 4 }
        s.startsWith("ough", i) -> { sb.append("و"); i += 4 }
        s.startsWith("igh", i) -> { sb.append("اي"); i += 3 }
        s.startsWith("sh", i) -> { sb.append("ش"); i += 2 }
        s.startsWith("ch", i) -> { sb.append("تش"); i += 2 }
        s.startsWith("th", i) -> { sb.append("ث"); i += 2 }
        s.startsWith("kh", i) -> { sb.append("خ"); i += 2 }
        s.startsWith("gh", i) -> { sb.append("غ"); i += 2 }
        s.startsWith("ph", i) -> { sb.append("ف"); i += 2 }
        s.startsWith("qu", i) -> { sb.append("كو"); i += 2 }
        s.startsWith("ck", i) -> { sb.append("ك"); i += 2 }
        s.startsWith("oo", i) -> { sb.append("و"); i += 2 }
        s.startsWith("ou", i) -> { sb.append("و"); i += 2 }
        s.startsWith("ee", i) -> { sb.append("ي"); i += 2 }
        s.startsWith("ea", i) -> { sb.append("ي"); i += 2 }
        s.startsWith("ai", i) || s.startsWith("ay", i) -> { sb.append("اي"); i += 2 }
        s.startsWith("ei", i) || s.startsWith("ey", i) -> { sb.append("ي"); i += 2 }
        s.startsWith("au", i) || s.startsWith("aw", i) -> { sb.append("و"); i += 2 }
        s.startsWith("ng", i) -> { sb.append("نغ"); i += 2 }
        s.startsWith("zh", i) -> { sb.append("ج"); i += 2 }
        s.startsWith("dj", i) -> { sb.append("ج"); i += 2 }
        else -> {
          val c = s[i]
          val next = s.getOrNull(i + 1)
          // Collapse double identical consonants (e.g. ll, tt, rr, ss, nn)
          if (next == c && c in "bcdfgklmnprstvz") {
            i += 1
            continue
          }
          when (c) {
            'a' -> if (i == 0) sb.append("أ") else sb.append("ا")
            'b' -> sb.append("ب")
            'c' -> if (next == 'e' || next == 'i' || next == 'y') sb.append("س") else sb.append("ك")
            'd' -> sb.append("د")
            'e' -> if (i == 0) sb.append("إ") else if (i == s.lastIndex && s.length > 2 && !preserveTrailingAccent) { /* silent trailing e */ } else sb.append("ي")
            'f' -> sb.append("ف")
            'g' -> sb.append("غ")
            'h' -> sb.append("ه")
            'i' -> if (i == 0) sb.append("إ") else sb.append("ي")
            'j' -> sb.append("ج")
            'k' -> sb.append("ك")
            'l' -> sb.append("ل")
            'm' -> sb.append("م")
            'n' -> sb.append("ن")
            'o' -> if (i == 0) sb.append("أو") else sb.append("و")
            'p' -> sb.append("ب")
            'q' -> sb.append("ك")
            'r' -> sb.append("ر")
            's' -> sb.append("س")
            't' -> sb.append("ت")
            'u' -> if (i == 0) sb.append("أو") else sb.append("و")
            'v' -> sb.append("ف")
            'w' -> sb.append("و")
            'x' -> sb.append("كس")
            'y' -> sb.append("ي")
            'z' -> sb.append("ز")
            '-', '\'', '’' -> Unit
            else -> sb.append(c)
          }
          i += 1
        }
      }
    }
    return sb.toString()
  }

  private fun normalizeKey(raw: String): String {
    return stripDiacritics(raw)
      .lowercase()
      .replace("’", "'")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
  }

  private fun stripDiacritics(input: String): String {
    val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
    return normalized.replace(DIACRITICS_REGEX, "")
  }

  private fun containsArabic(text: String): Boolean {
    return text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }
  }

  private fun containsLatin(text: String): Boolean {
    return text.any { it in 'a'..'z' || it in 'A'..'Z' }
  }
}
