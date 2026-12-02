package com.ozdemir.konusbakalim.data

/** Ders konusu. */
data class Topic(
    val id: String,
    val title: String,
    val subtitle: String
)

val TOPICS: List<Topic> = listOf(
    Topic("temel", "Temel İngilizce", "Sıfırdan başlayanlar için"),
    Topic("gunluk", "Günlük Hayat", "Kafe, market, eczane, doktor"),
    Topic("seyahat", "Seyahat", "Havalimanı, otel, taksi"),
    Topic("is", "İş İngilizcesi", "Toplantı, telefon, mülakat"),
    Topic("okul", "Okul ve Gençlik", "Sınıf, arkadaşlık, hobiler"),
    Topic("sohbet", "Sohbet", "Hava, yemek, film, nezaket")
)

/** Profil seçimi -> önerilen konu. */
data class Audience(val id: String, val title: String, val subtitle: String, val topic: String)

val AUDIENCES: List<Audience> = listOf(
    Audience("sifir", "Sıfırdan başlıyorum", "Hiç İngilizce bilmiyorum", "temel"),
    Audience("ogrenci", "Öğrenciyim", "Okul ve sınavlar için", "okul"),
    Audience("calisan", "Çalışıyorum", "İş hayatında kullanmak için", "is"),
    Audience("gezgin", "Seyahat ediyorum", "Yurt dışında rahat etmek için", "seyahat"),
    Audience("emekli", "Emekliyim / keyif için", "Günlük hayatta, yavaş ve rahat", "gunluk"),
    Audience("sohbet", "Sohbet etmek istiyorum", "Arkadaşlarla rahat konuşmak", "sohbet")
)

private fun p(en: String, tr: String, vararg parts: Pair<String, String>, tip: String? = null) =
    Phrase(en, tr, parts.map { Part(it.first, it.second) }, tip)

private fun t(leoEn: String, leoTr: String, answer: String, hint: String, say: String = answer) =
    Turn(leoEn, leoTr, answer, hint, say)

