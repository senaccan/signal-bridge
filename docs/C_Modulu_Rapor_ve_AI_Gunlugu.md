# SinyalKöprüsü — Kişi C Rapor Bölümleri ve Yapay Zeka Günlüğü

> Bu doküman, rapor birleştirme ve 24 Aralık sunum savunması için **Kişi C (Sena Can — M0 Sözleşme Altyapısı + Şebekesiz P2P Ağı Modülü)** tarafından hazırlanmıştır.
> **Durum:** A, B ve D modülleriyle entegrasyon tamamlandı; iki gerçek telefonla testler yapıldı (10.12.2026). Yalnızca yedek ekran kaydı `[DOLDURULACAK]` olarak işaretlidir.

---

## 1. M0 Altyapısı: Sözleşmeler ve Bağımlılık Kutusu *(C)*

* **Amaç:** Dört kişilik ekipte biri işini bitiremezse diğerlerinin modülü çalışmaya devam etsin. Bu yüzden modüller birbirinin kodunu doğrudan çağırmaz, yalnızca `core/contracts/` paketindeki arayüzler (interface) üzerinden konuşur.
* **Sözleşmeler (`core/contracts/`):**
  * Veri modelleri: `MedicalCard`, `KitItem`, `GeoPoint`, `EmergencyMessage`, `MessageLogEntry`.
  * Arayüzler: `MedicalCardRepository` (A), `KitRepository` (B), `PeerMessenger` ve `MessageLogRepository` (C), `LocationProvider` (D).
* **Sahte uygulamalar (`core/fake/`):** Her arayüz için bellekte sabit veri döndüren bir sınıf yazıldı. Örneğin `FakePeerMessenger` her 10 saniyede bir sahte "Yardım lazım" mesajı üretir, `FakeLocationProvider` Erzurum merkezinin koordinatını döndürür. Böylece her kişi kendi ekranını diğer modüller hazır olmadan test edebildi.
* **Bağımlılık kutusu (`core/di/AppContainer.kt`):** Hangi arayüzün sahte, hangisinin gerçek uygulamayı kullandığı yalnızca burada, birer bayrakla (`USE_REAL_P2P` vb.) seçilir. Gerçek uygulamaya geçmek tek satırlık bir değişikliktir; ekranlar somut sınıf adlarını bilmez.
* **Sonuç:** A'nın Tıbbi Kimlik modülü birleştirildiğinde C'nin kodunda tek satır değiştirilmeden P2P mesajları gerçek tıbbi kartla gönderilmeye başladı.

---

## 2. Modül C: Temel, Cihaz ve Özgün Özellikler

* **Temel CRUD İşlemleri — Mesaj Günlüğü (`RoomMessageLogRepository`):**
  * **Ekleme:** Gelen ve giden her acil durum mesajı `message_logs` tablosuna kaydedilir. Birincil anahtar mesajın UUID'sidir; aynı mesaj ikinci kez gelirse yeni kayıt açılmaz.
  * **Listeleme:** Kayıtlar en yeni en üstte olacak şekilde, saat, yön (Gelen/Giden), gönderen, durum, tıbbi özet ve konumla listelenir.
  * **Güncelleme:** Kullanıcı bir yardım çağrısıyla ilgilendiğini "İlgilenildi" olarak işaretler; yalnızca `handled` sütunu güncellenir.
  * **Silme:** Tek kayıt ya da tüm günlük silinebilir.
* **Cihaz Özellikleri:**
  * **Bluetooth / Wi-Fi (Nearby Connections, `NearbyPeerMessenger`):** Google Play Hizmetleri'nin Nearby Connections API'si ile telefonlar internet ve baz istasyonu olmadan birbirini bulur, bağlanır ve mesaj gönderir.
  * **Bildirim (`EmergencyNotifier`):** Başka bir telefondan "Yardım lazım" mesajı geldiğinde yüksek öncelikli (`IMPORTANCE_HIGH`) bildirim gösterilir; bildirimde gönderen, tıbbi özet ve konum yer alır, dokununca uygulama açılır.
