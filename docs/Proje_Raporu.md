# SinyalKöprüsü — Mobil Programlama Dönem Projesi Raporu

10.12.2026

**Ders:** Mobil Programlama, 2026-2027 Güz · Atatürk Üniversitesi Bilgisayar Mühendisliği
**Grup:** Arda Enfal Abacı (A) · Serkan Kavak (B) · Sena Can (C) · Meryem Nisa Akca (D)
**Kaynak kod:** github.com/senaccan/signal-bridge · **Platform:** Android (minSdk 26)

## 1. Proje Konusu, Amacı ve Çözdüğü Problem

SinyalKöprüsü, deprem gibi afetlerde internet ve şebeke çöktüğünde bile insanların hazırlıklı kalmasını ve yakındakilerden yardım isteyebilmesini sağlayan bir Android uygulamasıdır.

**Çözdüğü problem.** Afet anında üç sorun bir arada yaşanır:

- **Haberleşme kesilir.** Baz istasyonları ve internet çöktüğünde enkaz altındaki ya da kaybolan kişi yardım çağrısı iletemez.
- **Kritik sağlık bilgisi erişilemez.** Kan grubu, alerjiler ve kronik ilaçlar ya hiç kayıtlı değildir ya da telefonun kilidi arkasında kalır.
- **Hazırlık unutulur.** Afet çantası bir kez hazırlanır; içindeki su, gıda, ilaç ve pillerin son kullanma tarihi fark edilmeden geçer.

**Amaç ve çözüm.** Uygulama bu üç sorunu tek yerde çözer: telefonlar internet olmadan Bluetooth/Wi-Fi ile birbirine yardım çağrısı ve tıbbi bilgi gönderir; tıbbi kimlik kilit ekranında ve QR kodda okunabilir; afet çantası son kullanma tarihleriyle takip edilir; SOS modu fener, düdük ve ekran karartmayla enkaz altında bulunmayı kolaylaştırır. Bütün veriler cihazda saklanır, hiçbir özellik internet gerektirmez.

## 2. Hedef Kullanıcı

- **Birincil:** Deprem riski yüksek bölgelerde yaşayan ve ailesi için afet hazırlığı yapmak isteyen hane sorumluları. Hane kişi sayısına göre çanta hazırlığı ve tıbbi kimlik bu kullanıcı için tasarlandı.
- **İkincil:** Şebekenin zayıf ya da hiç olmadığı yerlerde bulunan doğa sporcuları, dağcılar ve kamp grupları (örneğin Palandöken). İnternetsiz yardım çağrısı ve SOS modu bu kullanıcı için tasarlandı.
- **Dolaylı:** Arama-kurtarma ekipleri ve ilk yardım verenler. Kilit ekranındaki acil bilgi ve QR kodlu tıbbi kart, telefonun sahibine erişilemediğinde bile kan grubu ve alerjileri okumalarını sağlar.

## 3. Temel Özellikler ve Mobil Cihaz Özelliklerinin Kullanımı

Uygulama alt menüden açılan 4 işlevsel ekrandan oluşur. Her ekran kendi verisi üzerinde ekleme, listeleme, güncelleme ve silme (CRUD) yapar.

| Ekran | Temel özellikler | CRUD | Sorumlu |
| --- | --- | --- | --- |
| **SOS** | Tek tuşla SOS, sinyal seçimi (Mors flaş, düdük, ekran karartma), diğer modüllerin özet kartları, SOS geçmişi | SOS kaydı ekle (otomatik), listele, süre ve not güncelle, tek kayıt veya tümünü sil | D |
| **Tıbbi Kart** | Ad, kan grubu, alerjiler, kronik ilaçlar, acil not; acil kişiler ve tek dokunuşla arama | Tıbbi kart kaydet/güncelle; acil kişi ekle, listele, düzenle, sil, birincil kişi seç | A |
| **Çanta** | Afet çantası envanteri, hane kişi sayısı, hazırlık puanı, eksik malzeme listesi | Kalem ekle, listele, düzenle, onayla sil; boş ad ve geçersiz miktar kaydedilmez | B |
| **P2P Ağı** | İnternetsiz "Yardım lazım" / "Güvendeyim" gönderme, bağlı cihaz durumu, mesaj günlüğü, arka planda dinleme | Gelen/giden mesaj ekle, listele, "İlgilenildi" olarak güncelle, tek kayıt veya tümünü sil | C |

