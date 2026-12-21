# LifeOS

[![CI](https://github.com/Bahartslk/LifeOS/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/Bahartslk/LifeOS/actions/workflows/ci.yml)

LifeOS; görevlerini, toplantılarını ve seyahatlerini tek yerde toplayan, yapay zekâ destekli bir kişisel yaşam asistanıdır. Bir staj projesi olarak geliştirildi ve üç parçadan oluşur: Android uygulaması, onu besleyen API ve yöneticiler için bir web paneli.

## İçindekiler

- [Projenin amacı](#projenin-amacı)
- [Özellikler](#özellikler)
- [Ekran görüntüleri](#ekran-görüntüleri)
- [Teknolojiler](#teknolojiler)
- [Mimari](#mimari)
- [Veritabanı](#veritabanı)
- [Yapay zekâ nasıl kullanılıyor](#yapay-zekâ-nasıl-kullanılıyor)
- [Güvenlik](#güvenlik)
- [Testler ve CI](#testler-ve-ci)
- [Kurulum](#kurulum)
- [Bilinen sınırlar](#bilinen-sınırlar)
- [Gelecek planları](#gelecek-planları)
- [Belgeler](#belgeler)

## Projenin amacı

Yapılacaklar bir uygulamada, seyahat planı başka bir uygulamada, hatırlatmalar üçüncüsünde durunca günün bütününü görmek zorlaşıyor. LifeOS bunları tek hesapta birleştirir. Asistan da görevlerini ve seyahatlerini birlikte görür; "Bugün neye odaklanmalıyım?" sorusuna senin gününe bakarak cevap verir.

Projede iki ilke korunur:

- **Karar kullanıcınındır.** Yapay zekâ öneri hazırlar, kullanıcı onaylamadan hiçbir şey kaydedilmez.
- **Uydurma veri gösterilmez.** Bir bilgi yoksa uygulama o bölümü gizler veya boş durumunu gösterir.

## Özellikler

| Bölüm | Neler yapılabiliyor |
| --- | --- |
| **Hesap** | Kayıt, giriş, e-postayla gelen 6 haneli kodla şifre sıfırlama, şifre değiştirme, hesabı bütün verileriyle silme |
| **Ana Sayfa** | Bugünün görevleri, yaklaşan seyahat ve hızlı işlemler |
| **Ajanda** | Görev ve toplantı ekleme, düzenleme, tamamlama, silme; takvim; öncelik ve kategori |
| **Arama** | Bütün görevlerin başlık ve açıklamasında Türkçe harflere duyarlı arama; durum, kategori ve öncelik filtreleri |
| **Seyahat** | Seyahat listesi ve detayları; ad, yer ve tarih düzenleme, silme; formdan yapay zekâ ile günlük program, ipuçları, bütçe dağılımı ve valiz listesi |
| **AI Asistan** | Günün özeti ve önerilen sıra; sohbet; sohbetten onaylı görev ekleme, erteleme ve tamamlama; mesajı sesle yazma |
| **Haftalık rapor** | Son 7 günün sayıları ve grafiği; istenirse kısa bir yapay zekâ yorumu |
| **Bildirimler** | Görev ve toplantı hatırlatmaları, saat 08.00'de sabah özeti |
| **Profil** | Ad, tema (açık, koyu, sistem) ve bildirim tercihleri |
| **Yönetim paneli** | Yöneticiler için salt okunur özet sayılar, kullanıcı listesi ve kullanıcı ayrıntısı |

## Ekran görüntüleri

Görüntüler yerel ortamda, uydurma demo verisiyle alındı.

| Ana Sayfa | Ajanda | Görev arama |
| :---: | :---: | :---: |
| <img src="docs/images/ana-sayfa.png" width="240" alt="Ana Sayfa: günün özeti ve hızlı işlemler"> | <img src="docs/images/ajanda.png" width="240" alt="Ajanda: görev sayıları ve aylık takvim"> | <img src="docs/images/gorev-arama.png" width="240" alt="Görev arama: istanbul araması, filtreler ve üç sonuç"> |

| Sohbette görev kartı | Seyahat planı | Haftalık rapor |
| :---: | :---: | :---: |
| <img src="docs/images/sohbet-gorev-karti.png" width="240" alt="Sohbet: asistanın hazırladığı ve onay bekleyen görev kartı"> | <img src="docs/images/seyahat-plani.png" width="240" alt="Seyahat detayı: plan özeti ve günlük program"> | <img src="docs/images/haftalik-rapor.png" width="240" alt="Haftalık rapor: tamamlanan görevler ve günlük çubuk grafik"> |

**Yönetim paneli**

<img src="docs/images/admin-paneli.png" width="760" alt="Yönetim paneli: kullanıcı ve görev sayıları">

## Teknolojiler

| Katman | Teknoloji |
| --- | --- |
| Mobil | Kotlin 2.1, Compose Multiplatform, Material 3, Koin, Ktor Client, Kotlinx Serialization, DataStore, Coil |
| Backend | Node.js 22, NestJS 10, TypeScript, Prisma 5, Swagger |
| Veritabanı | PostgreSQL 16 |
| Yönetim paneli | React 19, TypeScript, Vite, React Router 7, düz CSS |
| Yapay zekâ | Google Gemini API |
| Bildirim ve e-posta | Firebase Cloud Messaging, Brevo |
| Altyapı | Docker Compose (yerel), Render (canlı backend ve veritabanı), GitHub Actions (CI) |

## Mimari

```mermaid
flowchart LR
    App["Android uygulaması<br/>Compose Multiplatform"] -->|"REST + JWT"| Api
    Admin["Yönetim paneli<br/>React"] -->|"REST + JWT<br/>ADMIN rolü"| Api

    subgraph Backend["Backend (NestJS)"]
        Api["Controller ve guard"] --> Service["Service<br/>iş kuralları"]
        Service --> Repo["Repository<br/>Prisma"]
        Service --> Ai["AI modülü"]
        Scheduler["Hatırlatma zamanlayıcısı<br/>dakikada bir"] --> Service
    end

    Repo --> Db[("PostgreSQL")]
    Ai --> Gemini["Gemini API"]
    Service --> Fcm["Firebase<br/>Cloud Messaging"]
    Service --> Mail["Brevo<br/>e-posta"]
    Fcm -.->|"bildirim"| App
```

- **Özelliğe göre klasörleme:** Mobilde her özellik (`auth`, `planner`, `travel`, `ai`...) kendi `presentation`, `domain` ve `data` katmanlarını taşır. Backend'de her modülün kendi controller, service ve repository dosyaları vardır.
- **Clean Architecture ve MVVM:** Bağımlılıklar içe doğrudur. Ekranlar durumu ViewModel'den alır, veri kaynağına doğrudan erişmez.
- **Değiştirilebilir dış servisler:** Gemini, e-posta ve bildirim ayrı arayüzlerin arkasındadır. Testlerde sahteleriyle değiştirilirler.

```
LifeOS/
├── mobile/    Kotlin / Compose Multiplatform uygulaması
├── backend/   NestJS API, Prisma şeması ve migration'lar
├── admin/     React yönetim paneli
├── docs/      Ürün, mimari, API ve dağıtım belgeleri
├── design/    Tasarım görselleri
└── docker/    Yerel PostgreSQL ve backend için Docker Compose
```

## Veritabanı

```mermaid
erDiagram
    users ||--o{ refresh_tokens : "oturumları"
    users ||--o{ password_reset_codes : "sıfırlama kodları"
    users ||--o{ device_tokens : "cihazları"
    users ||--o{ notification_deliveries : "gönderilen bildirimler"
    users ||--o{ task_lists : "listeleri"
    users ||--o{ tasks : "görevleri"
    users ||--o{ trips : "seyahatleri"
    users ||--o{ ai_chat_usage : "günlük sohbet sayacı"
    users ||--o{ ai_trip_plan_usage : "günlük plan sayacı"
    users ||--o{ ai_weekly_comment_usage : "günlük yorum sayacı"
    task_lists |o--o{ tasks : "içerir"
    trips ||--o{ itinerary_items : "programı"
    tasks |o--o| itinerary_items : "bağlı görev"

    users {
        uuid id PK
        string email UK
        string password_hash
        string display_name
        string timezone
        enum role
    }
    tasks {
        uuid id PK
        uuid user_id FK
        uuid task_list_id FK
        string title
        date due_date
        time due_time
        enum type
        enum priority
        enum category
        enum status
        int reminder_minutes_before
        timestamptz completed_at
        timestamptz deleted_at
    }
    trips {
        uuid id PK
        uuid user_id FK
        string title
        string destination
        date start_date
        date end_date
        jsonb ai_plan
        timestamptz deleted_at
    }
    itinerary_items {
        uuid id PK
        uuid trip_id FK
        uuid task_id FK
        date date
        enum day_period
        string title
    }
```

Şemada önemli alanlar gösterilir; tamamı [`schema.prisma`](backend/prisma/schema.prisma) dosyasındadır. Görev ve seyahat silmek yumuşak silmedir (`deleted_at`). Hesap silmek ise kalıcıdır: kullanıcıya ait bütün satırlar veritabanından silinir.

## Yapay zekâ nasıl kullanılıyor

| Özellik | Gemini'ye giden bilgi | Kullanıcı başına günlük sınır |
| --- | --- | --- |
| Günün özeti | Görev ve seyahat özeti | Ayrı sınır yok; tam özet uygulama açıkken o gün saklanır, yenile düğmesi yeni istek gönderir |
| Sohbet | Mesaj, son en fazla 8 konuşma satırı, görev ve seyahat özeti | 5 mesaj |
| Seyahat planı | Yalnızca formdaki bilgiler | 3 plan |
| Haftalık rapor yorumu | Yalnızca sayılar, görev başlığı gitmez | 3 yorum |

**Onaysız kayıt yok.** Asistan "Cuma 18.00 spor ekle" gibi bir istekte görevi bir kart olarak hazırlar. Görev ancak "Ajandaya ekle" düğmesine dokununca kaydedilir. "Dişçi randevumu yarına ertele" veya "Kitap okuma görevini tamamladım" gibi isteklerde de değişikliği gösteren bir kart gelir ve "Onayla" denmeden hiçbir şey değişmez. Gemini görev kimliğini görmez, yalnızca geçici bir numara seçer; numarayı sunucu gerçek göreve çevirir. Sohbetten görev silinemez. Seyahat planı da önce önizleme olarak gelir. Gemini'nin veritabanına erişimi yoktur.

**Cevaplar denetlenir.** Her cevap sunucuda bir şemaya göre kontrol edilir; eksik veya bozuk cevap gösterilmez. Raporun sayılarını, plan tarihlerini ve bütçenin toplamını yapay zekâ değil kod hesaplar.

**Sınırlar adildir.** Günlük haklar kullanıcının kendi saat dilimine göre gece yarısı yenilenir. Yapay zekâ cevap veremezse kullanılan hak geri verilir.

**Veri gizliliği**

- İstek yalnızca o kullanıcının verisiyle hazırlanır. "Görev ve seyahat özeti"; görünen adı, saat dilimini, sınırlı sayıda görevin başlık, tarih, öncelik ve yerini, sohbette ayrıca en fazla 40 açık görevin başlık ve tarihini, seyahatlerin temel bilgilerini içerir. E-posta adresi ve görev açıklamaları gönderilmez.
- Sohbet metni sunucuda saklanmaz, yalnızca günlük mesaj sayısı tutulur.
- Sesle yazmada konuşmayı telefonun kendi konuşma tanıma servisi yazıya çevirir. LifeOS sesi almaz, kaydetmez ve mikrofon izni istemez.
- Gönderilen bilgiler Google'ın Gemini API koşullarına tabidir.

**Model seçimi.** Önce `gemini-3.5-flash` denenir. Kotası dolmuş veya yoğunsa sırayla `gemini-2.5-flash` ve `gemini-3.5-flash-lite` modellerine geçilir. Kodda ikinci bir sağlayıcı için OpenRouter bağdaştırıcısı da bulunur, ancak canlı kurulumda kullanılmaz.

Ayrıntılar: [docs/09-ai-features.md](docs/09-ai-features.md)

## Güvenlik

- **Şifreler** bcrypt ile özetlenir. Şifre sıfırlama kodları da özet olarak saklanır, 15 dakika geçerlidir ve birkaç yanlış denemeden sonra kapanır.
- **Oturum:** Erişim anahtarı RS256 imzalı bir JWT'dir ve 15 dakika geçerlidir. Yenileme anahtarı her kullanımda değişir ve veritabanında yalnızca özeti durur. Eski bir yenileme anahtarı yeniden kullanılırsa o oturum tamamen kapatılır.
- **Telefondaki oturum:** Android uygulaması erişim ve yenileme anahtarlarını AES-GCM ile şifreleyip saklar. Şifreleme anahtarı Android Keystore'dadır ve uygulama dışına çıkmaz. Kayıt çözülemezse oturum kapatılır ve giriş ekranı açılır. Uygulama verisi buluta yedeklenmez ve yeni telefona aktarılmaz.
- **Veri ayrımı:** Her sorgu, giriş yapan kullanıcıya göre süzülür. Başkasının görevine veya seyahatine erişmek isteyen `404` alır.
- **Yönetici yetkisi** her istekte veritabanından okunur. API üzerinden yönetici olunamaz. Panel, kullanıcıların görev ve seyahat içeriklerini göstermez, oturum anahtarlarını yalnızca bellekte tutar.
- **İstek denetimi:** Beklenmeyen alanlar reddedilir. Giriş, kayıt ve şifre işlemlerinde IP başına istek sınırı vardır. Güvenlik başlıkları Helmet ile eklenir.
- **Gizli bilgiler** depoda tutulmaz. Yerelde `.env` dosyasında, canlıda barındırma hizmetinin ortam değişkenlerinde durur. Arama metni sunucu günlüğüne yazılmaz.

## Testler ve CI

21 Aralık 2026 itibarıyla:

| Bölüm | Test sayısı | Komut |
| --- | ---: | --- |
| Backend, birim ve HTTP testleri | 786 | `npm test` |
| Backend, uçtan uca testler | 30 | `npm run test:e2e` |
| Yönetim paneli | 117 | `npm test` |
| Mobil, birim testleri | 412 | `./gradlew :composeApp:testDebugUnitTest` |

Uçtan uca testler, API'yi gerçek bir PostgreSQL ve gerçek migration'larla çalıştırır. Kayıt, oturum yenileme, görev, Türkçe arama, haftalık rapor, sohbetten onaylı görev değişikliği, seyahat, kullanıcılar arası veri ayrımı, yönetici yetkisi ve hesap silme akışlarını denetler. Gemini, e-posta ve bildirim servislerinin yerinde sahteleri vardır.

Sohbetin 20 Türkçe cümleyle yapılan doğruluk ölçümü ayrı bir komuttur (`npm run eval:chat`), CI'da çalışmaz. Sonuç ve sınırları: [docs/18-chat-evaluation.md](docs/18-chat-evaluation.md)

GitHub Actions her pull request'te ve `master`'a her aktarımda üç işi çalıştırır:

- **Backend:** lint, birim testleri, uçtan uca testler, build
- **Yönetim paneli:** testler, tip denetimi, lint, build
- **Mobil:** birim testleri

## Kurulum

Gerekenler: Node.js 22.22 veya üstü (22.x), Docker, JDK 17, Android Studio ve Android 8.0 (API 26) veya üstü bir emülatör ya da telefon.

### 1. Backend

```bash
cd backend
npm install
cp .env.example .env
docker compose -f ../docker/docker-compose.yml up postgres -d
npx prisma migrate deploy
npm run start:dev
```

Başlatmadan önce `.env` içinde `DATABASE_URL` ve JWT anahtar çiftini doldur; anahtarın nasıl üretileceği `.env.example` içinde yazar. API `http://localhost:3000`, Swagger ise `http://localhost:3000/api/docs` adresinde açılır.

Gemini, Brevo ve Firebase anahtarları isteğe bağlıdır. Anahtar yoksa uygulamanın geri kalanı çalışır: yapay zekâ ekranları hata gösterir, e-posta ve bildirimler ise gönderilmeyip yerel günlüğe yazılır.

### 2. Android uygulaması

`mobile/` klasörünü Android Studio ile aç ve `composeApp` yapılandırmasını çalıştır. Komut satırından:

```bash
cd mobile
./gradlew :composeApp:installDebug
```

Debug sürümü, emülatörden bilgisayarındaki backend'e (`10.0.2.2:3000`) bağlanır. Release sürümü canlı backend'i kullanır.

### 3. Yönetim paneli

```bash
cd admin
npm install
npm run dev
```

Panel `http://localhost:5173` adresinde açılır. Giriş için yönetici rolü olan bir hesap gerekir; ayrıntılar [admin/README.md](admin/README.md) dosyasındadır.

### 4. Uçtan uca testler

```bash
cd backend
docker compose -f ../docker/docker-compose.yml --profile test up postgres-test -d --wait
npm run test:e2e
docker compose -f ../docker/docker-compose.yml --profile test rm -sf postgres-test
```

Testler, verisi yalnızca bellekte duran ayrı bir veritabanı kullanır; geliştirme veritabanına dokunmaz. Ayrıntılar [backend/README.md](backend/README.md#end-to-end-tests) dosyasındadır.

## Bilinen sınırlar

- **iOS:** Ortak kod iOS'u da hedefler, ancak iOS uygulaması henüz derlenip denenmedi. Bildirimler ve sesle yazma yalnızca Android'dedir. Oturum anahtarları iOS'ta henüz şifrelenmez.
- **İnternet gerekir:** Çevrimdışı kullanım yoktur.
- **Canlı sunucu uyuyabilir:** Backend ücretsiz bir planda çalışır. Bir süre kullanılmayınca kapanır ve ilk istek yaklaşık bir dakika sürebilir. Sunucu uykudayken hatırlatmalar da gönderilmez.
- **Yapay zekâ kotası:** Gemini'nin ücretsiz kotası dolarsa yapay zekâ özellikleri o gün için hata verebilir. Diğer bölümler çalışmaya devam eder.
- **Henüz yok:** Sohbet geçmişi, görev listesi yönetimi, alt görevler, tekrarlayan görevler, paylaşım ve Google ile giriş.
- **Seyahat programı:** Günlük programın tek tek maddeleri uygulamadan düzenlenemez. Seyahatin yeri veya tarihi değişince yapay zekâ planı yeniden hazırlanmaz.
- **Arama** en fazla 1000 sonuç gösterir.

## Gelecek planları

1. Uygulamayı gerçek Android telefonlarda ve ekran okuyucuyla kapsamlı denemek
2. iOS uygulamasını derleyip yayımlanabilir hale getirmek
3. iOS'ta oturum anahtarlarını Keychain ile korumak
4. Seyahat programının maddelerini uygulamadan düzenlemek
5. Sohbet geçmişi, tekrarlayan görevler ve görev listeleri
6. Seyahat hatırlatmaları
7. Mağaza yayını kararı verilirse gizlilik politikası sayfası ve web üzerinden hesap silme

Yol haritasının tamamı: [docs/11-roadmap.md](docs/11-roadmap.md)

## Belgeler

| Belge | İçerik |
| --- | --- |
| [Ürün vizyonu](docs/02-product-vision.md) | Projenin hedefi |
| [Mimari](docs/12-project-architecture.md) | Katmanlar ve teknik kararlar |
| [Veritabanı tasarımı](docs/14-database-design.md) | Tablolar ve ilişkiler |
| [API tasarımı](docs/15-api-design.md) | Endpoint'ler ve hata biçimi |
| [Sohbet ölçümü](docs/18-chat-evaluation.md) | 20 Türkçe cümleyle yapılan doğruluk ölçümü ve sınırları |
| [Dağıtım rehberi](docs/17-deployment-guide.md) | Render kurulumu ve release APK |
| [Geliştirme kuralları](CLAUDE.md) | Kod ve mimari kuralları |
