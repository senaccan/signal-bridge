# SinyalKöprüsü — Kişi D Rapor Bölümleri ve Yapay Zeka Günlüğü

> Bu doküman, 18 Aralık bireysel rapor teslimi, 19 Aralık rapor birleştirme ve 24 Aralık sunum savunması için **Kişi D (Meryem Nisa Akca — M0 Tema & 4 Sekmeli Gezinme + M1 SOS Modu, Konum Sağlayıcı ve Ana Ekran Dashboard)** tarafından hazırlanmıştır.

---

## 1. M0 Altyapısı: Tema ve 4 Sekmeli Alt Gezinme *(D)*

* **SinyalKöprüsü Teması (`ui/theme/`):**
  * `Color.kt`: Varsayılan şablon renkleri yerine afet/acil durum senaryosuna uygun yüksek kontrastlı **Acil Kırmızı (`#C62828`)**, **Güvenli Lacivert (`#1E3A5F`)**, **Uyarı Kehribar (`#C43E00`)** ve düşük parlama/pil dostu koyu tema zeminleri (`#0E1116`, `#161B22`) tanımlandı.
  * `Type.kt`: Tüm sekmelerde ortak görsel düzen için 7 kademeli Material 3 tipografi hiyerarşisi (`headlineMedium`..`labelMedium`) oluşturuldu.
  * `Theme.kt`: `isSystemInDarkTheme()` ile telefonun açık/koyu tema ayarına otomatik uyum sağlar; `dynamicColor = false` yapılarak Android 12+ cihazlarda duvar kâğıdı renklerinin acil kırmızı kimliğini ezmesi engellendi.
* **4 Sekmeli Alt Gezinme (`ui/navigation/AppNavigation.kt` & `MainActivity.kt`):**
  * `SignalBridgeRoot` ile `TopAppBar` + Material 3 4'lü `NavigationBar` kuruldu: **SOS** (`SosDashboardScreen` — D), **Tıbbi Kart** (`MedicalScreen` — A), **Çanta** (`KitPlaceholderScreen` — B gelene kadar `AppContainer.kitRepository` verilerini gösterir) ve **P2P Ağı** (`P2pDebugScreen` — C).
  * `MainActivity.kt` üzerindeki geçici 2 sekmeli üst menü kaldırılıp `SignalBridgeRoot` bağlandı; A'nın kilit ekranı bildiriminden gelen `EXTRA_OPEN_QR_CARD` (`openQrTrigger`) akışı korunarak bildirime dokunulduğunda otomatik Tıbbi Kart sekmesine ve QR karta geçiş sağlandı.

---

## 2. Modül D: Temel, Cihaz ve Özgün Özellikler

* **Temel CRUD İşlemleri — SOS Aktivasyon Geçmişi (`sos/data/SosEventRepository.kt`, `sos/ui/SosHistorySection.kt`):**
  * A'nın ortak Room veritabanındaki `sos_events` tablosu (`SosEventDao`) üzerinde çalışır.
  * **Ekleme (Create):** Tek Tuş SOS başlatıldığında o anki tarih/saat, GPS koordinatı (enlem, boylam, doğruluk) ve aktif sinyaller (Mors flaş / düdük) otomatik kaydedilir.
  * **Listeleme (Read):** Kayıtlar en yeni en üstte olacak şekilde süre, koordinat, aktif sinyaller ve durum notu ile listelenir.
  * **Güncelleme (Update):** SOS durdurulduğunda geçen süre (`durationSeconds`) ve sonradan açılan sinyal bayrakları otomatik güncellenir; kullanıcı ayrıca her kayda **"Not Ekle / Düzenle"** diyaloğuyla durum notu (ör. *"2. kat, batı cephe"*) yazabilir.
  * **Silme (Delete):** Tek kayıt silme ve onay diyaloğulu **"Tümünü Temizle"** desteği bulunur.
