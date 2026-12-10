# SinyalKöprüsü — Kişi C P2P Gerçek Cihaz Test Planı

> Emülatörde Bluetooth ve Wi-Fi donanımı olmadığı için Nearby Connections yalnızca **gerçek telefonlarla** test edilebilir. Bu plan iki telefon bir araya geldiğinde baştan sona uygulanır. Her testin sonucu "Sonuç" sütununa yazılır (✅ geçti / ❌ kaldı + kısa not).

---

## 1. Hazırlık

| Kontrol | Açıklama | Tamam |
|---|---|---|
| Telefon sayısı | 2 Android telefon | ☐ |
| Android sürümü | Android 8.0 (API 26) veya üstü | ☐ |
| Google Play Hizmetleri | Yüklü ve güncel (Huawei'nin GMS'siz modelleri çalışmaz) | ☐ |
| Geliştirici seçenekleri | "USB hata ayıklama" açık | ☐ |
| Uygulama sürümü | İki telefona da **aynı** sürüm yüklü: Android Studio ▶ ile ya da Build → Generate APKs ile üretilen `app-debug.apk` dosyası telefonlara gönderilip kurularak | ☐ |
| Radyolar | İki telefonda da **Bluetooth**, **Wi-Fi** ve **Konum** açık (Wi-Fi'nin bir ağa bağlı olması gerekmez) | ☐ |
| AppContainer | `USE_REAL_P2P = true` | ☐ |
| Tıbbi kart | Her telefonda Tıbbi Kart sekmesinde farklı bir ad ve kan grubu kaydedilmiş (mesajlar ayırt edilsin) | ☐ |
| Logcat | Android Studio'da Logcat filtresi: `NearbyPeerMessenger` | ☐ |

Telefonlara **Telefon 1** ve **Telefon 2** diye ad verin; aşağıdaki adımlar bu adlarla yazıldı.

---

## 2. Test Senaryoları

| No | Senaryo | Adımlar | Beklenen Sonuç | Sonuç |
|---|---|---|---|---|
| T1 | İzinler | Uygulamayı ilk kez aç → P2P sekmesi → **İzinleri ver** → hepsine **İzin ver** | Bildirim izni ayrıca sorulur; "Yardım lazım" ve "Güvendeyim" düğmeleri görünür, uygulama çökmez | ✅ |
| T2 | Keşif ve bağlantı | İki telefonda da P2P sekmesini aç, 30 sn bekle | Durum yazısı iki telefonda da **"Bağlı cihaz: 1"** olur | ✅ |
| T3 | Yardım çağrısı | Telefon 1'de **Yardım lazım**'a bas | Telefon 2'de: günlükte "Gelen · [Telefon 1'in adı]: Yardım lazım", tıbbi özet ve konum satırı; ekranın üstünde **"Yardım çağrısı: ..."** bildirimi | ✅ |
| T4 | Güvendeyim + gizlilik | Telefon 1'de **Güvendeyim**'e bas | Telefon 2'de kayıt görünür; **tıbbi bilgi satırı yoktur**, bildirim **çıkmaz** | ✅ |
| T5 | Ters yön | Telefon 2'den **Yardım lazım** gönder | Telefon 1'de kayıt ve bildirim görünür | ✅ |
| T6 | İnternetsiz çalışma | İki telefonda **mobil veriyi kapat**, Wi-Fi ağından **bağlantıyı kes** (Wi-Fi radyosu açık kalsın), T3'ü tekrarla | Mesaj yine ulaşır (projenin ana iddiası) | ✅ Mobil veri kapalı, Wi-Fi ağa bağlı değilken mesaj ulaştı |
| T7 | Diğer sekmedeyken | Telefon 2'yi **Tıbbi Kart** sekmesinde bırak, Telefon 1'den yardım çağrısı gönder | Telefon 2'de bildirim çıkar (P2P uygulama açılınca başlıyor) | ✅ |
| T8 | Arka planda | Telefon 2'de **ana ekran** tuşuna bas (uygulamayı kapatma), Telefon 1'den yardım çağrısı gönder | Telefon 2'de bildirim çıkar; bildirime dokununca uygulama açılır | ✅ |
| T9 | Bağlantı kopması | Telefon 2'de uygulamayı tamamen kapat (son uygulamalardan kaydır) | Telefon 1'de birkaç saniye içinde "Bağlı cihaz: 0"; uygulama çökmez | ✅ (ilk sürüm). Bu test kapalı uygulamanın mesaj alamadığını gösterdi; Bölüm 5'teki arka planda dinleme bu yüzden eklendi |
| T10 | Yeniden bağlanma | Telefon 2'de uygulamayı tekrar aç | 30 sn içinde iki telefonda da "Bağlı cihaz: 1" | ✅ |
| T11 | Kalıcılık | T3'teki kayda "İlgilenildi olarak işaretle" de, uygulamayı kapatıp aç | Kayıt ve "İlgilenildi ✓" işareti durur | ✅ |

