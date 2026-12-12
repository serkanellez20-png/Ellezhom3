# Ada - APK nasıl alınır

## Derleme (bilgisayardan, yaklaşık 10 dakika)
1. github.com adresinde ücretsiz hesap aç, "New repository" ile boş bir depo oluştur (Private olabilir).
2. Zip dosyasını aç. AdaIsland klasörünün İÇİNDEKİLERİ depoya yükle ("uploading an existing file").
3. `.github` gizli klasördür. Yüklenmediyse: "Add file > Create new file", ad olarak
   `.github/workflows/apk.yml` yaz, zip içindeki apk.yml içeriğini yapıştır ve kaydet.
4. "Actions" sekmesinde "APK" işinin yeşil olmasını bekle.
5. İşe tıkla, en altta "Artifacts > AdaIsland-apk" dosyasını indir. İçinde app-debug.apk var.
6. İş kırmızı olursa hata satırlarını bana gönder, düzelteyim.

## Telefona kurulum (Galaxy S23)
1. APK'yı telefona aktar ve aç. "Bilinmeyen uygulamaları yükle" iznini ver.
   Samsung "Otomatik Engelleyici" açıksa kurulum için geçici olarak kapatman gerekir
   (Ayarlar > Güvenlik ve gizlilik); kurduktan sonra tekrar aç.
2. Ada'yı aç, ekrandaki 2. adımı dene. İzin gri görünürse 1. adıma dön:
   uygulama bilgisi > sağ üstteki üç nokta > "Kısıtlı ayarlara izin ver".
3. 2, 3 ve 4. adımları tamamla, "Adayı test et" düğmesine bas.
4. Ada ön kameraya denk gelmiyorsa "Dikey konum" kaydırıcısını ayarla.

## Bilinmesi gerekenler
- Ada yalnızca gösterilecek bir bildirim varken görünür ve yatay ekranda gizlenir.
- Arama ve yanıtlama düğmeleri, ilgili uygulamanın bildiriminde varsa çalışır.
- Bu bir deneme (debug) sürümüdür. Yeni derlemeyi kurmadan önce eskisini kaldırman gerekebilir.
- Uygulamanın internet izni yoktur; bildirimler telefondan dışarı çıkmaz.