* **Cihaz Özellikleri:**
  * **GPS / Fused Location (`sos/location/FusedLocationProvider.kt`):** `play-services-location` (`21.3.0`) ile `LocationProvider` sözleşmesini uygular ve `AppContainer.kt` içinde `USE_REAL_LOCATION = true` ile aktiftir. C'nin `P2pHub.sendStatus()` modülü de bu sayede gerçek GPS koordinatı gönderir.
  * **Arka Kamera Flaşı (`sos/hardware/MorseTorchController.kt`):** `CameraManager.setTorchMode` ile arka feneri kontrol eder.
  * **Hoparlör / Ses Üretimi (`sos/hardware/WhistleAudioController.kt`):** `AudioTrack` (`USAGE_ALARM`) ile gerçek zamanlı PCM ses sinyali üretir.
* **Özgün Özellik #5 — Flaşla Mors Kodunda SOS (`MorseSignalPattern` & `MorseTorchController`):**
  * Uluslararası Mors zamanlamasına (`1 birim = 200 ms`) uygun `··· — — — ···` (3 kısa, 3 uzun, 3 kısa; 1 tam döngü `6800 ms`) ritmiyle feneri yakıp söndürür.
  * `AndroidManifest.xml` içinde `android.hardware.camera.flash` `required="false"` olarak işaretlenmiştir; flaşı olmayan cihaz/emülatörlerde çökmeden ekranda canlı sarı Mors göstergesiyle çalışır.
  * İptal anında (`try/finally`, `stop()`, `onCleared`) `setTorchMode(..., false)` çağrılarak fenerin açık kalması önlenir.
* **Özgün Özellik #6 — 3–4 kHz Enkaz Düdüğü ve Ekran Karartma (`WhistlePcmGenerator`, `WhistleAudioController`, `ScreenDimmerEffect`):**
  * `WhistlePcmGenerator` saf Kotlin ile `44.1 kHz` örnekleme hızında `300 ms` `3400 Hz` + `300 ms` `3800 Hz` + `400 ms` sessizlik üreten 16-bit PCM dalgası (8 ms fade-in/fade-out ile) sentezler; harici ses dosyası gerektirmez.
  * `ScreenDimmerEffect` ve `EnkazDimOverlay`: Aktifken ekran parlaklığını `%1` (`0.01f`) seviyesine düşürür, `FLAG_KEEP_SCREEN_ON` ile sinyallerin kesilmesini önler ve OLED pil ömrünü koruyan tam siyah **"Enkaz / Pil Tasarrufu Modu"** katmanı açar; kapatılınca eski parlaklığı geri yükler.
* **Ana Ekran Özeti / Dashboard (`sos/ui/SosViewModel.kt`, `sos/ui/SosDashboardScreen.kt`):**
  * Büyük dairesel **"SOS BAŞLAT / SOS DURDUR"** butonu, canlı süre sayacı, 3 sinyal seçim çipi (*Mors Flaş*, *3–4 kHz Düdük*, *Ekran Karart*) ile tüm modüllerin (`kitRepository.readinessScore()`, `messageLogRepository.getAll()`, `medicalCardRepository.getCard()`) özet kartlarını yalnızca `AppContainer` sözleşmeleri üzerinden sunar.
  * Tek tuş SOS başlatıldığında `P2pHub.sendStatus(EmergencyStatus.NEED_HELP)` çağrısıyla yakındaki cihazlara otomatik P2P yardım çağrısı da gönderilir (P2P izni yoksa veya bağlı cihaz yoksa hata vermeden güvenle atlanır).

### Teknik Kararlar

