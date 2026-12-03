# Last Call — Özellik Belgesi (v1)

Telefonun şarjı bitip kapanmadan yaklaşık 60 saniye önce ekranın altında 60'tan 0'a sayan, şarja takılana kadar kaybolmayan minimal bir Android uygulaması.

- **Ana hedef cihaz:** Samsung Galaxy A56 (One UI). Diğer tüm Android telefonlarda da çalışmalı.
- **Dağıtım:** Play Store yok. GitHub Actions ile derlenen APK, arkadaşlara doğrudan gönderilir.
- **Diller:** Türkçe, İngilizce, Almanca (varsayılan: telefonun dili; ayarlardan değiştirilebilir).

---

## 1. Temel davranış

### 1.1 Geri sayımın başlaması
Android "kapanmaya X saniye kaldı" bilgisini vermez; kapanma anını sistem batarya voltajına göre kendisi belirler. Bu yüzden başlangıç **tahmine** dayanır:

1. **Tahmin:** Şarj ≤ %5 olduğunda uygulama boşalma hızını ölçer (`BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER`, yoksa yüzde düşüş aralıkları; destekleyici sinyal olarak voltaj). Tahmini kalan süre ≤ 60 sn olunca geri sayım başlar.
2. **Güvenlik tetiği:** Tahmin ne derse desin, şarj **%1'e düştüğünde** geri sayım mutlaka başlar (tetik seviyesi ayarlardan %1–%3 arası seçilebilir; varsayılan %1).
3. Şarj takılıyken geri sayım asla başlamaz.

### 1.2 Geri sayım
- 60'tan 0'a, saniyede bir azalır.
- **Son 10 saniye:** şerit yanıp söner (yumuşak opaklık nabzı, ~1 Hz).
- **0'a gelip telefon hâlâ açıksa:** sayı yerine "Her an kapanabilir" yazısı kalır; titreşim aynı şekilde devam eder.
- Uygulama telefonu **kendisi kapatmaz** (root gerektirir, gereksiz). Sayaç yalnızca uyarıdır.

### 1.3 Bitiş
- **Şarja takınca** (kablolu veya kablosuz): şerit kaybolur, 2 saniyelik "Şarj oluyor ✓" görünür, titreşim durur.
- **Şarjdan çıkarılınca hâlâ tetik seviyesindeyse:** geri sayım yeniden 60'tan başlar.
- Şeridi kapatmanın başka yolu yok (sadece küçültülebilir).

---

## 2. Görünüm

