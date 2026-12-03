# SinyalKöprüsü — Kişi C Rapor Bölümleri ve Yapay Zeka Günlüğü

> Bu doküman, rapor birleştirme ve 24 Aralık sunum savunması için **Kişi C (Sena Can — M0 Sözleşme Altyapısı + Şebekesiz P2P Ağı Modülü)** tarafından hazırlanmıştır.
> **Durum: TASLAK.** Gerçek cihaz test sonuçları ve B/D entegrasyonundan sonraki bilgiler `[DOLDURULACAK]` olarak işaretlidir.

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

### Teknik Kararlar

| Karar | Gerekçe |
|---|---|
| Strateji: `P2P_CLUSTER` | Afet anında herkes herkese bağlanabilmeli (çoktan çoğa); tek bir merkez telefona bağımlı olunmamalı |
| Bağlantılar otomatik kabul ediliyor | Acil durumda kullanıcıdan "Bağlanılsın mı?" onayı beklemek zaman kaybettirir |
| Yalnızca alfabetik olarak küçük adlı cihaz bağlantı isteği gönderiyor | İki telefon birbirini aynı anda bulup karşılıklı istek gönderirse istekler çakışır |
| Cihaz adına rastgele 4 hane ekleniyor | Aynı model iki telefonun adı çakışmasın |
| Tıbbi bilgi yalnızca "Yardım lazım" mesajında gönderiliyor | Gizlilik: "Güvendeyim" diyen birinin sağlık bilgisini etrafa yaymanın gereği yok |
| Konum için en fazla 3 saniye bekleniyor | GPS geç yanıt verirse acil mesaj takılmasın; konum gelmezse mesaj konumsuz gider |
| JSON için Android'in `org.json` kütüphanesi | Ek Gradle eklentisi gerektirmiyor; bozuk mesaj `runCatching` ile yakalanıp uygulama çökmüyor |
| Mesaj kimliği UUID ve günlükte birincil anahtar | Aynı mesaj tekrar gelirse çift kayıt oluşmuyor |

### Bilinen Sınırlamalar

* Mesajlar yalnızca doğrudan bağlı telefonlara gider; bir telefonun mesajı başka bir telefon üzerinden aktarılmaz (çok atlamalı ağ, mesh yok).
* Uygulama tamamen kapatılırsa (son uygulamalardan kaydırılırsa) mesaj alınmaz; ön plan hizmeti (foreground service) eklenmedi.
* P2P izinleri ilk kez P2P sekmesinden verilir; izin verildikten sonraki açılışlarda P2P kendiliğinden başlar.
* Gerçek cihaz testleri: `[DOLDURULACAK — C_P2P_Test_Plani.md sonuçları, ulaşılan mesafe]`

---

## 3. Entegrasyon *(C)*

* **A modülüyle entegrasyon (PR #1 → PR #2):** A'nın `message_logs` tablosu C'nin `MessageLogEntry` modeliyle uyumlu hale getirildi (kimlik UUID'ye çevrildi; A tabloya `handled` sütununu ve `setHandled` sorgusunu ekledi). `MainActivity`, `AppContainer` ve `AndroidManifest` birleştirme çakışmaları çözüldü. A'nın QR kart bildirimi mantığı korunarak geçici iki sekmeli menü (Tıbbi Kart / P2P) eklendi.
* **B ve D modülleriyle entegrasyon:** `[DOLDURULACAK]`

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
| 03.12.2026 | *"P2P uygulama açılınca başlasın; test planı ve rapor taslağı hazırla."* | `SignalBridgeApp` değişikliği, bu doküman, `C_P2P_Test_Plani.md` | `[DOLDURULACAK]` |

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
   5. Yedek: Canlı bağlantı kurulamazsa 30 saniyelik ekran kaydı gösterilir. `[DOLDURULACAK — kayıt alınacak]`