| Karar | Gerekçe |
|---|---|
| `SignalBridgeTheme` içinde `dynamicColor = false` | Android 12+ cihazlarda duvar kâğıdı renklerinin acil kırmızı kimliğini ezmesini önlemek |
| `FusedLocationProvider`'da 2 dk önbellek + `CancellationTokenSource` | C'nin `P2pHub` 3 sn zaman aşımı dolduğunda GPS isteğini temiz iptal etmek ve pil israfını önlemek; taze fix gelmezse son bilinen konuma düşmek |
| `CameraManager.setTorchMode` kullanımı | API 23+ üzerinde `CAMERA` izni istemeden flaş kontrolü sağlamak (`minSdk = 26`) |
| Hazır ses dosyası yerine `WhistlePcmGenerator` | APK boyutunu artırmadan kesin 3–4 kHz bandında ton üretmek ve frekansı JUnit ile matematiksel test edebilmek |
| `AudioTrack` üzerinde `USAGE_ALARM` | Telefon medya sesi düşük/sessiz olsa bile acil enkaz düdüğünün alarm kanalından duyulabilmesi |
| `SosEventRepository(dao: SosEventDao)` kurucusu | Room'a bağımlı kalmadan sahte DAO ile hızlı JUnit CRUD testleri yazabilmek |

### Birim Testleri

* `MorseSignalPatternTest` (3 test): 9 darbe süresi (`200/600 ms`), `S/O/S` harf-sembol dizisi, aralıklar ve `6800 ms` toplam döngü süresi doğrulandı.
* `WhistlePcmGeneratorTest` (3 test): `44.100` örneklik 1 sn döngü, sıfır geçiş sayımıyla `3400 Hz` ve `3800 Hz` (±25 Hz toleransla 3–4 kHz bandında), `0` ile başlayan fade ve sıfır sessizlik kuyruğu doğrulandı.
* `SosEventRepositoryTest` (3 test): Create/Read, Update (süre, sinyal bayrakları, not kırpma, negatif süre koruması) ve Delete/ClearAll doğrulandı.

---

## 3. Yapay Zeka Kullanım / Prompt Günlüğü *(Zorunlu Rapor Bölümü)*