val MORE_LESSONS: List<Lesson> = listOf(
    // ------------------------------------------------------------------ TEMEL
    Lesson(
        101, "Selamlaşma", "Leo yeni komşun",
        "Hiç bilmiyorsan dert etme! En kolay kelimelerle başlıyoruz.",
        listOf(
            p("Good morning!", "Günaydın!", "Good" to "iyi", "morning" to "sabah", tip = "\"morning\" = \"mor-ning\", r çok hafif."),
            p("How are you?", "Nasılsın?", "How" to "nasıl", "are you" to "-sın / -sınız", tip = "En sık cevap: \"I'm fine, thank you.\""),
            p("I'm fine, thank you.", "İyiyim, teşekkür ederim.", "I'm fine" to "iyiyim", "thank you" to "teşekkürler", tip = "\"thank\" derken dilin dişlerin arasında olsun.")
        ),
        listOf(
            t("Good morning! I'm Leo, your new neighbor.", "Günaydın! Ben Leo, yeni komşun.", "Good morning!", "Günaydın de:"),
            t("How are you?", "Nasılsın?", "I'm fine, thank you.", "İyi olduğunu söyle:"),
            t("Nice! Have a good day.", "Güzel! İyi günler.", "Thank you!", "Teşekkür et:")
        ),
        topic = "temel"
    ),
    Lesson(
        102, "Sayılar ve fiyat", "Leo pazar satıcısı",
        "Sayılar her yerde lazım: fiyat, saat, telefon.",
        listOf(
            p("One, two, three.", "Bir, iki, üç.", "one" to "bir", "two" to "iki", "three" to "üç", tip = "\"three\" = dil dişlerde: \"thrii\"."),
            p("How much is it?", "Ne kadar?", "How much" to "ne kadar", "is it" to "o", tip = "Fiyat sormanın en kolay yolu."),
            p("I want two apples.", "İki elma istiyorum.", "I want" to "istiyorum", "two apples" to "iki elma", tip = "Çoğul için sona -s eklenir: apple → apples.")
        ),
        listOf(
            t("Hello! Fresh apples here!", "Merhaba! Taze elmalar burada!", "How much is it?", "Fiyatını sor:"),
            t("One pound each.", "Tanesi bir sterlin.", "I want two apples.", "İki elma iste:"),
            t("Here you are. Two pounds, please.", "Buyurun. İki sterlin lütfen.", "Thank you!", "Teşekkür et:")
        ),
        topic = "temel"
    ),
    Lesson(
        103, "Kendini tanıt", "Leo kurs arkadaşın",
        "Nerede yaşadığını, yaşını ve neyi sevdiğini anlatalım.",
        listOf(
            p("I live in Istanbul.", "İstanbul'da yaşıyorum.", "I live" to "yaşıyorum", "in Istanbul" to "İstanbul'da", tip = "\"live\" kısa i ile: \"liv\"."),
            p("I am sixty years old.", "Altmış yaşındayım.", "I am" to "ben …", "years old" to "yaşında", tip = "Yaş söylerken sona \"years old\" eklenir."),
            p("I like music.", "Müziği severim.", "I like" to "severim", "music" to "müzik", tip = "\"music\" = \"miyuzik\".")
        ),
        listOf(
            t("Where do you live?", "Nerede yaşıyorsun?", "I live in", "Yaşadığın şehri söyle:", "I live in … (şehrin)"),
            t("How old are you?", "Kaç yaşındasın?", "years old", "Yaşını söyle:", "I am … years old."),
            t("What do you like?", "Neleri seversin?", "I like", "Sevdiğin bir şeyi söyle:", "I like … (müzik, futbol…)")
        ),
        topic = "temel"
    ),
    Lesson(
        104, "Saat ve günler", "Leo arkadaşın",
        "Buluşma ayarlamak için saat ve günleri öğrenelim.",
        listOf(
            p("What time is it?", "Saat kaç?", "What time" to "saat kaç", "is it" to "…", tip = "Cevap: \"It's three o'clock.\" (Saat üç.)"),
            p("See you on Monday.", "Pazartesi görüşürüz.", "See you" to "görüşürüz", "on Monday" to "pazartesi", tip = "Günlerin önüne \"on\" gelir: on Friday."),
            p("Today is Friday.", "Bugün cuma.", "Today" to "bugün", "Friday" to "cuma", tip = "Gün adları İngilizcede büyük harfle yazılır.")
        ),
        listOf(
            t("Let's meet next week!", "Haftaya buluşalım!", "See you on Monday.", "Pazartesi görüşürüz de:"),
            t("Wait, what day is it today?", "Dur, bugün günlerden ne?", "Today is Friday.", "Bugünün cuma olduğunu söyle:"),
            t("I want to leave early today.", "Bugün erken çıkmak istiyorum.", "What time is it?", "Saati sor:")
        ),
        topic = "temel"
    ),

    // ------------------------------------------------------------------ GÜNLÜK HAYAT
    Lesson(
        201, "Kafede", "Leo barista",
        "Kafede sipariş vermek çok kolay!",
        listOf(
            p("A coffee, please.", "Bir kahve, lütfen.", "A coffee" to "bir kahve", "please" to "lütfen", tip = "\"coffee\" = \"ko-fi\"."),
            p("With milk, please.", "Sütlü olsun, lütfen.", "With milk" to "sütlü", "please" to "lütfen", tip = "Sütsüz: \"without milk\"."),
            p("To take away.", "Paket olsun.", "To take away" to "götürmek için", tip = "Amerika'da \"to go\" denir.")
        ),
        listOf(
            t("Hi! What can I get you?", "Merhaba! Ne alırsınız?", "A coffee, please.", "Kahve iste:"),
            t("With milk or without?", "Sütlü mü, sütsüz mü?", "With milk, please.", "Sütlü iste:"),
            t("For here or to take away?", "Burada mı, paket mi?", "To take away.", "Paket olsun de:")
        ),
        topic = "gunluk"
    ),
    Lesson(
        202, "Markette", "Leo market çalışanı",
        "Aradığını bulmak ve poşet istemek için.",
        listOf(
            p("Where is the bread?", "Ekmek nerede?", "Where is" to "nerede", "the bread" to "ekmek", tip = "\"bread\" = \"bred\"."),
            p("Do you have eggs?", "Yumurtanız var mı?", "Do you have" to "…var mı", "eggs" to "yumurtalar", tip = "Çoğul: egg → eggs."),
            p("Can I have a bag?", "Poşet alabilir miyim?", "Can I have" to "alabilir miyim", "a bag" to "bir poşet", tip = "\"bag\" kısa ve net söylenir.")
        ),
        listOf(
            t("Hello! Can I help you?", "Merhaba! Yardımcı olabilir miyim?", "Where is the bread?", "Ekmeğin yerini sor:"),
            t("It's in aisle two.", "İkinci reyonda.", "Do you have eggs?", "Yumurta olup olmadığını sor:"),
            t("Yes, next to the milk. Anything else?", "Evet, sütün yanında. Başka bir şey?", "Can I have a bag?", "Poşet iste:")
        ),
        topic = "gunluk"
    ),
    Lesson(
        203, "Eczanede", "Leo eczacı",
        "Hasta olursan derdini anlatabilmelisin.",
        listOf(
            p("I have a headache.", "Başım ağrıyor.", "I have" to "bende … var", "a headache" to "baş ağrısı", tip = "\"ache\" = \"eyk\", ağrı demek."),
            p("I need something for a cold.", "Soğuk algınlığı için bir şey lazım.", "I need" to "ihtiyacım var", "for a cold" to "soğuk algınlığı için"),
            p("How often should I take it?", "Ne sıklıkla almalıyım?", "How often" to "ne sıklıkla", "should I take it" to "almalıyım", tip = "\"often\" = \"ofın\", t okunmaz.")
        ),
        listOf(
            t("Hello! How can I help?", "Merhaba! Nasıl yardımcı olabilirim?", "I have a headache.", "Başının ağrıdığını söyle:"),
            t("Do you have a fever too?", "Ateşin de var mı?", "I need something for a cold.", "Soğuk algınlığı için ilaç iste:"),
            t("Take this medicine.", "Bu ilacı al.", "How often should I take it?", "Ne sıklıkla alacağını sor:")
        ),
        topic = "gunluk"
    ),
    Lesson(
        204, "Doktorda", "Leo doktor",
        "Doktora nerenin ağrıdığını söyleyelim.",
        listOf(
            p("I have an appointment.", "Randevum var.", "I have" to "benim … var", "an appointment" to "bir randevu", tip = "\"appointment\" = \"ı-POYNT-mınt\"."),
            p("My back hurts.", "Sırtım ağrıyor.", "My back" to "sırtım", "hurts" to "ağrıyor", tip = "\"hurts\" = \"hörts\"."),
            p("Since yesterday.", "Dünden beri.", "Since" to "…den beri", "yesterday" to "dün")
        ),
        listOf(
            t("Good morning. Do you have an appointment?", "Günaydın. Randevunuz var mı?", "I have an appointment.", "Randevun olduğunu söyle:"),
            t("What's the problem?", "Sorun ne?", "My back hurts.", "Sırtının ağrıdığını söyle:"),
            t("Since when?", "Ne zamandan beri?", "Since yesterday.", "Dünden beri de:")
        ),
        topic = "gunluk"
    ),

    // ------------------------------------------------------------------ İŞ
    Lesson(
        301, "İş tanışması", "Leo yeni iş arkadaşın",
        "İşte kendini profesyonelce tanıtalım.",
        listOf(
            p("Nice to work with you.", "Seninle çalışmak güzel.", "Nice" to "güzel", "to work with you" to "seninle çalışmak"),
            p("I work in sales.", "Satışta çalışıyorum.", "I work" to "çalışıyorum", "in sales" to "satışta", tip = "Bölümünü söyle: in marketing, in IT, in finance."),
            p("This is my business card.", "Bu benim kartvizitim.", "This is" to "bu", "my business card" to "kartvizitim", tip = "\"business\" = \"biz-nıs\".")
        ),
        listOf(
            t("Hi, I'm Leo from the London office.", "Merhaba, ben Leo, Londra ofisinden.", "Nice to work with you.", "Memnuniyetini söyle:"),
            t("What do you do here?", "Burada ne iş yapıyorsun?", "I work in", "Çalıştığın bölümü söyle:", "I work in … (sales, IT…)"),
            t("Great! Let's keep in touch.", "Harika! İletişimde kalalım.", "This is my business card.", "Kartvizitini verirken:")
        ),
        topic = "is"
    ),
    Lesson(
        302, "Telefonda", "Leo şirket santrali",
        "İş telefonlarında kullanılan kibar kalıplar.",
        listOf(
            p("Can I speak to Mr. Brown?", "Bay Brown ile görüşebilir miyim?", "Can I speak to" to "…ile görüşebilir miyim", tip = "Kadınlar için \"Ms.\" denir."),
            p("Could you repeat that, please?", "Tekrar eder misiniz, lütfen?", "Could you repeat" to "tekrar eder misiniz", tip = "Anlamadığında çekinme, bunu söyle."),
            p("I'll call you back.", "Sizi geri arayacağım.", "I'll call" to "arayacağım", "you back" to "sizi geri")
        ),
        listOf(
            t("Good afternoon, Park Company.", "İyi günler, Park Şirketi.", "Can I speak to Mr. Brown?", "Bay Brown'u iste:"),
            t("Sorry, he is in a meeting until five.", "Üzgünüm, saat beşe kadar toplantıda.", "Could you repeat that, please?", "Tekrar etmesini iste:"),
            t("He is in a meeting until five o'clock.", "Saat beşe kadar toplantıda.", "I'll call you back.", "Sonra arayacağını söyle:")
        ),
        topic = "is"
    ),
    Lesson(
        303, "Toplantıda", "Leo toplantı yöneticisi",
        "Toplantıda fikrini rahatça söyle.",
        listOf(
            p("I agree with you.", "Sana katılıyorum.", "I agree" to "katılıyorum", "with you" to "sana"),
            p("I have a question.", "Bir sorum var.", "I have" to "benim … var", "a question" to "bir soru"),
            p("Let's talk about it later.", "Bunu sonra konuşalım.", "Let's talk" to "konuşalım", "later" to "sonra")
        ),
        listOf(
            t("So, what do you think about the plan?", "Peki, plan hakkında ne düşünüyorsun?", "I agree with you.", "Katıldığını söyle:"),
            t("Good. Anything else?", "Güzel. Başka bir şey var mı?", "I have a question.", "Sorun olduğunu söyle:"),
            t("We don't have time now.", "Şimdi vaktimiz yok.", "Let's talk about it later.", "Sonra konuşalım de:")
        ),
        topic = "is"
    ),
    Lesson(
        304, "İş görüşmesi", "Leo işe alım uzmanı",
        "Mülakatta kendinden emin konuşalım.",
        listOf(
            p("I have five years of experience.", "Beş yıllık deneyimim var.", "five years" to "beş yıl", "of experience" to "deneyim", tip = "\"experience\" = \"iks-Pİ-riyıns\"."),
            p("I am good at teamwork.", "Takım çalışmasında iyiyim.", "I am good at" to "…de iyiyim", "teamwork" to "takım çalışması"),
            p("When can I start?", "Ne zaman başlayabilirim?", "When" to "ne zaman", "can I start" to "başlayabilirim")
        ),
        listOf(
            t("Tell me about your experience.", "Bana deneyiminden bahset.", "years of experience", "Kaç yıllık deneyimin olduğunu söyle:", "I have … years of experience."),
            t("What are your strengths?", "Güçlü yönlerin neler?", "I am good at teamwork.", "Takım çalışmasında iyi olduğunu söyle:"),
            t("You got the job!", "İşi aldın!", "When can I start?", "Ne zaman başlayacağını sor:")
        ),
        topic = "is"
    ),

    // ------------------------------------------------------------------ OKUL
    Lesson(
        401, "Sınıfta", "Leo öğretmen",
        "Derste en çok lazım olan kalıplar.",
        listOf(
            p("I don't understand.", "Anlamıyorum.", "I don't" to "ben …mıyorum", "understand" to "anlamak", tip = "\"don't\" = \"do not\"."),
            p("What does this word mean?", "Bu kelime ne demek?", "this word" to "bu kelime", "mean" to "anlamına gelmek"),
            p("Can you say that again?", "Tekrar söyler misiniz?", "say that" to "onu söylemek", "again" to "tekrar")
        ),
        listOf(
            t("Today we learn the past tense.", "Bugün geçmiş zamanı öğreniyoruz.", "I don't understand.", "Anlamadığını söyle:"),
            t("No problem. Look at the word 'went'.", "Sorun değil. 'went' kelimesine bak.", "What does this word mean?", "Kelimenin anlamını sor:"),
            t("It is the past of 'go'. Clear?", "'go'nun geçmiş hali. Anlaşıldı mı?", "Can you say that again?", "Tekrar söylemesini iste:")
        ),
        topic = "okul"
    ),
    Lesson(
        402, "Arkadaşlık", "Leo okul arkadaşın",
        "Yeni arkadaşlar edinmek için.",
        listOf(
            p("Do you want to hang out?", "Takılmak ister misin?", "Do you want" to "ister misin", "to hang out" to "takılmak", tip = "\"hang out\" = arkadaşlarla vakit geçirmek."),
            p("That sounds fun!", "Kulağa eğlenceli geliyor!", "That sounds" to "kulağa … geliyor", "fun" to "eğlenceli"),
            p("What's your number?", "Numaran ne?", "What's" to "ne", "your number" to "numaran")
        ),
        listOf(
            t("Hey, I'm Leo. I'm new here.", "Selam, ben Leo. Burada yeniyim.", "Do you want to hang out?", "Takılmayı teklif et:"),
            t("Sure! Let's go to the cinema.", "Olur! Sinemaya gidelim.", "That sounds fun!", "Eğlenceli olduğunu söyle:"),
            t("I'll text you the time.", "Saati mesajla atarım.", "What's your number?", "Numarasını sor:")
        ),
        topic = "okul"
    ),
    Lesson(
        403, "Hobiler", "Leo kulüp arkadaşın",
        "Neyi sevdiğini anlatmak sohbetin anahtarı.",
        listOf(
            p("In my free time, I read books.", "Boş zamanımda kitap okurum.", "In my free time" to "boş zamanımda", "I read books" to "kitap okurum"),
            p("I love playing football.", "Futbol oynamayı çok severim.", "I love" to "çok severim", "playing football" to "futbol oynamak"),
            p("How about you?", "Peki ya sen?", "How about" to "peki ya", "you" to "sen", tip = "Sohbeti karşı tarafa döndürmenin en kolay yolu.")
        ),
        listOf(
            t("What do you do in your free time?", "Boş zamanında ne yaparsın?", "In my free time, I read books.", "Kitap okuduğunu söyle:"),
            t("Cool! Do you like sports?", "Harika! Spor sever misin?", "I love playing football.", "Futbolu sevdiğini söyle:"),
            t("I like swimming.", "Ben yüzmeyi severim.", "That sounds fun!", "Eğlenceli olduğunu söyle:")
        ),
        topic = "okul"
    ),
    Lesson(
        404, "Hafta sonu planı", "Leo arkadaşın",
        "Hafta sonu planı yapalım.",
        listOf(
            p("What are you doing this weekend?", "Bu hafta sonu ne yapıyorsun?", "this weekend" to "bu hafta sonu"),
            p("Let's go to the beach.", "Sahile gidelim.", "Let's go" to "gidelim", "to the beach" to "sahile"),
            p("I can't, I'm busy.", "Yapamam, meşgulüm.", "I can't" to "yapamam", "I'm busy" to "meşgulüm")
        ),
        listOf(
            t("I'm bored!", "Sıkıldım!", "What are you doing this weekend?", "Hafta sonu planını sor:"),
            t("Nothing. Any ideas?", "Hiçbir şey. Fikrin var mı?", "Let's go to the beach.", "Sahile gitmeyi öner:"),
            t("Great! Can you help me move on Sunday?", "Harika! Pazar günü taşınmama yardım eder misin?", "I can't, I'm busy.", "Meşgul olduğunu söyle:")
        ),
        topic = "okul"
    ),

    // ------------------------------------------------------------------ SOHBET
    Lesson(
        501, "Hava durumu", "Leo komşun",
        "İngilizlerin en sevdiği konu: hava!",
        listOf(
            p("It's a beautiful day.", "Çok güzel bir gün.", "It's" to "…", "a beautiful day" to "güzel bir gün", tip = "\"beautiful\" = \"byu-ti-fıl\"."),
            p("I hope it gets warmer.", "Umarım hava ısınır.", "I hope" to "umarım", "it gets warmer" to "ısınır"),
            p("It's raining again.", "Yine yağmur yağıyor.", "It's raining" to "yağmur yağıyor", "again" to "yine")
        ),
        listOf(
            t("Look at the sun!", "Şu güneşe bak!", "It's a beautiful day.", "Güzel bir gün olduğunu söyle:"),
            t("But tomorrow will be cold.", "Ama yarın soğuk olacak.", "I hope it gets warmer.", "Isınmasını umduğunu söyle:"),
            t("Oh no, look outside!", "Eyvah, dışarı bak!", "It's raining again.", "Yağmur yağdığını söyle:")
        ),
        topic = "sohbet"
    ),
    Lesson(
        502, "Yemek", "Leo arkadaşın",
        "Yemek konuşmak herkesi yakınlaştırır.",
        listOf(
            p("I'm hungry.", "Acıktım.", "I'm" to "ben …", "hungry" to "aç"),
            p("This is delicious!", "Bu çok lezzetli!", "This is" to "bu", "delicious" to "lezzetli", tip = "\"delicious\" = \"di-Lİ-şıs\"."),
            p("Have you tried Turkish food?", "Türk yemeği denedin mi?", "Have you tried" to "denedin mi", "Turkish food" to "Türk yemeği")
        ),
        listOf(
            t("Let's eat something.", "Bir şeyler yiyelim.", "I'm hungry.", "Acıktığını söyle:"),
            t("Try this cake I made.", "Yaptığım şu keki dene.", "This is delicious!", "Lezzetli olduğunu söyle:"),
            t("Thanks! I love cooking.", "Teşekkürler! Yemek yapmayı severim.", "Have you tried Turkish food?", "Türk yemeğini sor:")
        ),
        topic = "sohbet"
    ),
    Lesson(
        503, "Film ve müzik", "Leo arkadaşın",
        "Sevdiğin filmleri ve şarkıları anlat.",
        listOf(
            p("Have you seen this film?", "Bu filmi gördün mü?", "Have you seen" to "gördün mü", "this film" to "bu film"),
            p("I don't like horror films.", "Korku filmlerini sevmem.", "I don't like" to "sevmem", "horror films" to "korku filmleri"),
            p("My favorite singer is Tarkan.", "En sevdiğim şarkıcı Tarkan.", "My favorite" to "en sevdiğim", "singer" to "şarkıcı")
        ),
        listOf(
            t("Let's watch a movie tonight!", "Bu akşam film izleyelim!", "Have you seen this film?", "Filmi görüp görmediğini sor:"),
            t("No. It's a horror film.", "Hayır. Korku filmi.", "I don't like horror films.", "Korku filmi sevmediğini söyle:"),
            t("OK, let's listen to music. Who do you like?", "Tamam, müzik dinleyelim. Kimi seversin?", "My favorite singer is", "En sevdiğin şarkıcıyı söyle:", "My favorite singer is … ")
        ),
        topic = "sohbet"
    ),
    Lesson(
        504, "Teşekkür ve özür", "Leo arkadaşın",
        "Kibar olmak için en önemli kelimeler.",
        listOf(
            p("I'm sorry I'm late.", "Geç kaldığım için üzgünüm.", "I'm sorry" to "üzgünüm", "I'm late" to "geç kaldım"),
            p("Thank you for your help.", "Yardımın için teşekkürler.", "Thank you" to "teşekkürler", "for your help" to "yardımın için"),
            p("No problem!", "Sorun değil!", "No" to "yok", "problem" to "sorun")
        ),
        listOf(
            t("You're here, finally!", "Sonunda geldin!", "I'm sorry I'm late.", "Geç kaldığın için özür dile:"),
            t("It's OK. I fixed your computer.", "Önemli değil. Bilgisayarını tamir ettim.", "Thank you for your help.", "Teşekkür et:"),
            t("Oh, sorry, I broke your pen.", "Ay pardon, kalemini kırdım.", "No problem!", "Sorun olmadığını söyle:")
        ),
        topic = "sohbet"
    )
)

/** Tüm dersler (konu sırasına göre). */
val LESSONS: List<Lesson> = TOPICS.flatMap { topic ->
    (TRAVEL_LESSONS + MORE_LESSONS).filter { it.topic == topic.id }
}

fun lessonsOf(topic: String): List<Lesson> = LESSONS.filter { it.topic == topic }

/** Konusu içindeki sıra numarası (1'den başlar). */
fun lessonNumber(lesson: Lesson): Int = lessonsOf(lesson.topic).indexOfFirst { it.id == lesson.id } + 1

fun topicOf(id: String): Topic = TOPICS.firstOrNull { it.id == id } ?: TOPICS[2]

/** Aynı konudaki bir sonraki ders. */
fun nextInTopic(lesson: Lesson): Lesson? {
    val list = lessonsOf(lesson.topic)
    val i = list.indexOfFirst { it.id == lesson.id }
    return list.getOrNull(i + 1)
}