**Kullanılan mobil cihaz özellikleri:**

| Cihaz özelliği | Android API'si | Ne için kullanılıyor | Modül |
| --- | --- | --- | --- |
| Bluetooth / Wi-Fi Direct | Google Nearby Connections | Telefonların internetsiz birbirini bulması ve mesaj göndermesi | C |
| GPS / konum | Fused Location Provider | SOS kaydına ve yardım çağrısına konum eklemek | D |
| Kamera flaşı | `CameraManager.setTorchMode` | Mors kodunda SOS (··· — — — ···) | D |
| Hoparlör | `AudioTrack` (alarm kanalı) | 3–4 kHz enkaz düdüğü | D |
| Ekran parlaklığı | `WindowManager` | QR kartta %100 parlaklık, SOS'ta %1 karartma ve pil tasarrufu | A, D |
| Bildirim | `NotificationManager` | Kilit ekranında acil bilgi (A), SKT uyarısı (B), gelen yardım çağrısı (C) | A, B, C |
| Arka plan görevi | WorkManager | Uygulama kapalıyken günlük son kullanma tarihi kontrolü | B |
| Ön plan hizmeti | `Service` + `startForeground` (connectedDevice) | Uygulama kapalıyken ve ekran kilitliyken yardım çağrılarını almak | C |

Modüller birbirine bağlı çalışır: SOS başlatılınca P2P üzerinden yakındaki telefonlara yardım çağrısı da gider; bu çağrı tıbbi karttan ad, kan grubu ve alerjileri, konum sağlayıcıdan GPS konumunu alır. SOS ana ekranı çantanın hazırlık puanını ve son P2P mesajını gösterir.

**Gerçek cihaz testleri.** Uygulama 10.12.2026'da iki gerçek Android telefonla (Samsung ve Poco) `docs/C_P2P_Test_Plani.md` planına göre denendi. Bağlantı, yardım çağrısı, gizlilik, kalıcılık ve SOS testlerinin hepsi geçti. Mobil veri kapalı ve Wi-Fi bir ağa bağlı değilken de mesaj ulaştı; uygulamanın internetsiz çalıştığı gerçek cihazda doğrulandı. Testler, kapatılan uygulamanın çağrı alamadığını da gösterdi; bunun üzerine ön plan hizmeti eklendi ve uygulama kapalı, ekran kilitliyken de yardım çağrısının ulaştığı doğrulandı.

## 4. Kullanılan Teknolojiler

| Alan | Teknoloji | Sürüm |
| --- | --- | --- |
| Dil | Kotlin | 2.2.10 |
| Arayüz | Jetpack Compose, Material 3 | Compose BOM 2026.02.01 |
| Derleme | Android Gradle Plugin, Gradle Kotlin DSL, sürüm kataloğu | AGP 9.5.3 |
| Yerel veritabanı | AndroidX Room (SQLite), KSP kod üretimi | Room 2.8.5, KSP 2.3.15 |
| İnternetsiz haberleşme | Google Play Services Nearby Connections | 19.3.0 |
| Konum | Google Play Services Location (Fused Location) | 21.3.0 |
| Arka plan görevi | AndroidX WorkManager | 2.12.0 |
| QR kod | ZXing Core | 3.5.4 |
| Eşzamanlılık | Kotlin Coroutines ve Flow | — |
| Test | JUnit 4 (JVM birim testleri) | — |
| Sürüm kontrolü | Git, GitHub (dal + çekme isteği akışı) | — |