| Tarih | İstem (Prompt) Özeti | Yapay Zekadan Alınan Çıktı | Doğrulama ve Elle Yapılan Müdahaleler |
|---|---|---|---|
| 04.12.2026 | *"Proje PDF'ini ve mevcut repoyu incele; Kişi D'nin M0 ve M1 görevlerini analiz edip plana dök."* | `AppDatabase` (`SosEventEntity`/`SosEventDao`) ve `LocationProvider` kontrolü, eksik `play-services-location` tespiti ve fazlı uygulama planı. | `feat/d-theme-navigation` dalının boş olduğu ve A/C modüllerinin `main`'e birleştiği doğrulandı. |
| 04.12.2026 | *"M0 görevi: SinyalKöprüsü teması, 4 sekmeli alt menü ve yer tutucu ekranları oluştur."* | `Color.kt`, `Type.kt`, `Theme.kt` (`dynamicColor = false`), `AppNavigation.kt` (4'lü `NavigationBar`, `SosPlaceholderScreen`, `KitPlaceholderScreen`, Light/Dark `@Preview`) ve `MainActivity.kt` güncellemesi. | `assembleDebug` + `testDebugUnitTest` çalıştırıldı; emülatörde Açık/Koyu tema ve 4 sekme test edilip `feat/d-theme-navigation` dalına pushlandı (`603408e`). |
| 04.12.2026 | *"M1 Adım 1: Fused Location ile gerçek `LocationProvider` yaz ve `AppContainer`'a bağla."* | `play-services-location:21.3.0`, `FusedLocationProvider.kt`, `AppContainer.kt` (`USE_REAL_LOCATION = true`) ve konum izni/yenileme kartı. | Emülatörde konum izni verilip gerçek koordinatın SOS kartında ve C'nin P2P mesaj günlüğünde (`Konum: 37.42200, -122.08400`) kaydedildiği doğrulandı. |
| 05.12.2026 | *"M1 Adım 2: Arka flaşla Mors kodunda SOS kontrolcüsü ve zamanlama testlerini yaz."* | `AndroidManifest.xml` (`flash required=false`), `MorseSignalPattern.kt`, `MorseTorchController.kt`, canlı Mors göstergesi ve `MorseSignalPatternTest.kt`. | Emülatörde Açık/Koyu temada canlı `Sinyal: O (—)` göstergesi ve `testDebugUnitTest` doğrulandı. |
| 05.12.2026 | *"M1 Adım 3: `AudioTrack` ile 3–4 kHz enkaz düdüğü ve ekran karartma modunu ekle."* | `WhistlePcmGenerator.kt`, `WhistleAudioController.kt`, `ScreenDimmerEffect.kt` (`EnkazDimOverlay`), `WhistlePcmGeneratorTest.kt`. | Kulaklıkla 3.4–3.8 kHz düdük sesi ve tam siyah ekran karartma katmanı emülatörde doğrulandı. |
| 05.12.2026 | *"M1 Adım 4: Room `SosEventDao` üzerinden SOS geçmişi CRUD ve testlerini ekle."* | `SosEventRepository.kt`, `SosHistorySection.kt` (not ekle/düzenle ve silme diyalogları) ve `SosEventRepositoryTest.kt`. | `Icons.AutoMirrored.Filled.VolumeOff` uyarısı düzeltildi; `compileDebugKotlin` sıfır uyarı ve `testDebugUnitTest` ile doğrulandı. |
| 05.12.2026 | *"M1 Adım 5–6: `SosViewModel`, nihai `SosDashboardScreen` ve modül D raporunu tamamla."* | `SosViewModel.kt`, `SosDashboardScreen.kt` (Tek Tuş SOS + 3 çip + Dashboard + GPS + CRUD), `AppNavigation.kt` temizliği ve bu rapor dosyası. | `assembleDebug`, `testDebugUnitTest` ve sessiz emülatör ekran görüntüleriyle uçtan uca doğrulandı. |
| 08.12.2026 | *"PR geri bildirimi: Tek tuş SOS başlatıldığında yakındaki telefonlara da otomatik P2P `NEED_HELP` gitsin."* | `SosViewModel.startSos()` içine `P2pHub.sendStatus(EmergencyStatus.NEED_HELP)` entegrasyonu ve rapor güncellemesi. | `assembleDebug` ve `testDebugUnitTest` ile derleme ve testlerin geçtiği doğrulandı. |

---

## 4. Sunum (24 Aralık) — 2 Dakikalık Savunma Özeti ve Demo Senaryosu

1. **Teknik Kararlar (1 dk):**
   * `FusedLocationProvider` modülünü yalnızca `core/contracts/LocationProvider` arayüzü ve `AppContainer.kt` üzerinden bağladık; bu sayede C'nin P2P modülünde tek satır değiştirmeden yardım çağrıları gerçek GPS koordinatı taşımaya başladı.
   * 3–4 kHz enkaz düdüğü için hazır ses dosyası gömmek yerine `WhistlePcmGenerator` ile matematiksel 16-bit PCM dalgası ürettik ve sıfır-geçiş yöntemiyle JUnit birim testinde doğruladık.
   * Donanım kaynaklarını (flaş, `AudioTrack`, ekran parlaklığı) `try/finally` ve `ViewModel.onCleared()` ile koruyup her SOS oturumunun zaman, GPS ve süre bilgisini Room `sos_events` tablosuna kaydettik.
2. **Canlı Demo Akışı (1 dk):**
   1. **SOS** sekmesinde üstteki Dashboard kartlarından hazırlık puanı, son P2P mesajı ve tıbbi kimlik özeti gösterilir.
   2. Büyük **"SOS BAŞLAT"** butonuna basılır; tek tuşla aynı anda arka flaş `··· — — — ···` ritminde yanıp söner, 3.4–3.8 kHz düdük çalar, yakındaki telefonlara P2P "Yardım lazım" çağrısı gönderilir ve **"Ekranı Şimdi Karart"** ile pil tasarrufu modu gösterilir.
   3. **"SOS DURDUR"**a basılıp aşağı kaydırılarak yeni kaydın süre ve GPS koordinatıyla **SOS Geçmişi**'ne yazıldığı, **"Not Ekle"** ile güncellenip **"Sil"** ile silinebildiği (CRUD) gösterilir.
