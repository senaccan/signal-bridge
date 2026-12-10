# SinyalKöprüsü — Kişi B Rapor Bölümleri ve Yapay Zeka Günlüğü

> Bu doküman, 18 Aralık bireysel rapor teslimi, 19 Aralık rapor birleştirme ve 24 Aralık sunum savunması için **Kişi B (Afet Çantası ve SKT Takibi Modülü)** tarafından hazırlanmıştır.

---

## 1. Proje Konusu, Amacı, Çözdüğü Problem ve Hedef Kullanıcı *(Ortak Rapor Başlığı — B)*

> Bu bölüm taslaktır; ekip son halini onaylamalıdır.

* **Konu:** SinyalKöprüsü, deprem gibi afet durumlarında internet ve şebeke kesilse bile kullanıcının hazırlıklı kalmasına ve yardım istemesine yardımcı olan bir Android uygulamasıdır.
* **Çözdüğü problem:** Afet anında kritik bilgiler (kan grubu, alerji) çoğu zaman telefonun kilidi arkasında kalır, afet çantaları hazırlanıp unutulur (su, gıda, ilaç ve pillerin son kullanma tarihi geçer) ve şebeke çöktüğünde yardım çağrısı iletilemez.
* **Çözüm:** Uygulama dört bağımsız modülden oluşur: tıbbi kimlik ve acil kişiler (A), afet çantası ve SKT takibi (B), internetsiz telefondan telefona haberleşme (C), SOS modu ve konum (D).
* **Hedef kullanıcı:** Deprem gibi afet riski taşıyan bölgelerde yaşayan, ailesi için afet hazırlığı yapmak isteyen herkes.

---

## 2. Modül B: Temel, Cihaz ve Özgün Özellikler

* **Temel CRUD İşlemleri (Afet Çantası Envanteri — `RoomKitRepository`):**
    * Kalem ekleme: ad, kategori (su, gıda, ilaç, pil, hijyen, diğer), miktar, birim ve isteğe bağlı son kullanma tarihi (SKT). Tarih Material 3 takvim bileşeniyle seçilir.
    * Listeleme: envanter anlık olarak (Room `Flow`) ekrana yansır; SKT'si yaklaşan veya geçen kalemler kırmızı gösterilir.
    * Güncelleme: kalem kartındaki düzenle düğmesi aynı pencereyi dolu olarak açar; kayıt aynı satırı günceller.
    * Silme: onay penceresi ("Sil" / "Vazgeç") ile.
    * Kayıt öncesi doğrulama: boş ad veya 1'den küçük miktar kaydedilmez, alanda hata gösterilir.
* **Cihaz Özelliği — Zamanlanmış Bildirim (WorkManager):**
    * `ExpiryCheckWorker`, WorkManager ile günde bir kez çalışan periyodik görevdir (`enqueueUniquePeriodicWork`, `KEEP` politikası); uygulama her açıldığında kaydedilse de görev ikiye katlanmaz.
    * Görev veritabanından kalemleri okur, `ExpiryRules` ile SKT'sine 7 gün veya daha az kalan kalemleri bulur ve `ExpiryNotifier` ile bildirim gösterir (örn. "Su: 3 gün kaldı"). Bildirime dokunulunca uygulama açılır.
    * Android 13 ve üstünde bildirim izni yoksa bildirim sessizce atlanır.
    * Demo ve test için çanta ekranında "SKT kontrolünü şimdi çalıştır" düğmesi bulunur; düğme gerekirse bildirim iznini ister ve kontrolü hemen tek seferlik çalıştırır (`ExpiryCheckWorker.checkNow`).
* **Özgün Özellik — Hane Kişi Sayısına Göre Hazırlık Puanı ve Eksik Malzeme Analizi (`ReadinessCalculator`):**
    * Hane kişi sayısı (1–20) ekrandan ayarlanır ve kalıcı saklanır.
    * Her kategori için 3 günlük hedef kişi sayısına göre hesaplanır: su kişi başı 9 litre (günde 3 litre x 3 gün), gıda kişi başı 6 adet, ilaç/ilk yardım hane başı 2 adet, pil hane başı 4 adet, hijyen kişi başı 1 + hane başı 1 adet.
    * Kategori doluluğu = kullanılabilir miktar / ihtiyaç (en fazla %100). Son kullanma tarihi geçmiş kalemler kullanılabilir miktara sayılmaz. Hazırlık puanı, doluluk oranlarının ortalamasıdır (0–100).
    * Doluluğu %100'ün altında olan kategoriler "Eksik malzemeler" listesinde miktarlarıyla gösterilir (örn. "Su: 10 / 27 litre, 17 litre eksik").
    * Bilinen sınırlama: birim dönüşümü yapılmaz; su "litre" olarak girilmelidir.

---

## 3. Kullanılan Teknolojiler (B'nin Eklediği Kısım)