Uygulama Android 8.0 (API 26) ve üstünde çalışır.

**Mimari.** Dört kişinin birbirini beklemeden çalışabilmesi için modüller birbirinin kodunu doğrudan çağırmaz; yalnızca `core/contracts` paketindeki ortak arayüzler (interface) üzerinden konuşur. Her arayüzün bir de sahte (fake) uygulaması vardır. Hangisinin kullanılacağı `AppContainer` içinde tek bir bayrakla seçilir.

```
 Ekranlar:   SOS (D)    Tıbbi Kart (A)    Çanta (B)    P2P Ağı (C)
                 \            |              |            /
                  v           v              v           v
 core/contracts:  LocationProvider · MedicalCardRepository · KitRepository
                  PeerMessenger · MessageLogRepository
                                    |
                                    v
 core/di/AppContainer:  bayrak = true  -> gerçek uygulama (Room, Nearby, GPS)
                        bayrak = false -> core/fake içindeki sahte uygulama
                                    |
                                    v
 core/database (Room): signal_bridge.db, 5 tablo
```

Bu yapı sayesinde bir modül bitmeden diğerleri onun sahte uygulamasıyla çalıştı. Örneğin D'nin gerçek GPS'i birleştirildiğinde P2P yardım çağrıları, C'nin kodunda tek satır değişmeden gerçek konum taşımaya başladı.

## 5. Veri Saklama Yapısı

Bütün veriler telefonda, Room ile yönetilen tek bir SQLite veritabanında (`signal_bridge.db`) saklanır. Bulut ya da sunucu yoktur; uygulama tamamen çevrimdışı çalışır. Veritabanını A kurdu; her modül kendi tablosunu bu ortak veritabanı üzerinden kullanır.

| Tablo | İçerik | Birincil anahtar | Kullanan |
| --- | --- | --- | --- |
| `medical_card` | Ad soyad, kan grubu, alerjiler, kronik ilaçlar, acil not, güncelleme zamanı | Sabit `id = 1` (tek kart) | A |
| `emergency_contacts` | Ad soyad, telefon, yakınlık, birincil kişi bayrağı | Otomatik sayı | A |
| `kit_items` | Kalem adı, kategori, miktar, birim, son kullanma tarihi | Otomatik sayı | B |
| `message_logs` | Gönderen, durum, tıbbi özet, enlem/boylam/doğruluk, zaman, gelen/giden yönü, "ilgilenildi" bayrağı | Mesajın UUID'si (aynı mesaj iki kez kaydedilmez) | C |
| `sos_events` | Zaman, koordinat, süre, Mors/düdük durumu, not | Otomatik sayı | D |

- **Tür dönüştürücüler:** Alerji ve ilaç listeleri virgül içeren metinlerde kayıp olmasın diye kaçışlı `|` ayıracıyla, tarihler sıralanabilsin diye ISO-8601 (`YYYY-MM-DD`) biçiminde saklanır.
- **Canlı güncelleme:** Tablolar Kotlin `Flow` ile okunur; veri değişince ekranlar kendiliğinden güncellenir.
- **Veritabanı dışında:** Hane kişi sayısı (B) ve "Arka planda dinle" ayarı (C) tek birer ayar olduğu için `SharedPreferences` ile saklanır.

## 6. Özgün ve Yaratıcı Özellikler

Uygulamada 6 özgün özellik var. Her modül en az birini taşıyor; biri eksik kalsa bile en az 4 özellik çalışır durumda kalacak şekilde planlandı.