---

### SOS ve diğer modüller (gerçek cihaz)

| No | Senaryo | Sonuç |
|---|---|---|
| S1 | SOS sekmesinde **SOS BAŞLAT** → fener Mors kodu, düdük ve diğer telefona yardım çağrısı bildirimi | ✅ |

---

## 3. Arka Planda Dinleme Testleri (Ön Plan Hizmeti, 10.12.2026)

T9, uygulama son uygulamalardan kaydırılıp kapatıldığında telefonun yardım çağrısı alamadığını gösterdi. Bu yüzden `P2pListenService` (ön plan hizmeti) eklendi: uygulama kapalıyken telefon yalnızca yayın yapar, uygulamayı açan telefon onu bulup bağlanır.

| No | Senaryo | Adımlar | Beklenen Sonuç | Sonuç |
|---|---|---|---|---|
| Y1 | Kapalı uygulamaya ulaşma | Telefon 2: uygulamayı son uygulamalardan kaydırarak kapat, ekranı kilitle. Telefon 1: uygulamayı aç, 10 sn bekle, **Yardım lazım** | Telefon 2'nin kilit ekranında yardım çağrısı bildirimi | ✅ |
| Y2 | Bağlantıdan önce gönderme | Telefon 1'de uygulamayı aç ve hemen **Yardım lazım**'a bas | Mesaj saklanır, bağlantı kurulunca birkaç saniye geç ulaşır | ✅ |
| Y3 | Tekrarlanan bildirim yok | Y1'den sonra Telefon 1'de uygulamayı kapatıp aç | Telefon 2'de aynı çağrı için ikinci bildirim çıkmaz | ✅ |
| Y4 | Anahtar kapalı | Telefon 2'de "Arka planda dinle"yi kapat, Y1'i tekrarla | Kalıcı bildirim kaybolur, yardım çağrısı gelmez | ✅ |
| Y5 | Durum yazısı | P2P sekmesine bak | Ekrandayken "Aranıyor · Bağlı cihaz: 1" | ✅ |
| Y6 | Eski davranış | T3 ve SOS testini tekrarla | Önceki gibi çalışır | ✅ |

---

## 4. Sorun Giderme

| Belirti | Olası Neden | Ne Yapılır |
|---|---|---|
| "Keşif hatası" ya da "Yayın hatası" | Bluetooth, Wi-Fi veya Konum kapalı; izinlerden biri reddedilmiş | Üçünü de aç; Ayarlar → Uygulamalar → SignalBridge → İzinler'den hepsine izin ver; uygulamayı yeniden başlat |
| Durum "Bağlı cihaz: 0"da kalıyor | Telefonlar birbirini bulamıyor | İki telefonda da uygulamayı kapatıp aç; telefonları 1–2 m yakına getir; Logcat'te "Bağlantı isteği başarısız" satırına bak |
| Mesaj gidiyor ama bildirim yok | Bildirim izni yok ya da kanal kapalı | Ayarlar → Uygulamalar → SignalBridge → Bildirimler → "Acil yardım çağrıları" kanalını aç |
| T7/T8'de bildirim yok | P2P izinleri hiç verilmeden uygulama açıldı | Önce P2P sekmesinden izinleri ver, uygulamayı kapatıp yeniden aç |
| Uygulama kapalıyken bildirim gelmiyor | "Arka planda dinle" kapalı ya da üretici pil tasarrufu hizmeti öldürüyor | P2P sekmesinde anahtarı aç; Xiaomi/Oppo/Huawei'de Ayarlar → Uygulamalar → SignalBridge → Pil → **Kısıtlama yok**; telefon yeniden başlatıldıysa uygulamayı bir kez aç |
| Uygulama çöküyor | Kod hatası | Logcat'te `FATAL EXCEPTION` satırının ekran görüntüsünü al |

Logcat'te Nearby hata kodları sayı olarak görünür (ör. `8001`, `8003`). Sık görülenler: **8001** zaten yayında, **8002** zaten keşifte, **8003** bu cihaza zaten bağlı, **8004** bağlantı reddedildi, **8007** radyo hatası (Bluetooth/Wi-Fi). Kesin anlam için Google'ın `ConnectionsStatusCodes` belgesine bakılır.

---

## 5. Test Kaydı

| Tarih | Telefon 1 | Telefon 2 | Testi yapan | Genel sonuç |
|---|---|---|---|---|
| 10.12.2026 | Samsung | Poco | Sena Can | ✅ Bütün testler geçti |

Kaldı (❌) olan her test için: hangi adımda, ne oldu, Logcat'te hangi satır vardı → kısaca buraya not edilir.