* **Kotlin + Jetpack Compose (Material 3):** `KitScreen`, `KitEditorDialog`; ekran, `KitViewModel`'in verdiği tek bir durum nesnesini (`KitUiState`) çizer.
* **Room (SQLite):** Ortak `kit_items` tablosu (A'nın hazırladığı `KitItemDao`) üzerinden CRUD.
* **WorkManager `2.12.0`:** Uygulama kapalıyken bile günlük SKT kontrolü.
* **SharedPreferences + `StateFlow`:** Hane kişi sayısı (`HouseholdSettings`); değişince puan otomatik yeniden hesaplanır.
* **Sözleşme mimarisi:** `RoomKitRepository`, ortak `KitRepository` arayüzünü uygular; `AppContainer` içindeki `USE_REAL_KIT` bayrağı ile sahte uygulamanın yerine geçer.
* **Testler:** `ReadinessCalculatorTest` (11 test) ve `ExpiryRulesTest` (7 test), JVM birim testleri.

---

## 4. Yapay Zeka Kullanım / Prompt Günlüğü *(Zorunlu Rapor Bölümü)*

> Yapay zeka aracı: Claude (Anthropic). Aşağıdaki kod dosyaları Claude tarafından yazılmış, tarafımdan projeye eklenmiş, derlenmiş, testleri çalıştırılmış ve emülatörde denenmiştir.

| Tarih | İstem (Prompt) Özeti | Yapay Zekadan Alınan Çıktı | Doğrulama ve Elle Yapılan Müdahaleler |
|---|---|---|---|
| 04.12.2026 | *"Görev planını ve arkadaşlarımın projesini incele, B modülünü birlikte yapalım."* | Plan analizi, B'nin görevlerinin ve takvimin özeti, Git çalışma adımları (klonlama, `feature/kit-b` dalı). | Depoyu kendim klonladım, dalı açtım, projeyi Android Studio'da açıp çalıştırdım. |
| 04.12.2026 | *"Hazırlık puanı hesaplayıcısı, RoomKitRepository ve hane kişi sayısı ayarını yaz."* | `ReadinessCalculator`, `HouseholdSettings`, `RoomKitRepository` ve `ReadinessCalculatorTest` (doğrudan kullanıldı). | `AppContainer`'daki bayrağı kendim `true` yaptım. Dosyaları yanlış klasöre kopyaladığımı fark edip düzelttim. Build ve 11 testin geçtiğini doğruladım. |
| 04.12.2026 | *"SKT'ye 7 gün kala bildirim gönderen WorkManager görevini yaz."* | `ExpiryRules`, `ExpiryNotifier`, `ExpiryCheckWorker`, WorkManager bağımlılığı ve `ExpiryRulesTest` (doğrudan kullanıldı). | Bağımlılığı Gradle dosyalarına kendim ekledim; WorkManager sürümünü güncel kararlı sürümle eşleştirdim. 7 testin geçtiğini doğruladım. |
| 05.12.2026 | *"Afet çantası ekranını, ViewModel'ini ve kalem ekleme penceresini yaz."* | `KitViewModel`, `KitScreen`, `KitEditorDialog` (doğrudan kullanıldı). | Geçici bir sekme açıp emülatörde ekleme, güncelleme, silme (onaylı), kişi sayısına göre puan ve kalıcılığı denedim. Emülatör takılması sorununu Cold Boot ile çözdüm. SKT bildirimini emülatörde tetikleyip gördüm. |
| 05.12.2026 | *"Sunumda bildirimi hemen göstermek için bir düğme ekle."* | `KitScreen` içine "SKT kontrolünü şimdi çalıştır" düğmesi ve bildirim izni isteme mantığı (doğrudan kullanıldı). | Eklemeleri `KitScreen.kt` içine kendim yaptım. `MainActivity`'deki geçici deneme satırını kaldırıp bildirimin yalnızca düğmeden geldiğini emülatörde doğruladım. |

> **Not:** *Kendim yazdığım veya değiştirdiğim kısımları bu tabloya ve aşağıdaki listeye eklemeyi unutma.*

**Benim kendi yaptığım / karar verdiğim kısımlar:**
* B modülünü seçmek; Git dalı, commit ve push akışı.
* Hane kişi sayısı varsayılanı ve hedef miktarlar üzerinde karar verme.
* Tüm özelliklerin emülatörde elle denenmesi ve hatalı durumların (yanlış klasör, bildirim izni, emülatör) düzeltilmesi.

---

## 5. Sunum (24 Aralık) — 2 Dakikalık Savunma Özeti ve Demo Senaryosu

1. **Teknik Karar (1 dk):**
    * Puan hesabını saf Kotlin bir sınıfa (`ReadinessCalculator`) koydum; böylece Android olmadan JVM birim testiyle sınanabiliyor (11 test).
    * Hane kişi sayısını ortak sözleşmeye (`KitRepository`) eklemek dört kişinin onayını gerektirdiği için kendi paketimde `HouseholdSettings` ile tuttum; puan, envanter ve kişi sayısı akışlarının birleşiminden hesaplanıyor.
    * Günlük görevde `KEEP` politikası kullandım; uygulama her açıldığında görev kaydedilse de bildirim ikiye katlanmıyor.
2. **Canlı Demo Akışı (1 dk):**
    1. Çanta ekranında puanın ve eksik malzemelerin boş çantada nasıl göründüğü gösterilir.
    2. 18 litre su, SKT'si 3 gün sonra olacak şekilde eklenir; puan ve eksik listesi güncellenir.
    3. Hane kişi sayısı değiştirilir; ihtiyaç ve puan anında değişir.
    4. **"SKT kontrolünü şimdi çalıştır"** düğmesine basılır; "Su: 3 gün kaldı" bildirimi gösterilir. Telefonda bildirim izni verilmemişse düğme izni ister.