1. **İnternetsiz yardım çağrısı (C).** Telefonlar baz istasyonu ve internet olmadan Bluetooth/Wi-Fi ile birbirini bulur ve otomatik bağlanır. "Yardım lazım" mesajı gönderenin adını, kan grubunu, alerjilerini ve GPS konumunu taşır; karşı telefonda yüksek öncelikli bildirim olarak görünür. Gizlilik için tıbbi bilgi yalnızca yardım çağrısında gönderilir, "Güvendeyim" mesajında gönderilmez. Alıcı telefonda uygulama kapalı ve ekran kilitli olsa da çağrı ulaşır: ön plan hizmeti arka planda yalnızca yayın yaparak az pil harcar, uygulamayı açan gönderici onu bulup bağlanır.
2. **Tek tuşla SOS (D + C).** Tek bir düğme aynı anda flaşı Mors kodunda yakar, düdük çalar, ekranı karartır, olayı konumla birlikte kaydeder ve yakındaki telefonlara P2P yardım çağrısı gönderir.
3. **3–4 kHz enkaz düdüğü ve pil tasarrufu (D).** Düdük sesi hazır bir ses dosyası yerine kodla üretilir ve insan kulağının en kolay duyduğu 3.400–3.800 Hz bandında çalar; telefon sessizde olsa bile alarm kanalından duyulur. Ekran %1 parlaklığa düşürülüp tam siyah katmanla pil korunur.
4. **Kilit ekranında acil bilgi (A).** Telefon kilitliyken bile kan grubu, alerjiler, ilaçlar ve birincil acil kişi kilit ekranında kalıcı bildirim olarak görünür; ilk yardım veren kişi telefonun kilidini açmadan okuyabilir.
5. **Çevrimdışı QR kodlu tıbbi kart (A).** Tıbbi kimlik internetsiz bir QR koda dönüştürülür; kart açılınca ekran parlaklığı %100'e çıkar, böylece başka bir telefonun kamerasıyla kolayca okunur.
6. **Hane kişi sayısına göre hazırlık puanı (B).** Çanta, 3 günlük ihtiyaç hedeflerine göre (örneğin kişi başı 9 litre su) 0–100 arası bir puanla değerlendirilir; son kullanma tarihi geçmiş kalemler sayılmaz ve eksik malzemeler miktarıyla listelenir. Son kullanma tarihine 7 gün kalan kalemler için uygulama kapalıyken bile günlük bildirim gelir.

## 7. Yapay Zeka Kullanım Açıklaması

Projede yapay zeka aracı olarak **Claude (Anthropic)** kullanıldı. Her üye kullandığı istemleri (prompt), aldığı çıktıları ve kendi yaptıklarını tarih tarih kendi günlüğüne yazdı; ayrıntılı günlükler depodaki `docs/A_Modulu_Rapor_ve_AI_Gunlugu.md`, `docs/B_Modulu_Rapor_ve_AI_Gunlugu.md`, `docs/C_Modulu_Rapor_ve_AI_Gunlugu.md` ve `docs/D_Modulu_Rapor_ve_AI_Gunlugu.md` dosyalarındadır.

**Hangi amaçla kullanıldı:**

- Proje fikirlerinin karşılaştırılması ve 4 kişilik görev planının hazırlanması
- Modül kodlarının, birim testlerinin ve rapor taslaklarının yazılması
- Arkadaşların kodunun incelenmesi, uyumsuzlukların bulunması ve birleştirme çakışmalarının çözülmesi
- Android Studio, Gradle ve Git kullanımında adım adım rehberlik

**Doğrudan kullanılan çıktılar:** Modüllerin Kotlin kaynak dosyalarının ve birim testlerinin büyük bölümü yapay zeka tarafından yazıldı. Her üyenin hangi dosyayı hangi istemle aldığı kendi günlüğünde tek tek listelenmiştir.

**Grubun kendi geliştirdiği ve karar verdiği kısımlar:**

