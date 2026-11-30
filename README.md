# ApexOS — Offline Workout, Day & Study Planner Android App

ApexOS, tamamen **çevrimdışı (offline-first)** çalışan, saf **Kotlin + Jetpack Compose (Material 3)** ile yazılmış açık kaynaklı bir **spor, çalışma planlama ve odak (DND)** uygulamasıdır. Başlangıçta hiçbir sabit ders veya spor programı dayatmaz; ilk açılışta kısa bir **etkileşimli rehber (Tutorial)** sunar ve tüm düzenini birkaç dokunuşla kendin kurmanı sağlar.

---

## Temel Özellikler

- **1.049+ Hareketlik Çevrimdışı Spor Kütüphanesi (`Spor`)**
  - İnternetsiz çalışan **1.049 egzersiz animasyonu** (`180×180` WebP sprite oynatıcı).
  - **`0.5× / 1× / 1.5× / 2×` GIF Hız Kontrolü:** Hem katalog animasyonlarını hem de sonradan yüklediğin özel GIF'leri yavaşlatıp hızlandırabilir, kare kaydırıcısıyla istediğin noktada durdurabilir ve tam ekranda inceleyebilirsin.
  - Türkçe & İngilizce anlık arama, **16 kas grubu** ve ekipman türü filtresi (Halter, Dambıl, Kablo, Makine, Smith, Vücut Ağırlığı, Kettlebell/Bant).
- **Ön & Arka Anatomik Kas Haritası**
  - Egzersizlerin birincil (kırmızı) ve ikincil (sarı) hedef kaslarını ölçeklenebilir vektör anatomi modeli üzerinde gösterir.
  - Son 7 günlük antrenman geçmişine göre **haftalık kas hacmi ısı haritası** hesaplar.
  - Kaslara dokunarak Türkçe bölge adını ve set hacmini inceleme desteği.
- **Özelleştirilebilir Günler & Özel GIF + Kas Boyama**
  - İstediğin sayıda antrenman günü oluştur, yeniden adlandır, sırala veya sil (`Push / Pull / Legs`, `Tam Vücut` vb.).
  - **Özel Hareket Oluşturucu:** Telefondan kendi `.gif` / görselini seç veya URL üzerinden indir; ön/arka vücut haritasına dokunarak birincil ve ikincil çalışan kasları kendin boya.
  - Set, ağırlık (`kg`), tekrar, not, otomatik dinlenme sayacı ve **Çift İlerleme (Double Progression)** + `1RM` tahmini.
- **Esnek Gün & Çalışma Planlama (`Takvim — Günlük | Haftalık | Aylık`)**
  - Tek günlük veya haftalık tekrar eden zaman pencereleri ekle, antrenman günlerine doğrudan bağla, `AlarmManager` bildirimlerini yönet.
  - Günlük kafein kesme hatırlatıcısı ve su / protein / kreatin takibi.
- **Odak Kalkanı & Gerçek Android Sessize Alma (`Odak/Sessiz`)**
  - `FocusForegroundService` + `DndController` ile odak sayacı başladığında Android **Rahatsız Etme (DND)** modunu otomatik açar, süre bitince sesi geri yükler.
- **Hedefler, Tema & Çevrimdışı Yedekleme (`Plan & Ayar`)**
  - Özelleştirilebilir kişisel çalışma ve alışkanlık hedefleri, karanlık/aydınlık/sistem tema seçimi, rehber tekrarı ve tek tıkla JSON yedekleme/içe aktarma.

---

## Kurulum & Derleme

### Gereksinimler
- Android Studio (`AGP 9.5+`, `Gradle 9.6+`) veya JDK 17–25 + Android SDK (`compileSdk 37`)
- Minimum Android sürümü: **Android 8.0 (`minSdk 26`)** • Hedef: **Android 15 (`targetSdk 35`)**

### Android Studio ile Açma
1. Depoyu klonla ve Android Studio'da proje kök dizinini aç (`File → Open`).
2. `local.properties` dosyasının yerel Android SDK yolunu (`sdk.dir=...`) gösterdiğinden emin ol.
3. USB veya Kablosuz Hata Ayıklama ile telefonunu seçip **Run (`▶`)** butonuna bas.

### Terminal ile Derleme & Test
```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Lisans & Üçüncü Taraf Varlıklar
Kodlar [MIT Lisansı](LICENSE) altındadır. Paketlenen açık kaynak egzersiz animasyonları ve anatomik vektörlerin kaynak/lisans bilgileri [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) dosyasında listelenmiştir.