### 2.1 Alt şerit (overlay)
- Ekranın en altında, her uygulamanın üstünde, **tam ekran video ve oyunlar dahil** (ayarlardan kapatılabilir; varsayılan açık).
- `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE`. Şerit dışındaki dokunuşlar alttaki uygulamaya geçer.
- Navigasyon çubuğunun üstünde durur (window insets'e dikkat), kenarlardan ~12dp boşluk, köşeler 16dp yuvarlak.
- Renk: **#E5484D** zemin, beyaz yazı.
- İçerik (soldan sağa): küçük batarya ikonu · **iri sayı** (ör. "42") · "Şarja tak" yazısı · sağda küçült tuşu.
- Şeridin altında azalan ince ilerleme çubuğu (60 sn → 0).
- Yüksekliği ~64dp. Açılışta alttan kayarak gelir.

### 2.2 Küçültülmüş hâl
- Küçült tuşuna basınca şerit, sağ alt köşede ~56dp **kırmızı bir daireye** dönüşür; içinde sayı devam eder.
- Daire sürüklenebilir; dokununca şerit geri açılır.
- Titreşim ve yanıp sönme küçük hâlde de devam eder.

### 2.3 Ekran kapalıyken / kilit ekranı
- Overlay kilit ekranında görünmez. Bu yüzden geri sayım başladığında ekran kapalıysa **ekran bir kez uyandırılır** ve kilit ekranında aynı tasarımda bir sayaç gösterilir (full-screen intent ile açılan, `setShowWhenLocked(true)` + `setTurnScreenOn(true)` olan bir Activity).
- Ekran sonra sistemin normal zaman aşımıyla kararır; ekran sürekli açık **tutulmaz** (son dakikayı yemesin).
- Android 14+: `NotificationManager.canUseFullScreenIntent()` kontrol edilir; izin yoksa kurulum sihirbazı ilgili ayara yönlendirir.

---

## 3. Titreşim

| Durum | Titreşim |
|---|---|
| Ekran açık | Her **10 saniyede** bir kısa titreşim |
| Ekran kapalı ("cepte") | Her **3 saniyede** bir kısa titreşim |
| Gece saatleri (varsayılan 00:00–07:00) | Titreşim yok, ekran uyandırma yok; şerit yine görünür |

- Telefonun cepte olup olmadığı güvenilir bilinemediği için **ekran kapalı = cepte** kabul edilir.
- **Hiçbir koşulda ses çalınmaz.** Alarm sesi yok.
- Titreşim aralıkları ve gece saatleri ayarlardan değiştirilebilir.

---

## 4. Arka planda çalışma (kritik)

- Pil takibi bir **foreground service** içinde yapılır (`ACTION_BATTERY_CHANGED`, `ACTION_POWER_CONNECTED`, `ACTION_POWER_DISCONNECTED` dinlenir).
- Android 14+ için servis tipi: `specialUse` (`FOREGROUND_SERVICE_SPECIAL_USE` + manifest'te açıklama). Android 15'in açılışta başlatma kısıtlarıyla uyumlu olduğunu doğrula.
- Android kuralı gereği bildirim panelinde **sessiz, düşük öncelikli** kalıcı bir "Last Call aktif" bildirimi olur. Kanal ayrı tutulur ki kullanıcı istersen gizleyebilsin.
- **Telefon yeniden açılınca otomatik başlar** (`RECEIVE_BOOT_COMPLETED`, ayrıca `MY_PACKAGE_REPLACED` ile güncellemeden sonra da).
- Pil optimizasyonundan muafiyet istenir (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
- **Samsung'a özel:** kurulum sihirbazı, uygulamayı "Hiç uyutulmayan uygulamalar" listesine eklemesi için Samsung'un pil ayarlarına yönlendirir (intent çalışmazsa açık talimat gösterir).
- Uygulamanın kendi pil tüketimi neredeyse sıfır olmalı: sürekli polling yok, sadece sistem yayınları; sayaç sadece geri sayım sırasında çalışır.

---

## 5. Uygulama ekranı (ikona tıklayınca)

### 5.1 İlk açılış: kurulum sihirbazı
Adım adım, her adımda tek tuşla ilgili sistem ayarını açar ve dönüşte durumu kontrol eder:
1. Bildirim izni (Android 13+)
2. Diğer uygulamaların üzerinde gösterme (`SYSTEM_ALERT_WINDOW`)
3. Pil optimizasyonundan muafiyet
4. Kilit ekranında tam ekran gösterme (Android 14+)
5. Samsung: "Hiç uyutulmayan uygulamalar" (sadece Samsung cihazlarda gösterilir)

Son adımda: "Hazır! Şarj %1'e düşünce seni uyaracağım." ve **Test et** tuşu.

### 5.2 Ayarlar ekranı
- **Last Call açık/kapalı** (ana anahtar)
- **Test et:** gerçek görünümle 60 saniyelik deneme sayacı (titreşim dahil, şarjdan bağımsız; şarj takılıysa da çalışır)
- **Dil:** Türkçe / English / Deutsch / Sistem dili (Android 13+ uygulama bazlı dil + `locales_config`; daha eski sürümlerde AppCompat ile)
- **Tetik seviyesi:** %1 (varsayılan) · %2 · %3
- **Akıllı tahmin:** açık/kapalı (kapalıysa sadece tetik seviyesi kullanılır)
- **Titreşim:** ekran açıkken aralık (varsayılan 10 sn), ekran kapalıyken aralık (varsayılan 3 sn), titreşimi tamamen kapat
- **Gece saatleri:** açık/kapalı, başlangıç (00:00), bitiş (07:00)
- **Tam ekranda göster:** açık/kapalı
- **İzin durumu:** her iznin yanında ✓ veya "Düzelt" tuşu
- **Hakkında:** sürüm numarası, "İnternet izni yok, hiçbir veri gönderilmez."

Tasarım: tek sayfa, sade, Material 3, uygulamanın kırmızısı vurgu rengi. Açık ve koyu tema.

---

## 6. Metinler

| Anahtar | Türkçe | English | Deutsch |
|---|---|---|---|
| app_name | Last Call | Last Call | Last Call |
| strip_label | Şarja tak | Plug in | Ladegerät anschließen |
| may_die_now | Her an kapanabilir | Could die any moment | Kann jeden Moment ausgehen |
| charging_ok | Şarj oluyor ✓ | Charging ✓ | Lädt ✓ |
| service_notification | Last Call aktif | Last Call is active | Last Call ist aktiv |
| test_button | Test et | Test | Testen |

(Diğer ayar metinlerini aynı tonla üç dilde üret: kısa, samimi, teknik terim yok.)

---

## 7. İkon

- Adaptive icon: arka plan düz **#E5484D**, ön plan `ic_launcher_foreground.svg` (108×108 grid, beyaz, güvenli alan içinde).
- Monochrome katmanı (Android 13 temalı ikonlar): aynı ön plan.
- SVG'yi VectorDrawable'a çevir (`res/drawable/ic_launcher_foreground.xml`), PNG kullanma.
- `last-call-icon-preview.svg` sadece önizleme ve README içindir.
- Şeritteki küçük batarya ikonu ve bildirim ikonu (beyaz, tek renk) bu ikondan türetilir.

---

## 8. Teknik çerçeve

- **Dil/araçlar:** Kotlin, Jetpack Compose (ayarlar ve sihirbaz), overlay için `ComposeView` veya hafif View, Gradle Kotlin DSL, version catalog.
- **minSdk 26** (Android 8), **targetSdk / compileSdk:** güncel kararlı sürüm.
- **İzinler:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK` (sadece gerekirse).
- **`INTERNET` izni KESİNLİKLE YOK.**
- Ayarlar: SharedPreferences (servis ve alıcılar senkron okuyabilsin diye).
- Paket adı: `app.lastcall.android` (değiştirilebilir).
- Kod yapısı küçük ve okunur: `battery/` (izleme + tahmin), `countdown/` (durum makinesi), `overlay/`, `lockscreen/`, `settings/`, `onboarding/`.
- Geri sayım bir **durum makinesi** olarak modellenir: `Idle → Counting → MayDieNow`, `Charging` her durumdan çıkışı tetikler, `Test` ayrı bir kaynak olarak aynı UI'ı kullanır.
- **Testler:** tahmin algoritması ve durum makinesi için birim testleri (sahte pil verisiyle).

---

## 9. Derleme ve dağıtım (GitHub Actions)

- Her `main` push'unda: derle + testleri çalıştır + APK'yı "artifact" olarak yükle.
- `v*` etiketi (ör. `v1.0.0`) atılınca: imzalı **release APK** üret ve GitHub Release'e ekle (`LastCall-v1.0.0.apk`).
- **İmzalama:** sabit bir keystore kullanılmalı, yoksa arkadaşlar güncellemeyi kuramaz. Keystore base64 olarak GitHub Secrets'ta saklanır (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Keystore oluşturma adımlarını kullanıcıya (yazılımcı değil) adım adım, sade dille anlat; mümkünse bunu da bir workflow ile otomatikleştir.
- README: Türkçe, kurulum adımları ("Bilinmeyen kaynaklardan yükleme" izni, Play Protect uyarısında "Yine de yükle"), ikon önizlemesi.

---

## 10. Kapsam dışı (v1)

- Play Store yayını
- %5 gibi erken uyarılar (Samsung zaten veriyor)
- Ses/alarm
- İstatistik, analitik, reklam, hesap

## 11. Kabul kriterleri

- [ ] Samsung A56'da şarj %1'e düşünce şerit çıkıyor ve 60'tan sayıyor
- [ ] Tam ekran videoda şerit görünüyor
- [ ] Ekran kapalıyken ekran bir kez açılıyor, kilit ekranında sayaç görünüyor, 3 sn'de bir titreşiyor
- [ ] Son 10 saniyede şerit yanıp sönüyor
- [ ] 0'da "Her an kapanabilir" kalıyor
- [ ] Şarja takınca şerit kayboluyor; çıkarınca (hâlâ %1'de) yeniden başlıyor
- [ ] Küçültme ve geri açma çalışıyor
- [ ] Gece 00:00–07:00 titreşim yok
- [ ] Telefon yeniden başlatılınca servis kendiliğinden çalışıyor
- [ ] Test tuşu şarj durumundan bağımsız çalışıyor
- [ ] Üç dil doğru görünüyor
- [ ] APK GitHub Actions'ta üretiliyor, internet izni yok