- **Konu ve kapsam:** Proje fikrinin seçilmesi, 4 kişiye bölünmesi ve grup büyüklüğü için öğretim elemanından onay alınması.
- **Tasarım kararları:** Hedef miktarlar (B), hane kişi sayısının ortak sözleşmeye eklenmemesi (B), tıbbi bilginin yalnızca yardım çağrısında gönderilmesi (C), mesaj günlüğüne "ilgilenildi" alanının eklenmesi (A ve C), SOS'un P2P'ye bağlanması (C'nin önerisi, D'nin uygulaması), kapalı uygulamaya çağrının ulaşması için alıcının yalnızca yayın yapması (C).
- **Kurulum ve entegrasyon:** Projenin kurulması, dosyaların yerleştirilmesi, Gradle ve manifest düzenlemeleri, GitHub dalları ve 8 çekme isteğinin (pull request) karşılıklı incelenip birleştirilmesi.
- **Doğrulama ve hata ayıklama:** Her modülün derlenmesi, birim testlerinin çalıştırılması, emülatörde ve iki gerçek telefonda elle denenmesi. Bu sırada bulunan hataların (bildirim izninin hiç istenmemesi, dosyaların yanlış klasöre düşmesi, şema uyumsuzluğu, GPS zaman aşımı, kapalı uygulamanın çağrı alamaması) tespit edilip düzeltilmesi.

Her üye kendi modülünün kodunu, mantığını ve teknik kararlarını sunumda açıklayabilecek şekilde inceledi.

## 8. Grup Üyelerinin Katkıları

Görevler, biri işini bitiremese bile diğerlerinin etkilenmeyeceği şekilde dağıtıldı: her üyenin kendi ekranı, kendi CRUD işlemi, en az bir cihaz özelliği ve en az bir özgün özelliği var. Kod paylaşımı GitHub üzerinden, her iş ayrı bir dalda yapılıp çekme isteğiyle (pull request) başka bir üyenin incelemesinden sonra birleştirilerek yürütüldü.

| Üye | Ortak altyapı | Modül ve kod paketleri | Birim testi |
| --- | --- | --- | --- |
| **Arda Enfal Abacı (A)** | Room veritabanı: 5 tablo, DAO'lar, tür dönüştürücüler (`core/database`) | Tıbbi kimlik ve acil kişiler, kilit ekranı bildirimi, QR kodlu tıbbi kart (`medical/`) | 5 |
| **Serkan Kavak (B)** | WorkManager altyapısı | Afet çantası envanteri, hazırlık puanı, SKT bildirimi (`kit/`) | 18 |
| **Sena Can (C)** | Modül sözleşmeleri, sahte uygulamalar ve bağımlılık kutusu (`core/contracts`, `core/fake`, `core/di`); GitHub deposu ve birleştirme çakışmalarının çözümü | İnternetsiz P2P mesajlaşma, yardım çağrısı bildirimi, arka planda dinleme, mesaj günlüğü (`p2p/`) | 8 |
| **Meryem Nisa Akca (D)** | Uygulama teması ve 4 sekmeli alt menü (`ui/theme`, `ui/navigation`) | SOS modu, Mors flaş, enkaz düdüğü, ekran karartma, GPS konum sağlayıcı, ana ekran özeti (`sos/`) | 9 |

**Ekip içi işbirliği:**

- A, C'nin isteğiyle mesaj günlüğü tablosuna "ilgilenildi" alanını ekledi; C, A'nın tablosuna uyum için kendi modelini değiştirdi.
- C, D'nin kodunu incelerken gerçek GPS ile P2P zaman aşımı arasındaki sorunu buldu ve kendi tarafında düzeltti; D, C'nin önerisiyle SOS düğmesini P2P yardım çağrısına bağladı.
- B, D'nin alt menüsündeki geçici çanta ekranını kendi ekranıyla değiştirdi.
- Çekme istekleri karşılıklı incelendi ve onaylandı (PR #1–#8).
- C, gerçek cihaz testinde bulunan "kapalı uygulama çağrı alamıyor" sorununu ön plan hizmetiyle çözdü; tasarım (alıcının bulunabilmesi, göndericinin uygulamayı zaten açması) ekipçe belirlendi.
