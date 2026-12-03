# SinyalKöprüsü — Kişi A Rapor Bölümleri ve Yapay Zeka Günlüğü

> Bu doküman, 18 Aralık bireysel rapor teslimi, 19 Aralık rapor birleştirme ve 24 Aralık sunum savunması için **Kişi A (Veritabanı Altyapısı + Tıbbi Kimlik ve Acil Kişiler Modülü)** tarafından hazırlanmıştır.

---

## 1. Kullanılan Teknolojiler ve Veri Saklama Yapısı *(Ortak Rapor Başlığı — A)*

* **Programlama Dili ve Arayüz:** Kotlin (`2.2.10` / AGP `9.5.3` yerleşik Kotlin) ve Jetpack Compose (Material 3).
* **Yerel Veritabanı (Persistence):** AndroidX Room `2.8.5` (SQLite) ve KSP2 (`2.3.15`) kod üretimi. Uygulama `minSdk = 26` üzerinde tamamen çevrimdışı çalışacak şekilde tasarlanmıştır.
* **Mimari İzolasyon ve Sözleşme Yapısı:**
  * Ortak veri modelleri (`MedicalCard`, `KitItem`, `GeoPoint`, `EmergencyMessage`) ve modül arayüzleri (`MedicalCardRepository`, `KitRepository`, `LocationProvider`, `PeerMessenger`) `core/contracts/` paketinde tutulmuştur.
  * Gerçek veya sahte (`core/fake/`) uygulamaların seçimi yalnızca `core/di/AppContainer.kt` içindeki bayraklarla (`USE_REAL_MEDICAL` vb.) yönetilir; ekranlar somut Room veya donanım sınıflarını bilmez.
* **Ortak Room Veritabanı (`core/database/AppDatabase.kt` — `signal_bridge.db`):**
  1. `medical_card` (`MedicalCardEntity`): Tekil kullanıcı tıbbi kimlik kartı (`id = 1`, ad soyad, kan grubu, alerjiler, kronik ilaçlar, acil not, güncelleme zamanı).
  2. `emergency_contacts` (`EmergencyContactEntity`): Acil durum kişileri (ad soyad, telefon, yakınlık, birincil kişi bayrağı).
  3. `kit_items` (`KitItemEntity`): Afet çantası envanter kalemleri (ad, kategori, miktar, birim, son kullanma tarihi).
  4. `message_logs` (`MessageLogEntity`): P2P acil mesaj günlüğü (UUID kimlik, gönderen, durum, tıbbi özet, enlem/boylam/doğruluk, zaman damgası, gelen/giden yönü, ilgilenildi `handled` bayrağı).
  5. `sos_events` (`SosEventEntity`): SOS aktivasyon kayıtları (zaman damgası, koordinat, süre, Mors/düdük durumu, not).
