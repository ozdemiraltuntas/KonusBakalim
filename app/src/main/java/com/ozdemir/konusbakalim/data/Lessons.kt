package com.ozdemir.konusbakalim.data

/** Bir kalıbın parçası: İngilizce kısım ve Türkçe karşılığı. */
data class Part(val en: String, val tr: String)

/** Derste öğrenilen kalıp. */
data class Phrase(
    val en: String,
    val tr: String,
    val parts: List<Part>,
    val tip: String? = null
)

/** Rol yapma bölümündeki bir konuşma adımı. */
data class Turn(
    val leoEn: String,
    val leoTr: String,
    val answer: String,          // puanlamada beklenen cevap
    val hintTr: String,          // Türkçe ipucu
    val say: String = answer     // ekranda gösterilen örnek cevap
)

data class Lesson(
    val id: Int,
    val title: String,
    val role: String,
    val intro: String,
    val phrases: List<Phrase>,
    val turns: List<Turn>,
    val topic: String = "seyahat"
)

const val GREETING_EN = "Hey! Ready to practice today?"
const val GREETING_TR = "Selam! Bugün pratik yapmaya hazır mısın?"
const val OUTRO_EN = "Great job! See you in the next lesson."
const val OUTRO_TR = "Harika iş! Bir sonraki derste görüşürüz."

