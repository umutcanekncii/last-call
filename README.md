# Last Call

<img src="design/last-call-icon-preview.png" width="120" alt="Last Call ikonu">

Telefonunun şarjı bitmeden yaklaşık 1 dakika önce ekranın altında **60'tan geriye sayan**, şarja takana kadar kaybolmayan minimal bir Android uygulaması.

- Samsung Galaxy A56 için tasarlandı; Android 8 ve üstü tüm telefonlarda çalışır.
- Türkçe, İngilizce, Almanca.
- **İnternet izni yok.** Hiçbir veri hiçbir yere gönderilmez.

## Kurulum (telefona)

1. [Releases](../../releases) sayfasından en yeni `LastCall-x.y.z.apk` dosyasını telefona indir.
2. Dosyaya dokun. Telefon "bilinmeyen kaynaklardan yükleme" izni isterse, tarayıcıya (ya da dosyalar uygulamasına) bu izni ver.
3. Google Play Protect uyarı verirse **"Yine de yükle"** de. (Uygulama Play Store'da olmadığı için bu uyarı normal.)
4. Last Call'u aç ve kurulum adımlarını takip et.
5. Son adımda **Test et** ile nasıl göründüğünü dene.

## Nasıl çalışır

- Şarj **%1'e** düştüğünde (ya da akıllı tahmin "yaklaşık 1 dakika kaldı" dediğinde) altta kırmızı bir şerit çıkar ve 60'tan sayar.
- Ekran açıkken her 10 saniyede, ekran kapalıyken her 3 saniyede bir titrer. Ses yok.
- Ekran kapalıysa ekranı bir kez açar ve kilit ekranında sayar.
- Son 10 saniyede şerit yanıp söner; 0'da "Her an kapanabilir" yazar.
- Şarja takınca kaybolur.
- Gece 00:00–07:00 arası titreşmez (ayarlardan değiştirilebilir).

Tüm detaylar: [SPEC.md](SPEC.md)

## Geliştirme

APK'yı GitHub Actions otomatik üretir:

- `main` dalına her gönderimde → **Actions** sekmesinde indirilebilir APK.
- Her gönderimde `version.txt` içindeki sürüm (ör. `0.1.0`) **Releases** sayfasında yayınlanır. Yeni sürüm için bu dosyadaki numarayı artır.

Kalıcı imza anahtarı için repo ayarlarında şu GitHub Secrets tanımlanmalı:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Tanımlı değilse geçici bir anahtarla derlenir (test için yeterli, ama güncellemeler eski sürümün üstüne kurulamaz).