* **Özgün Özellik — İnternetsiz "Güvendeyim / Yardım lazım" Yayını (`P2pHub`):**
  * Kullanıcı tek tuşla durumunu yakındaki bütün telefonlara bildirir.
  * Mesaj, A'nın tıbbi kartından ve D'nin konum sağlayıcısından otomatik oluşturulur.
  * Uygulama açıldığında P2P kendiliğinden başlar; kullanıcı hangi sekmede olursa olsun gelen yardım çağrıları alınır.
  * D'nin SOS düğmesine basıldığında da aynı yardım çağrısı (`P2pHub.sendStatus(NEED_HELP)`) yakındaki telefonlara gönderilir: tek tuşla fener + düdük + P2P yardım çağrısı.
* **Özgün Özellik — Uygulama Kapalıyken Dinleme (`P2pListenService`, ön plan hizmeti):**
  * Uygulama son uygulamalardan kaydırılıp kapatılsa ya da ekran kilitlense de telefon yakındaki yardım çağrılarını alır. Bildirim çubuğunda "SinyalKöprüsü ağı dinliyor" bildirimi görünür.
  * Pil için iki kip vardır: Uygulama ekrandayken yayın + sürekli keşif; arka plandayken yalnızca yayın (keşif kapalı). Yardım çağrısı gönderen kişi uygulamayı zaten açtığı için keşfi o yapar ve "uyuyan" telefonu bulup bağlanır.
  * Bağlantı kurulmadan gönderilen mesaj kaybolmaz: Son 10 dakikanın mesajları yeni bağlanan telefona iletilir; alıcı aynı mesajı kimliğinden tanıyıp ikinci kez bildirim göstermez.
  * P2P sekmesindeki "Arka planda dinle" anahtarıyla kapatılabilir.
* **Birim Testleri (`app/src/test/.../p2p/`):**
  * `EmergencyMessageJsonTest`: Mesajın JSON'a çevrilip geri okunduğunda bilgi kaybetmediği, Türkçe karakterlerin bozulmadığı, "Güvendeyim" mesajında tıbbi bilgi olmadığı ve bozuk JSON'un istisna fırlattığı doğrulanır.
  * `RoomMessageLogRepositoryTest`: Mesaj günlüğünün CRUD işlemleri, en yeni kaydın başta listelenmesi ve aynı mesajın iki kez kaydedilmemesi bellekte çalışan bir DAO ile doğrulanır.

### Teknik Kararlar

| Karar | Gerekçe |
|---|---|
| Strateji: `P2P_CLUSTER` | Afet anında herkes herkese bağlanabilmeli (çoktan çoğa); tek bir merkez telefona bağımlı olunmamalı |
| Bağlantılar otomatik kabul ediliyor | Acil durumda kullanıcıdan "Bağlanılsın mı?" onayı beklemek zaman kaybettirir |
| Bağlantı isteğini karşıyı keşfeden taraf gönderiyor; iki taraf da keşif yapıyorsa adı alfabetik olarak büyük olan 3 sn bekliyor | Arka plandaki telefon keşif yapmadığı için isteği öbür taraf göndermeli; iki telefon birbirini aynı anda bulursa da karşılıklı istekler çakışmamalı. (İlk sürümde yalnızca küçük adlı cihaz istek gönderiyordu; arka plan kipiyle bu kural bağlantıyı engelleyeceği için değiştirildi.) |
| Arka planda yalnızca yayın, ekrandayken sürekli keşif | Pili asıl tüketen sürekli keşiftir; yayın ucuzdur. Afet anında pil hayati olduğu için alıcı telefon az pil harcar |
| Ön plan hizmeti yalnızca uygulama ekrandayken başlatılıyor | Android 12 ve sonrası, arka plandan ön plan hizmeti başlatılmasına izin vermez |
| Cihaz adına rastgele 4 hane ekleniyor | Aynı model iki telefonun adı çakışmasın |
| Tıbbi bilgi yalnızca "Yardım lazım" mesajında gönderiliyor | Gizlilik: "Güvendeyim" diyen birinin sağlık bilgisini etrafa yaymanın gereği yok |
| Konum için en fazla 3 saniye bekleniyor; gelmezse son 15 dakikadaki konum kullanılıyor | GPS geç yanıt verirse acil mesaj takılmasın. Konum isteği zaman aşımında iptal edilmiyor, geç gelirse bir sonraki mesaj için saklanıyor; hiç konum yoksa mesaj konumsuz gider |
| P2P başlarken konum önceden alınıyor | İlk "Yardım lazım" mesajında GPS'i sıfırdan beklemek gerekmesin (D'nin gerçek GPS'i kapalı alanda birkaç saniye sürebiliyor) |
| JSON için Android'in `org.json` kütüphanesi | Ek Gradle eklentisi gerektirmiyor; bozuk mesaj `runCatching` ile yakalanıp uygulama çökmüyor |
| Mesaj kimliği UUID ve günlükte birincil anahtar | Aynı mesaj tekrar gelirse çift kayıt oluşmuyor |

