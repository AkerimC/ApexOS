package com.krm.apexos.data

object SeedData {

    val DEFAULT_WORKOUT_DAYS: List<WorkoutDayPlan> = listOf(
        WorkoutDayPlan(
            key = "DAY1",
            shortLabel = "Gün 1",
            title = "Antrenman Günü 1",
            subtitle = "Kütüphaneden hareket ekle veya 'Günler' ile kendi programını kur",
            order = 0
        )
    )

    val EXERCISES: List<ExerciseDef> = emptyList()

    val SCHEDULE_TEMPLATES: List<TimeWindowItem> = emptyList()

    val YDS_CARDS: List<YdsFlashcard> = listOf(
        YdsFlashcard("y1", "albeit", "-e rağmen, gerçi (her ne kadar ... olsa da)", "bağlaç", "The experiment succeeded, albeit with higher energy consumption.", dueYmd = "2026-01-01"),
        YdsFlashcard("y2", "notwithstanding", "-e rağmen (resmi/akademik)", "bağlaç", "Notwithstanding initial setbacks, the research team completed the clinical trial.", dueYmd = "2026-01-01"),
        YdsFlashcard("y3", "provided (that)", "-mesi koşuluyla, şayet", "bağlaç", "Water remains safe to drink provided that adequate filtration is maintained.", dueYmd = "2026-01-01"),
        YdsFlashcard("y4", "whereas", "oysa, -dığı halde (zıtlık)", "bağlaç", "Solar output peaks at midday, whereas residential demand peaks in the evening.", dueYmd = "2026-01-01"),
        YdsFlashcard("y5", "stem from", "-den kaynaklanmak", "phrasal", "Many coastal flooding events stem from prolonged sea-level rise.", dueYmd = "2026-01-01"),
        YdsFlashcard("y6", "bring about", "sebep olmak, beraberinde getirmek", "phrasal", "Clean sanitation brought about a dramatic rise in urban life expectancy.", dueYmd = "2026-01-01"),
        YdsFlashcard("y7", "account for", "açıklamak; oranını oluşturmak", "phrasal", "Renewable sources now account for over half of new grid capacity.", dueYmd = "2026-01-01"),
        YdsFlashcard("y8", "deteriorate", "kötüleşmek, bozulmak", "kelime", "Soil fertility deteriorates rapidly under intensive monoculture farming.", dueYmd = "2026-01-01"),
        YdsFlashcard("y9", "inevitable", "kaçınılmaz", "kelime", "Without preventive maintenance, structural fatigue becomes inevitable.", dueYmd = "2026-01-01"),
        YdsFlashcard("y10", "mitigate", "hafifletmek, etkisini azaltmak", "kelime", "Urban tree canopies help mitigate summer heat-island effects.", dueYmd = "2026-01-01"),
        YdsFlashcard("y11", "thereby", "bu sayede, böylelikle", "bağlaç", "Insulation traps indoor heat, thereby reducing winter fuel consumption.", dueYmd = "2026-01-01"),
        YdsFlashcard("y12", "on the grounds that", "-dığı gerekçesiyle", "bağlaç", "The proposal was revised on the grounds that its sample size was too small.", dueYmd = "2026-01-01"),
        YdsFlashcard("y13", "ubiquitous", "her yerde bulunan, yaygın", "kelime", "Smartphone sensors have become ubiquitous in modern environmental monitoring.", dueYmd = "2026-01-01"),
        YdsFlashcard("y14", "feasible", "yapılabilir, uygulanabilir", "kelime", "Long-distance rail freight is both economically and environmentally feasible.", dueYmd = "2026-01-01"),
        YdsFlashcard("y15", "discrepancy", "tutarsızlık, uyuşmazlık", "kelime", "Researchers investigated the discrepancy between laboratory and field measurements.", dueYmd = "2026-01-01"),
        YdsFlashcard("y16", "consequently", "sonuç olarak, bu nedenle", "bağlaç", "Rainfall dropped sharply; consequently, reservoir levels hit record lows.", dueYmd = "2026-01-01")
    )

    val ROADMAP_WEEKS: List<RoadmapWeekItem> = emptyList()

    val GEMINI_PROMPTS: List<Triple<String, String, String>> = listOf(
        Triple(
            "1. Günlük İngilizce Konuşma Koçu",
            "Her gün 15–20 dk",
            "You are my strict English speaking coach. Talk with me about [today's topic]. Keep your turns short, 2-3 sentences, so I speak more than you. After each of my answers, correct my grammar and word choice: say the corrected sentence and one more natural alternative. Don't let mistakes slide. At the end, summarize my 3 most frequent mistakes and teach me 5 useful words from our conversation."
        ),
        Triple(
            "2. Akademik Kelime & Bağlaç Sınavı",
            "YDS Kelime Pekiştirme",
            "I'll give you words from my flashcards. For each word, ask me to use it in an original academic sentence, then correct me and give me a synonym and a common collocation. Every few words, quiz me on the difference between similar linkers like although / despite / whereas / however / thus / provided that."
        ),
        Triple(
            "3. İngilizce İş / Teknik Mülakat Pratiği",
            "Mülakat Hazırlığı",
            "Act as a senior interviewer practicing an English interview with me for [my target role]. Ask one question at a time, push back on vague answers with follow-up questions, and after 15 minutes rate my clarity and fluency separately from 1 to 10 with concrete fixes."
        )
    )
}