val TRAVEL_LESSONS: List<Lesson> = listOf(
    Lesson(
        id = 1,
        title = "Tanışma",
        role = "Leo yolculukta tanıştığın biri",
        intro = "Yolculukta ilk iş tanışmak! Bu kalıplarla kendini rahatça tanıtırsın.",
        phrases = listOf(
            Phrase(
                "Hello, my name is Can.", "Merhaba, benim adım Can.",
                listOf(Part("Hello", "Merhaba"), Part("my name is…", "benim adım…")),
                "\"name\" kelimesi \"neym\" diye okunur."
            ),
            Phrase(
                "Nice to meet you.", "Tanıştığımıza memnun oldum.",
                listOf(Part("Nice", "hoş, güzel"), Part("to meet you", "seninle tanışmak")),
                "\"meet\" uzun i ile söylenir: \"miit\"."
            ),
            Phrase(
                "I am from Turkey.", "Türkiye'denim.",
                listOf(Part("I am", "ben …im"), Part("from Turkey", "Türkiye'den")),
                "Kısaca \"I'm from Turkey\" da diyebilirsin."
            )
        ),
        turns = listOf(
            Turn(
                "Hi there! I'm Leo. What's your name?", "Selam! Ben Leo. Adın ne?",
                "My name is", "Kendi adını ekleyerek söyle:", "My name is … (adın)"
            ),
            Turn(
                "Nice to meet you! Where are you from?", "Memnun oldum! Nerelisin?",
                "I am from Turkey.", "Türkiye'den olduğunu söyle:"
            ),
            Turn(
                "Cool! Welcome to London.", "Harika! Londra'ya hoş geldin.",
                "Nice to meet you.", "Tanıştığına memnun olduğunu söyle:"
            )
        )
    ),
    Lesson(
        id = 2,
        title = "Bilet almak",
        role = "Leo bilet gişesi görevlisi",
        intro = "Tren ya da otobüs bileti alırken bu üç kalıp yeter!",
        phrases = listOf(
            Phrase(
                "I'd like a ticket to Oxford, please.", "Oxford'a bir bilet istiyorum, lütfen.",
                listOf(
                    Part("I'd like", "…istiyorum (kibar)"),
                    Part("a ticket to Oxford", "Oxford'a bir bilet"),
                    Part("please", "lütfen")
                ),
                "\"I'd like\" = \"I would like\". \"I want\" yerine bunu kullan, çok daha kibar."
            ),
            Phrase(
                "Return, please.", "Gidiş-dönüş, lütfen.",
                listOf(Part("Return", "gidiş-dönüş"), Part("please", "lütfen")),
                "İngiltere'de gidiş-dönüşe \"return\", Amerika'da \"round trip\" denir."
            ),
            Phrase(
                "Can I pay by card?", "Kartla ödeyebilir miyim?",
                listOf(Part("Can I pay", "ödeyebilir miyim"), Part("by card", "kartla")),
                "\"card\" kelimesinde r çok hafiftir: \"kaad\"."
            )
        ),
        turns = listOf(
            Turn(
                "Hello! Where would you like to go?", "Merhaba! Nereye gitmek istersiniz?",
                "I'd like a ticket to Oxford, please.", "Oxford'a bilet iste:"
            ),
            Turn(
                "Sure. One way or return?", "Tabii. Tek yön mü, gidiş-dönüş mü?",
                "Return, please.", "Gidiş-dönüş iste:"
            ),
            Turn(
                "That's twenty-five pounds.", "25 sterlin tutuyor.",
                "Can I pay by card?", "Kartla ödeyip ödeyemeyeceğini sor:"
            )
        )
    ),
    Lesson(
        id = 3,
        title = "Havalimanında",
        role = "Leo check-in görevlisi, sen yolcusun",
        intro = "Bu kalıplar uçakta ve check-in'de çok işine yarar. Önce beni dinle!",
        phrases = listOf(
            Phrase(
                "Could I have a window seat?", "Cam kenarı bir koltuk alabilir miyim?",
                listOf(Part("Could I have…?", "…alabilir miyim?"), Part("a window seat", "cam kenarı koltuk")),
                "\"window\" kelimesindeki w, Türkçedeki v gibi değil; dudaklarını yuvarlayıp u ile başla: \"uin-dou\"."
            ),
            Phrase(
                "Here you are.", "Buyurun.",
                listOf(Part("Here you are", "buyurun (bir şey uzatırken)")),
                "Pasaport ya da bilet uzatırken söylenir."
            ),
            Phrase(
                "I have one suitcase.", "Bir valizim var.",
                listOf(Part("I have", "benim … var"), Part("one suitcase", "bir valiz")),
                "\"suitcase\" = \"suut-keys\"."
            )
        ),
        turns = listOf(
            Turn(
                "Good morning! Can I see your passport, please?", "Günaydın! Pasaportunuzu görebilir miyim?",
                "Here you are.", "Pasaportu uzatırken:"
            ),
            Turn(
                "Thank you. Do you have any bags to check in?", "Teşekkürler. Teslim edeceğiniz bagaj var mı?",
                "I have one suitcase.", "Bir valizin olduğunu söyle:"
            ),
            Turn(
                "Window or aisle seat?", "Cam kenarı mı, koridor mu?",
                "Could I have a window seat?", "Az önce öğrendiğin kalıbı kullan:"
            )
        )
    ),
    Lesson(
        id = 4,
        title = "Pasaport kontrolü",
        role = "Leo pasaport memuru",
        intro = "Pasaport kontrolünde hep aynı sorular sorulur. Cevapları birlikte öğrenelim!",
        phrases = listOf(
            Phrase(
                "I'm here on holiday.", "Tatil için buradayım.",
                listOf(Part("I'm here", "buradayım"), Part("on holiday", "tatil için")),
                "Amerika'da \"on vacation\" denir."
            ),
            Phrase(
                "I'm staying for a week.", "Bir hafta kalacağım.",
                listOf(Part("I'm staying", "kalıyorum"), Part("for a week", "bir hafta")),
                "\"week\" uzun i ile: \"uiik\"."
            ),
            Phrase(
                "I'm staying at a hotel.", "Bir otelde kalıyorum.",
                listOf(Part("I'm staying", "kalıyorum"), Part("at a hotel", "bir otelde")),
                "\"hotel\" kelimesinde vurgu sondadır: \"ho-TEL\"."
            )
        ),
        turns = listOf(
            Turn(
                "What is the purpose of your visit?", "Ziyaretinizin amacı nedir?",
                "I'm here on holiday.", "Tatil için geldiğini söyle:"
            ),
            Turn(
                "How long are you staying?", "Ne kadar kalacaksınız?",
                "I'm staying for a week.", "Bir hafta kalacağını söyle:"
            ),
            Turn(
                "Where are you staying?", "Nerede kalacaksınız?",
                "I'm staying at a hotel.", "Otelde kalacağını söyle:"
            )
        )
    ),
    Lesson(
        id = 5,
        title = "Uçakta",
        role = "Leo kabin görevlisi",
        intro = "Uçakta bir şey istemek çok kolay. Hepsi \"Can I have…\" ile başlar!",
        phrases = listOf(
            Phrase(
                "Can I have some water, please?", "Biraz su alabilir miyim, lütfen?",
                listOf(Part("Can I have", "alabilir miyim"), Part("some water", "biraz su")),
                "\"water\" kelimesinde de w yuvarlak: \"uoo-tır\"."
            ),
            Phrase(
                "Chicken, please.", "Tavuk, lütfen.",
                listOf(Part("Chicken", "tavuk"), Part("please", "lütfen")),
                "\"ch\" Türkçedeki ç gibidir: \"çikın\"."
            ),
            Phrase(
                "Excuse me, can I get past?", "Pardon, geçebilir miyim?",
                listOf(Part("Excuse me", "affedersiniz"), Part("can I get past?", "geçebilir miyim?")),
                "\"Excuse me\" birinin dikkatini kibarca çekmenin yoludur."
            )
        ),
        turns = listOf(
            Turn(
                "Would you like something to drink?", "Bir şey içmek ister misiniz?",
                "Can I have some water, please?", "Su iste:"
            ),
            Turn(
                "Chicken or pasta?", "Tavuk mu, makarna mı?",
                "Chicken, please.", "Tavuk seç:"
            ),
            Turn(
                "Is everything okay, sir?", "Her şey yolunda mı efendim?",
                "Excuse me, can I get past?", "Koridora çıkmak için geçmek istediğini söyle:"
            )
        )
    ),
    Lesson(
        id = 6,
        title = "Taksi",
        role = "Leo taksi şoförü",
        intro = "Taksiye bindin! Adresi söyle, süreyi sor ve bahşişini ver.",
        phrases = listOf(
            Phrase(
                "Can you take me to this address?", "Beni bu adrese götürebilir misiniz?",
                listOf(Part("Can you take me", "beni götürebilir misiniz"), Part("to this address", "bu adrese")),
                "\"address\" = \"ı-dres\". \"this\" için dilini dişlerin arasına koy."
            ),
            Phrase(
                "How long does it take?", "Ne kadar sürer?",
                listOf(Part("How long", "ne kadar (süre)"), Part("does it take?", "sürer?")),
                "Süre sorarken \"How long\", fiyat sorarken \"How much\" denir."
            ),
            Phrase(
                "Keep the change.", "Üstü kalsın.",
                listOf(Part("Keep", "kalsın, tut"), Part("the change", "para üstü")),
                "Bahşiş verirken çok kullanılır."
            )
        ),
        turns = listOf(
            Turn(
                "Hi! Where to?", "Merhaba! Nereye?",
                "Can you take me to this address?", "Telefondaki adresi gösterirken:"
            ),
            Turn(
                "Sure, no problem.", "Tabii, sorun değil.",
                "How long does it take?", "Ne kadar süreceğini sor:"
            ),
            Turn(
                "About twenty minutes. Here we are! That's eighteen pounds.",
                "Yaklaşık yirmi dakika. Geldik! 18 sterlin.",
                "Keep the change.", "Parayı verirken üstü kalsın de:"
            )
        )
    ),
    Lesson(
        id = 7,
        title = "Otelde",
        role = "Leo otel resepsiyonisti",
        intro = "Otele vardın! Giriş yaparken bu kalıpları kullanacağız.",
        phrases = listOf(
            Phrase(
                "I have a reservation.", "Rezervasyonum var.",
                listOf(Part("I have", "benim … var"), Part("a reservation", "bir rezervasyon")),
                "\"reservation\" = \"re-zır-VEY-şın\", vurgu \"vey\" hecesinde."
            ),
            Phrase(
                "What time is breakfast?", "Kahvaltı saat kaçta?",
                listOf(Part("What time", "saat kaçta"), Part("is breakfast?", "kahvaltı")),
                "\"breakfast\" = \"brek-fıst\"."
            ),
            Phrase(
                "Is there Wi-Fi in the room?", "Odada Wi-Fi var mı?",
                listOf(Part("Is there", "var mı"), Part("in the room", "odada")),
                "\"Wi-Fi\" İngilizcede \"vay-fay\" değil, \"uay-fay\" diye okunur."
            )
        ),
        turns = listOf(
            Turn(
                "Good evening! Welcome to the Park Hotel.", "İyi akşamlar! Park Otel'e hoş geldiniz.",
                "I have a reservation.", "Rezervasyonun olduğunu söyle:"
            ),
            Turn(
                "Here is your key. Room three oh five.", "İşte anahtarınız. Oda 305.",
                "What time is breakfast?", "Kahvaltı saatini sor:"
            ),
            Turn(
                "From seven to ten.", "Yediden ona kadar.",
                "Is there Wi-Fi in the room?", "Odada Wi-Fi olup olmadığını sor:"
            )
        )
    ),
    Lesson(
        id = 8,
        title = "Yol sormak",
        role = "Leo sokakta biri",
        intro = "Kayboldun mu? Sorun değil! Yol sormayı öğrenelim.",
        phrases = listOf(
            Phrase(
                "Excuse me, where is the station?", "Affedersiniz, istasyon nerede?",
                listOf(
                    Part("Excuse me", "affedersiniz"),
                    Part("where is…?", "…nerede?"),
                    Part("the station", "istasyon")
                ),
                "\"station\" = \"stey-şın\"."
            ),
            Phrase(
                "Is it far from here?", "Buraya uzak mı?",
                listOf(Part("Is it far", "uzak mı"), Part("from here", "buradan")),
                "\"far\" kelimesinde r neredeyse duyulmaz: \"faa\"."
            ),
            Phrase(
                "Thank you so much!", "Çok teşekkür ederim!",
                listOf(Part("Thank you", "teşekkürler"), Part("so much", "çok")),
                "\"th\" sesi: dilini dişlerinin arasına koy ve hafifçe üfle."
            )
        ),
        turns = listOf(
            Turn(
                "Hi! Can I help you?", "Merhaba! Yardımcı olabilir miyim?",
                "Excuse me, where is the station?", "İstasyonun yerini sor:"
            ),
            Turn(
                "Go straight and turn left.", "Düz git ve sola dön.",
                "Is it far from here?", "Uzak olup olmadığını sor:"
            ),
            Turn(
                "No, it's a five-minute walk.", "Hayır, beş dakikalık yürüme mesafesi.",
                "Thank you so much!", "Teşekkür et:"
            )
        )
    ),
    Lesson(
        id = 9,
        title = "Restoranda",
        role = "Leo garson",
        intro = "Acıktın! Masa iste, sipariş ver ve hesabı öde.",
        phrases = listOf(
            Phrase(
                "A table for two, please.", "İki kişilik bir masa, lütfen.",
                listOf(Part("A table", "bir masa"), Part("for two", "iki kişilik")),
                "\"table\" = \"tey-bıl\"."
            ),
            Phrase(
                "I'll have the fish.", "Balık alacağım.",
                listOf(Part("I'll have", "…alacağım"), Part("the fish", "balık")),
                "Sipariş verirken \"I want\" yerine \"I'll have\" de."
            ),
            Phrase(
                "Can I have the bill, please?", "Hesabı alabilir miyim, lütfen?",
                listOf(Part("Can I have", "alabilir miyim"), Part("the bill", "hesap")),
                "Amerika'da hesaba \"check\" denir."
            )
        ),
        turns = listOf(
            Turn(
                "Hello! How many people?", "Merhaba! Kaç kişisiniz?",
                "A table for two, please.", "İki kişilik masa iste:"
            ),
            Turn(
                "Are you ready to order?", "Sipariş vermeye hazır mısınız?",
                "I'll have the fish.", "Balık sipariş et:"
            ),
            Turn(
                "How was everything?", "Her şey nasıldı?",
                "Can I have the bill, please?", "Hesabı iste:"
            )
        )
    ),
    Lesson(
        id = 10,
        title = "Alışveriş",
        role = "Leo mağaza çalışanı",
        intro = "Alışveriş zamanı! Fiyat sor, beden iste ve satın al.",
        phrases = listOf(
            Phrase(
                "How much is this?", "Bu ne kadar?",
                listOf(Part("How much", "ne kadar"), Part("is this?", "bu")),
                "\"this\" kelimesinde dil dişlerin arasında: \"dis\" değil."
            ),
            Phrase(
                "Do you have a bigger size?", "Daha büyük bedeniniz var mı?",
                listOf(Part("Do you have", "…var mı"), Part("a bigger size", "daha büyük beden")),
                "Küçük beden için \"a smaller size\" denir."
            ),
            Phrase(
                "I'll take it.", "Bunu alıyorum.",
                listOf(Part("I'll take", "alacağım"), Part("it", "onu")),
                "Karar verdiğinde kısa ve net söyle: \"I'll take it!\""
            )
        ),
        turns = listOf(
            Turn(
                "Hi! Are you looking for something?", "Merhaba! Bir şey mi arıyorsunuz?",
                "How much is this?", "Elindeki şeyin fiyatını sor:"
            ),
            Turn(
                "It's thirty pounds.", "Otuz sterlin.",
                "Do you have a bigger size?", "Daha büyük beden iste:"
            ),
            Turn(
                "Yes, here you go.", "Evet, buyurun.",
                "I'll take it.", "Satın alacağını söyle:"
            )
        )
    )
)
