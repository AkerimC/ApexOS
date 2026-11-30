# ApexOS — Offline Workout, Day & Study Planner Android App

ApexOS, tamamen **çevrimdışı (offline-first)** çalışan, saf **Kotlin + Jetpack Compose (Material 3)** ile yazılmış açık kaynaklı bir **spor, çalışma planlama ve odak (DND)** uygulamasıdır. Başlangıçta hiçbir sabit ders veya spor programı dayatmaz; ilk açılışta kısa bir **etkileşimli rehber (Tutorial)** sunar ve tüm düzenini birkaç dokunuşla kendin kurmanı sağlar.

---

## Görsel Uygulama Rehberi (Ekran Görüntüleri)

### 1. İlk Açılış Rehberi & Esnek Gün Planlama (`Takvim`)
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/01_tutorial.png" width="260" alt="İlk Açılış Rehberi" />
      <br /><b>İlk Açılış Rehberi (5 Adım)</b>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/02_takvim.png" width="260" alt="Esnek Takvim" />
      <br /><b>Esnek Takvim &amp; Günlük Rutin</b>
    </td>
  </tr>
</table>

- **İlk Açılış Turu:** Uygulama açıldığında temel özellikleri 5 adımda özetler. İstediğin zaman sağ üstteki **Rehber** butonuyla tekrar açabilirsin.
- **Esnek Zaman Pencereleri (`+ Ekle`):** Katı dakika alarmları yerine **Tek Gün** veya **Her Hafta Tekrarlı** ders/çalışma/öğün/spor blokları oluştur. Spor bloklarını doğrudan ilgili antrenman gününe bağlayabilir, su / protein / kreatin takibi yapabilir ve **Günlük / Haftalık / Aylık** görünümler arasında geçiş yapabilirsin.

---

### 2. 1.049+ Hareket Kütüphanesi & Çoklu Hız Animasyon Oynatıcı (`Spor`)
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/03_kutuphane.png" width="260" alt="1049+ Hareket Kütüphanesi" />
      <br /><b>1.049+ Çevrimdışı Hareket Kütüphanesi</b>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/04_animasyon_hiz.png" width="260" alt="GIF Hız Kontrolü" />
      <br /><b>0.5× / 1× / 1.5× / 2× GIF Hız Kontrolü</b>
    </td>
  </tr>
</table>

- **Kütüphane (`Spor → Kütüphane`):** Türkçe veya İngilizce anlık arama (`bench`, `kürek`, `leg`, `curl` vb.), **16 kas grubu** ve ekipman türü filtresi (Halter, Dambıl, Kablo, Makine, Smith, Vücut Ağırlığı) ile tüm salon hareketlerini tarayıp seçtiğin günlere ekle.
- **Akıllı Oynatıcı:** Hareket animasyonlarını **`0.5×` ile yavaşlatabilir** veya **`1.5× / 2×` ile hızlandırabilir**, alt kaydırıcı (`Slider`) ile istediğin açıda durdurabilir ve **Tam Ekran** açabilirsin.
- **Günleri Ayarla (`Spor → Günler`):** Push/Pull/Legs veya Tam Vücut gibi istediğin sayıda gün oluştur, isimlendir, sırala ya da sil.

---

### 3. Ön & Arka Anatomik Kas Haritası & Özel GIF Oluşturucu
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/05_anatomi_kas_haritasi.png" width="260" alt="Anatomik Kas Haritası" />
      <br /><b>Ön &amp; Arka Anatomik Kas Modeli</b>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/06_ozel_gif_kas_boyama.png" width="260" alt="Özel GIF ve Kas Boyama" />
      <br /><b>Özel GIF Yükleme &amp; Kas Boyama</b>
    </td>
  </tr>
</table>

- **Anatomik Vücut Haritası:** Birincil (**Kırmızı**) ve ikincil (**Sarı**) kas gruplarını ön ve arka vektör modelde gösterir. Kaslara dokunarak bölge adını görebilir, **Kas Hacmi** butonuyla son 7 günlük toplam set ısı haritanı inceleyebilirsin. Setleri işaretlediğinde **Çift İlerleme** algoritması hazır olduğunda otomatik kilo artışı önerir ve `1RM` hesaplar.
- **Özel GIF & Kas Seçici (`Özel GIF Ekle`):** Telefonundan kendi `.gif`/görselini seçebilir ya da URL'den indirebilirsin. Altındaki **Kırmızı (Birincil)** / **Sarı (İkincil)** fırça moduyla vücut haritasına dokunarak çalışan kasları doğrudan kendin işaretleyebilirsin.

---

### 4. Odak Kalkanı (Gerçek DND) & Çalışma Hedefleri (`Odak/Sessiz` • `Plan & Ayar`)
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/07_odak_dnd.png" width="260" alt="Odak Kalkanı ve DND" />
      <br /><b>Odak Kalkanı &amp; Otomatik DND</b>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/08_plan_ayar.png" width="260" alt="Plan ve Ayarlar" />
      <br /><b>Çalışma Hedefleri, Tema &amp; Yedekleme</b>
    </td>
  </tr>
</table>

- **Odak Kalkanı & Sessize Alma:** `FocusForegroundService` + `DndController` ile odak sayacı başladığında Android **Rahatsız Etme (DND)** modunu otomatik açar (`Sadece Alarmlar`, `Tam Sessiz`, `Öncelikli Kişiler`), süre dolduğunda telefon sesini geri açar. Ayrıca ders ve spor pencereleri için `AlarmManager` tabanlı bildirim alarmları kurabilirsin.
- **Plan & Ayarlar:** Kişisel haftalık/günlük çalışma hedeflerini ve önemli tarihlerini takip et, karanlık/aydınlık/sistem temasını değiştir, tüm verilerini tek tıkla **JSON Dışa/İçe Aktar**.

---

## Kurulum & Derleme

### Gereksinimler
- Android Studio (`AGP 9.5+`, `Gradle 9.6+`) veya JDK 17–25 + Android SDK (`compileSdk 37`)
- Minimum Android sürümü: **Android 8.0 (`minSdk 26`)** • Hedef: **Android 15 (`targetSdk 35`)**

### Android Studio ile Açma
1. Depoyu klonla ve Android Studio'da proje kök dizinini aç (`File → Open`).
2. `local.properties` dosyasının yerel Android SDK yolunu (`sdk.dir=...`) gösterdiğinden emin ol.
3. USB veya Kablosuz Hata Ayıklama ile telefonunu ya da bir Android emülatörünü seçip **Run (`▶`)** butonuna bas.

### Terminal ile Derleme & Test
```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Lisans & Üçüncü Taraf Varlıklar
Kodlar [MIT Lisansı](LICENSE) altındadır. Paketlenen açık kaynak egzersiz animasyonları ve anatomik vektörlerin kaynak/lisans bilgileri [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) dosyasında listelenmiştir.