* **Tip Dönüştürücüler (`DatabaseConverters`):** `List<String>` alanları virgül içeren metinlerde veri kaybı olmaması için kaçışlı `|` ayıracıyla (`\` escape) saklanır; `LocalDate` değerleri ISO-8601 (`YYYY-MM-DD`) formatında tutularak SQLite sıralamalarına uyumlu hale getirilmiştir.

---

## 2. Modül A: Temel, Cihaz ve Özgün Özellikler

* **Temel CRUD İşlemleri:**
  * **Tıbbi Kart (`RoomMedicalCardRepository`):** Ad soyad, kan grubu çipleri (`0 Rh+` .. `AB Rh-`), alerji ve kronik ilaç etiket girişleri ile acil durum notunun kaydedilmesi ve güncellenmesi.
  * **Acil Durum Kişileri (`EmergencyContactRepository`):** Ekleme, düzenleme, silme (onay diyaloğulu), listeleme, tek birincil kişi seçimi (transaction ile eski birincil bayraklarını sıfırlama) ve `ACTION_DIAL` ile hızlı arama kısayolu.
* **Cihaz Özelliği — Kilit Ekranında Kalıcı "Acil Bilgi" Bildirimi (`MedicalNotificationManager`):**
  * `emergency_medical_info` bildirim kanalı `Notification.VISIBILITY_PUBLIC` görünürlüğü ile oluşturulur.
  * Bildirim `setOngoing(true)` ve `BigTextStyle` ile yapılandırılır; kullanıcı telefonu kilitlediğinde dahi kan grubu, alerjiler, kronik ilaçlar ve birincil acil kişi kilit ekranında görünür kalır.
  * Android 13 (API 33+) cihazlarda çalışma zamanı `POST_NOTIFICATIONS` izni kullanıcı switch'i açtığında talep edilir. Tıbbi kart veya acil kişiler güncellendiğinde bildirim içeriği otomatik yenilenir.
* **Özgün Özellik — Çevrimdışı QR Kodlu Tıbbi Kart (`MedicalQrCodeGenerator` & `QrMedicalCardDialog`):**
  * `com.google.zxing:core` (`3.5.4`) kullanılarak internet bağlantısı olmadan Türkçe (`UTF-8`) yapılandırılmış tıbbi kimlik QR kodu üretilir.
  * QR kart açıldığında `WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL` ile ekran parlaklığı geçici olarak %100'e çıkarılır, pencere kapatıldığında eski parlaklık değerine geri dönülür.
  * Kalıcı kilit ekranı bildirimine dokunulduğunda `MainActivity` doğrudan `EXTRA_OPEN_QR_CARD` parametresi ile QR tıbbi kartı açar.

---

## 3. Yapay Zeka Kullanım / Prompt Günlüğü *(Zorunlu Rapor Bölümü)*

| Tarih | İstem (Prompt) Özeti | Yapay Zekadan Alınan Çıktı | Doğrulama ve Elle Yapılan Müdahaleler |
|---|---|---|---|
| 03.12.2026 | *"Proje PDF'ini ve `senaccan/signal--bridge` reposunu analiz et; A kişisinin M0 altyapı ve M1 görevlerini plana dök."* | Mevcut `core/contracts` ile PDF taslağı arasındaki alan farklarının (`MedicalCard` 5 alan) tespiti ve AGP 9.5.3 + KSP2 uyumlu mimari plan. | `core/contracts` ve `core/fake` dosyalarının salt okunur kalması kuralı doğrulandı. |
| 03.12.2026 | *"AGP 9.5.3 ve Room 2.8.5 için `AppDatabase`, 5 Entity, 5 DAO ve saf Kotlin `TypeConverter` kodunu oluştur."* | `DatabaseConverters`, `Entities.kt`, `Daos.kt`, `AppDatabase.kt` ve Gradle KSP yapılandırması. | AGP 9 yerleşik Kotlin modeli nedeniyle `kotlin-android` eklentisi eklenmedi; `compileDebugKotlin` ile KSP üretimi doğrulandı. `org.json` yerine JVM test uyumlu kaçışlı `\|` dönüştürücü seçildi. |
| 03.12.2026 | *"Modül A için kilit ekranı kalıcı bildirimi (`VISIBILITY_PUBLIC`), ZXing UTF-8 QR kodlu kart ve Compose CRUD ekranını yaz."* | `RoomMedicalCardRepository`, `EmergencyContactRepository`, `MedicalNotificationManager`, `MedicalQrCodeGenerator`, `MedicalViewModel`, `MedicalScreen` ve `QrMedicalCardDialog`. | `MedicalScreen` içindeki `Scaffold`, ileride D kişisinin 4 sekmeli navigasyon `Scaffold`'u ile çakışmaması için `Box` + `SnackbarHost` düzenine çevrildi; `assembleDebug` ve birim testleri ile doğrulandı. |

---

## 4. Sunum (24 Aralık) — 2 Dakikalık Savunma Özeti ve Demo Senaryosu

1. **Teknik Kararlar (1 dk):**
   * `core/contracts/MedicalCard` arayüzü ile `core/database/MedicalCardEntity` sınıfını birbirinden ayırdık. Böylece C (P2P) modülü Room bağımlılığına girmeden `MedicalCardRepository` üzerinden tıbbi özeti okuyabiliyor.
   * Kilit ekranı bildirimi ve QR kart tek doğruluk kaynağına (Room) bağlıdır; kart veya acil kişi güncellendiğinde kilit ekranı bildirimi otomatik güncellenir.
2. **Canlı Demo Akışı (1 dk):**
   1. **Tıbbi Kimlik** sekmesinde Ad Soyad, Kan Grubu (`A Rh+`), Alerji (`Penisilin`) ve Kronik İlaç girilip **Kaydet**'e basılır.
   2. **Acil Kişiler** sekmesinde birincil acil kişi eklenir.
   3. **"Kilit Ekranında Acil Bilgi"** anahtarı açılır; telefon kilitlenerek bildirimde kan grubu ve alerjilerin göründüğü gösterilir.
   4. Bildirime veya **"QR Kodlu Tıbbi Kartı Göster"** butonuna dokunularak ekran parlaklığını artıran çevrimdışı QR kart açılır ve ikinci bir telefonun kamerasıyla internet kapalıyken okutulur.
