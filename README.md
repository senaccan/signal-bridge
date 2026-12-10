# SinyalKöprüsü

**İnternet ve şebeke yokken bile çalışan afet hazırlık ve yardım çağrısı uygulaması.**

Deprem gibi bir afette baz istasyonları ve internet çöktüğünde telefonlar Bluetooth/Wi-Fi ile birbirini bulur ve yardım çağrısı gönderir. Çağrı, gönderenin kan grubunu, alerjilerini ve GPS konumunu taşır. Uygulama ayrıca tıbbi kimliği kilit ekranında ve QR kodda gösterir, afet çantasını son kullanma tarihleriyle takip eder ve SOS modunda fener, düdük ve ekran karartmayı tek tuşla başlatır. Bütün veriler telefonda saklanır; hiçbir özellik internet gerektirmez.

Atatürk Üniversitesi Bilgisayar Mühendisliği, Mobil Programlama dersi (2026-2027 Güz) dönem projesidir.

## Ekranlar

| Sekme | Ne yapar | Kullandığı cihaz özellikleri |
| --- | --- | --- |
| **SOS** | Tek tuşla SOS: Mors kodunda fener, 3–4 kHz enkaz düdüğü, ekran karartma, konumlu SOS geçmişi ve yakındaki telefonlara yardım çağrısı | Kamera flaşı, hoparlör, ekran parlaklığı, GPS |
| **Tıbbi Kart** | Kan grubu, alerjiler, ilaçlar ve acil kişiler; kilit ekranında acil bilgi, çevrimdışı QR kodlu kart | Bildirim, ekran parlaklığı |
| **Çanta** | Afet çantası envanteri, hane kişi sayısına göre 0–100 hazırlık puanı, son kullanma tarihi bildirimi | WorkManager, bildirim |
| **P2P Ağı** | İnternetsiz "Yardım lazım" / "Güvendeyim" mesajları, mesaj günlüğü; uygulama kapalıyken de dinleme | Bluetooth / Wi-Fi (Nearby Connections), ön plan hizmeti, bildirim |

Her ekran kendi verisi üzerinde ekleme, listeleme, güncelleme ve silme (CRUD) yapar.

## Teknolojiler

Kotlin 2.2 · Jetpack Compose (Material 3) · Room (SQLite) · Google Nearby Connections · Fused Location Provider · WorkManager · ZXing · Coroutines ve Flow · JUnit 4

Uygulama Android 8.0 (API 26) ve üstünde çalışır. P2P özelliği için telefonda Google Play Hizmetleri gereklidir.

## Proje Yapısı

```
app/src/main/java/com/signalbridge/
├── core/
│   ├── contracts/   Modüller arası ortak arayüzler ve veri modelleri
│   ├── fake/        Her arayüzün sahte (test) uygulaması
│   ├── di/          AppContainer: gerçek / sahte uygulama seçimi
│   └── database/    Room veritabanı (5 tablo)
├── medical/         Tıbbi kimlik, acil kişiler, QR kart, kilit ekranı bildirimi
├── kit/             Afet çantası, hazırlık puanı, son kullanma tarihi kontrolü
├── p2p/             İnternetsiz mesajlaşma, yardım çağrısı bildirimi, arka planda dinleme
├── sos/             SOS modu, Mors fener, düdük, ekran karartma, GPS
└── ui/              Tema ve 4 sekmeli alt menü
```

Modüller birbirinin kodunu doğrudan çağırmaz; yalnızca `core/contracts` içindeki arayüzler üzerinden konuşur. Böylece dört kişi birbirini beklemeden çalışabildi.

## Çalıştırma

1. Depoyu klonlayın ve Android Studio ile açın; Gradle eşitlemesinin bitmesini bekleyin.
2. Telefonu USB hata ayıklama açık olarak bağlayın ve ▶ (Run) düğmesine basın.
3. Ya da **Build → Generate App Bundles or APKs → Generate APKs** ile `app/build/outputs/apk/debug/app-debug.apk` dosyasını üretip telefona kurun.

**P2P'yi denemek için** iki gerçek telefon gerekir; emülatörde Bluetooth olmadığı için P2P çalışmaz. İki telefonda da Bluetooth, Wi-Fi ve Konum açık olmalı, P2P Ağı sekmesinden izinler verilmelidir. Adım adım test senaryoları: [`docs/C_P2P_Test_Plani.md`](docs/C_P2P_Test_Plani.md).

**Birim testleri:**

```
./gradlew testDebugUnitTest
```

## Ekip

| Üye | Sorumluluk |
| --- | --- |
| Arda Enfal Abacı (A) | Room veritabanı, Tıbbi Kart modülü |
| Serkan Kavak (B) | Afet Çantası modülü, WorkManager |
| Sena Can (C) | Modül sözleşmeleri ve bağımlılık kutusu, P2P modülü, depo yönetimi |
| Meryem Nisa Akca (D) | Tema ve gezinme, SOS modülü, GPS |

## Belgeler

- [Proje raporu](docs/Proje_Raporu.md)
- Modül raporları ve yapay zeka kullanım günlükleri: [A](docs/A_Modulu_Rapor_ve_AI_Gunlugu.md) · [B](docs/B_Modulu_Rapor_ve_AI_Gunlugu.md) · [C](docs/C_Modulu_Rapor_ve_AI_Gunlugu.md) · [D](docs/D_Modulu_Rapor_ve_AI_Gunlugu.md)
- [P2P gerçek cihaz test planı ve sonuçları](docs/C_P2P_Test_Plani.md)