### Bilinen Sınırlamalar

* Mesajlar yalnızca doğrudan bağlı telefonlara gider; bir telefonun mesajı başka bir telefon üzerinden aktarılmaz (çok atlamalı ağ, mesh yok).
* Telefon yeniden başlatılınca uygulama bir kez açılana kadar arka planda dinleme başlamaz (Android 12+ kısıtlaması).
* Xiaomi, Oppo, Huawei gibi üreticilerin pil tasarrufu ayarları hizmeti kapatabilir; bu telefonlarda uygulama için "Pil kısıtlaması yok" seçilmelidir.
* P2P izinleri ilk kez P2P sekmesinden verilir; izin verildikten sonraki açılışlarda P2P kendiliğinden başlar.
* Bağlı cihaz yokken gönderilen mesaj da günlüğe "Giden" olarak yazılır; 10 dakika içinde bağlanan telefona iletilir, ama günlük mesajın karşı tarafa ulaşıp ulaşmadığını göstermez.

### Gerçek Cihaz Test Sonuçları (10.12.2026)

* İki gerçek telefonla `C_P2P_Test_Plani.md` uygulandı. Telefonlar: Samsung ve Poco.
* T1–T11 ve SOS testi geçti. **T6:** Mobil veri kapalı ve Wi-Fi bir ağa bağlı değilken mesaj ulaştı; projenin "internetsiz iletişim" iddiası gerçek cihazda doğrulandı.
* T9, kapalı uygulamanın mesaj alamadığını gösterdi; bunun üzerine arka planda dinleme eklendi ve Y1–Y6 testleri geçti (uygulama kapalı ve ekran kilitliyken yardım çağrısı ulaştı).

---

## 3. Entegrasyon *(C)*

* **A modülüyle entegrasyon (PR #1 → PR #2):** A'nın `message_logs` tablosu C'nin `MessageLogEntry` modeliyle uyumlu hale getirildi (kimlik UUID'ye çevrildi; A tabloya `handled` sütununu ve `setHandled` sorgusunu ekledi). `MainActivity`, `AppContainer` ve `AndroidManifest` birleştirme çakışmaları çözüldü; A'nın QR kart bildirimi mantığı korundu.
* **D modülüyle entegrasyon (PR #4, #5):** D'nin `FusedLocationProvider` sınıfı `LocationProvider` sözleşmesini uyguladığı için P2P mesajları C'nin kodu değişmeden gerçek GPS konumuyla gönderilmeye başladı. D'nin kodu incelenirken gerçek GPS'in 3 saniyelik zaman aşımıyla birlikte mesajları konumsuz bırakacağı görüldü ve `P2pHub` buna göre düzeltildi (son iyi konum, konum ısıtma). D'ye SOS düğmesinin P2P yardım çağrısı da göndermesi önerildi ve D bunu ekledi. D'nin 4 sekmeli alt menüsünde C'nin ekranı "P2P Ağı" sekmesidir.
* **B modülüyle entegrasyon (PR #6):** B'nin `RoomKitRepository` sınıfı `KitRepository` sözleşmesini uyguladı; SOS ana ekranındaki hazırlık puanı gerçek çanta verisinden gelir. B'nin SKT bildirimi (`kit_expiry_warnings`) ile C'nin yardım çağrısı bildirimi (`emergency_help`) ayrı kanallarda olduğu için birbirini etkilemez.

---

## 4. Yapay Zeka Kullanım / Prompt Günlüğü *(Zorunlu Rapor Bölümü)*

| Tarih | İstem (Prompt) Özeti | Yapay Zekadan Alınan Çıktı | Doğrulama ve Elle Yapılan Müdahaleler |
|---|---|---|---|
| 02.12.2026 | Proje PDF'i ve dört aday fikirle: *"Bu proje için hangi konu daha iyi?"*; ardından *"SinyalKöprüsü'nü 4 kişiye, biri yapmazsa diğeri etkilenmeyecek şekilde böl."* | Fikir karşılaştırması ve 4 kişilik görev planı (sözleşme + sahte uygulama yaklaşımı, takvim, yedek planı) | Grup büyüklüğü hocayla konuşularak 4 kişi olarak onaylatıldı; plan PDF olarak ekiple paylaşıldı |
| 02.12.2026 | *"core/contracts paketini, sahte uygulamaları ve AppContainer'ı yaz, adım adım anlat."* | `Models.kt`, `Repositories.kt`, 4 sahte uygulama, `AppContainer`, `SignalBridgeApp` | Android Studio'da proje oluşturuldu, dosyalar yerleştirildi, derlendi; emülatörde test ekranıyla sahte verilerin aktığı doğrulandı. Hazırlık puanının beklenen değerden farklı çıkması incelendi; kodun doğru, beklentinin yanlış olduğu görüldü |
| 03.12.2026 | *"Nearby Connections ile P2P modülünü yaz."* | `NearbyPeerMessenger`, `EmergencyMessageJson`, `NearbyPermissions`, `P2pDebugScreen` | Gradle bağımlılığı ve manifest izinleri eklendi; emülatörde izin akışı ve hata yakalama ("Keşif hatası: 8", çökme yok) doğrulandı |
| 03.12.2026 | *"Yardım çağrısı bildirimi ve mesaj günlüğü CRUD'unu ekle."* | `EmergencyNotifier`, `P2pHub`, `MessageLogRepository`, `FakeMessageLogRepository` | Emülatörde bildirim gelmediği fark edildi; nedeni (izinler önceden verildiği için bildirim izninin hiç istenmemesi) bulunup düzeltildi, uygulama kaldırılıp yeniden kurularak doğrulandı |
| 03.12.2026 | *"Gerçek tıbbi kartı ve konumu mesaja bağla."* | `P2pHub.sendStatus` (gizlilik ve konum zaman aşımı kararlarıyla) | Emülatörde "Güvendeyim" mesajında tıbbi bilginin gitmediği doğrulandı |
| 03.12.2026 | *"A'nın dalını incele, benim kodumla uyumlu mu?"*; ardından birleştirme çakışmalarının çözümü | Şema uyumsuzluğu tespiti (`handled` sütunu, UUID kimlik), çakışma çözümü, `RoomMessageLogRepository`, geçici iki sekmeli `MainActivity` | A'dan `handled` sütunu istendi ve eklendiği incelendi; PR #1 onaylandı. Birleştirmeden sonra emülatörde tıbbi kartın P2P mesajına geldiği ve günlüğün uygulama kapanıp açılınca korunduğu doğrulandı |
| 03.12.2026 | *"P2P uygulama açılınca başlasın; test planı ve rapor taslağı hazırla."* | `SignalBridgeApp` değişikliği, bu doküman, `C_P2P_Test_Plani.md` | Emülatörde sahte P2P ile Tıbbi Kart sekmesindeyken (P2P sekmesi hiç açılmadan) yardım çağrısı bildiriminin geldiği doğrulandı |
| 07.12.2026 | *"B ve D'nin dallarını incele, benim kodumda değişmesi gereken yer var mı?"* | İnceleme: gerçek GPS + 3 sn zaman aşımı sorunu, SOS'un P2P'ye bağlı olmaması, B ve D arasındaki olası çakışmalar; `P2pHub` konum düzeltmesi | D'ye SOS → P2P önerisi, B'ye `KitScreen` bağlantısı iletildi (ikisi de uygulandı); PR #4 açıldı ve birleşti |
| 10.12.2026 | *"Tüm projeyi kontrol et, benim güncellemem gereken bir şey var mı?"* | Tüm `main`'in uyumluluk kontrolü, `EmergencyMessageJsonTest`, `RoomMessageLogRepositoryTest`, bu raporun güncellenmesi | `testDebugUnitTest` ile 8/8 test geçti; `docs/Proje_Raporu` ortak rapor taslağı hazırlandı |
| 10.12.2026 | *"İki Android bulduk, ne yapmamız gerekiyor?"* | Gerçek cihaz test adımları, APK ile kurulum yolu | APK üretilip iki telefona kuruldu; T1–T11 ve SOS testleri uygulandı |
| 10.12.2026 | *"Uygulama açık değilken diğer cihaz algılanmıyor, normal mi?"*; ardından *"Bu değişiklikleri yap."* | Ön plan hizmetinin artı ve eksileri (pil, kalıcı bildirim, Android 12+ ve üretici kısıtları); `P2pListenService`, `P2pSettings`, iki kipli `NearbyPeerMessenger`, mesaj tekrar gönderme ve tekrar eleme | Alıcının neden bulunabilmesi gerektiği ve göndericinin uygulamayı zaten açtığı ekip tarafından belirlendi; tasarım buna göre seçildi. Yeni APK iki telefona kuruldu, Y1–Y6 testleri geçti |

**Kendi yaptıklarım:** Proje kurulumu, dosyaların projeye yerleştirilmesi, Gradle ve manifest düzenlemeleri, derleme ve emülatör testleri, hata ayıklama (bildirim izni sorunu, dosyaların yanlış klasöre düşmesi), Git ve GitHub işlemleri (depo, dallar, PR'lar, `.idea` klasörünün depodan çıkarılması), A'nın kodunun incelenmesi ve PR onayı.

---

## 5. Sunum (24 Aralık) — 2 Dakikalık Savunma Özeti ve Demo Senaryosu

1. **Teknik Kararlar (1 dk):**
   * Sözleşme + sahte uygulama yapısı sayesinde ekip birbirini beklemeden çalıştı; A'nın modülü birleşince C'nin kodu değişmeden gerçek tıbbi kart P2P mesajına girdi.
   * `P2P_CLUSTER` stratejisi, otomatik bağlantı kabulü ve çakışmayı önleme kuralı; tıbbi bilginin yalnızca yardım çağrısında gönderilmesi.
2. **Canlı Demo Akışı (1 dk):**
   1. İki telefonda **mobil veri kapalı**, Wi-Fi bir ağa bağlı değil (internet yok).
   2. Durum yazısında "Bağlı cihaz: 1" gösterilir.
   3. Telefon 1'den **Yardım lazım** gönderilir → Telefon 2'de bildirim çıkar; bildirimde ad, kan grubu, alerji ve konum görünür.
   4. Telefon 2'de günlükteki kayıt "İlgilenildi" olarak işaretlenir.
   5. Telefon 1'de SOS sekmesinde **SOS BAŞLAT**'a basılır → fener Mors kodu yakar ve Telefon 2'ye yine yardım çağrısı bildirimi gelir (D ve C entegrasyonu).
   6. Telefon 2'de uygulama kapatılıp ekran kilitlenir; Telefon 1'den yeniden **Yardım lazım** gönderilir → Telefon 2'nin kilit ekranına bildirim gelir (arka planda dinleme).
   7. Yedek: Canlı bağlantı kurulamazsa 30 saniyelik ekran kaydı gösterilir. `[DOLDURULACAK — kayıt alınacak]`
