# Timeline Viewer — Jira Planı

> **Ölçek**: Story Point (Fibonacci: 1-2-3-5-8-13-21)
> **1 SP ≈ 1-2 saat | 3 SP ≈ 1 gün | 8 SP ≈ 1 hafta**
> **Türler**: 🟣 Epic · 🔵 Story · ⬜ Subtask · 🟡 Task (teknik/altyapı)
>
> **Hazırlanma tarihi**: 2026-02-23

---

## 🟣 EPIC-1 · Temel Veri Yönetimi

> *Kullanıcı, EM/SM/CM hiyerarşisini oluşturabilmeli, güncelleyebilmeli ve silebilmeli.*

### 🔵 STORY-1.1 · EM yönetimi
**"Kullanıcı olarak, üretim koşusu veya yapım sürecini temsil eden EM'ler oluşturmak, görüntülemek ve silmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ EM domain sınıfı tasarımı (`@Entity`, alanlar, ilişkiler) | 2 |
| ⬜ `EMRepository` + `findByName` custom query | 2 |
| ⬜ `TimelineService` EM CRUD metodları | 3 |
| ⬜ `TimelineController` REST endpoint'leri (`GET /ems`, `POST /ems`) | 2 |
| ⬜ EM sınır yönetimi (SM oluşturma/silinmesinde otomatik expand) | 3 |
| **Toplam** | **12** |

---

### 🔵 STORY-1.2 · SM yönetimi + çakışma validasyonu
**"Kullanıcı olarak, bir EM içindeki zaman aralıklarını (SM) yönetmek istiyorum — ama aynı EM'deki SM'ler kesinlikle çakışmamalı."**

| Subtask | SP |
|---|---|
| ⬜ SM domain sınıfı (`emId` FK, `startTime`/`endTime`, name) | 2 |
| ⬜ `SMRepository` + `findOverlappingSMs` JPQL query | 3 |
| ⬜ SM oluşturma validasyonu (çakışma kontrolü + EM bound expand) | 5 |
| ⬜ SM güncelleme + silme (EM bound recalculate) | 3 |
| ⬜ REST endpoint'leri (`POST /sms`, `GET /sms/{id}`) | 2 |
| **Toplam** | **15** |

---

### 🔵 STORY-1.3 · CM yönetimi + ebeveyn kuralları
**"Kullanıcı olarak, SM içindeki alt aralıkları (CM) yönetmek istiyorum — CM'ler SM başlangıcından önce başlayamaz ama SM'yi aşabilir."**

| Subtask | SP |
|---|---|
| ⬜ CM domain sınıfı (`smId` FK, sınır kuralları) | 2 |
| ⬜ `CMRepository` + `findOverlappingCMs` query | 3 |
| ⬜ CM oluşturma validasyonu (`startTime >= SM.startTime`, çakışma) | 3 |
| ⬜ CM güncelleme ve silme | 2 |
| ⬜ REST endpoint'leri | 2 |
| **Toplam** | **12** |

---

### 🔵 STORY-1.4 · Ad tabanlı sorgulama
**"Kullanıcı 'E1', 'SM3' dediğinde sistem isim alanına göre arama yapmalı, veritabanı ID'sine göre değil."**

| Subtask | SP |
|---|---|
| ⬜ `findByName` metodları üç repo'ya da eklenmesi | 2 |
| ⬜ Service'de isim → nesne lookup wrapper'ları | 2 |
| ⬜ Hata mesajı: "SM5 bulunamadı" | 1 |
| **Toplam** | **5** |

---

**EPIC-1 Toplam: ~44 SP · Tahmini süre: 3-4 hafta (1 kişi)**

---

## 🟣 EPIC-2 · Timeline Görselleştirme

> *Kullanıcı, EM/SM/CM hiyerarşisini etkileşimli SVG timeline üzerinde görebilmeli.*

### 🔵 STORY-2.1 · Temel timeline render
**"Kullanıcı olarak, tüm EM'leri ve altındaki SM/CM'leri görsel çubuklar halinde görmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ SVG canvas layout (ROW_HEIGHT, LABEL_WIDTH, scaling) | 5 |
| ⬜ EM satırları ve etiketleri | 3 |
| ⬜ SM çubukları (köşeli bracket `[...]` görünümü, amber renk) | 3 |
| ⬜ CM çubukları (SM içinde, kahverengi, striped pattern) | 3 |
| ⬜ X ekseni: zaman ticks + `HH:MM:SS` format | 3 |
| **Toplam** | **17** |

---

### 🔵 STORY-2.2 · Tooltip ve etkileşim
**"Kullanıcı olarak, herhangi bir çubuğun üzerine geldiğimde başlangıç/bitiş zamanını ve süresini görmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ Hit detection (`getHitInfo(x, y)`) | 3 |
| ⬜ Tooltip bileşeni (EM→SM→CM path, zaman, delta) | 3 |
| ⬜ Hover state management | 2 |
| **Toplam** | **8** |

---

### 🔵 STORY-2.3 · Marker (referans noktası) aracı
**"Kullanıcı olarak, timeline'da bir referans noktası koyabilmek ve diğer olayların bu noktaya göre delta sürelerini görmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ Double-click ile marker set etme | 2 |
| ⬜ Marker vertical line render'ı | 2 |
| ⬜ Tooltip'lerde Δ (delta) hesaplama ve gösterimi | 3 |
| **Toplam** | **7** |

---

### 🔵 STORY-2.4 · İstatistik paneli
**"Kullanıcı olarak, toplam EM/SM/CM sayısını ve timeline'ın toplam süresini görmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ Alt panel bileşeni | 2 |
| ⬜ Toplam süre hesabı (dakika cinsinden) | 1 |
| **Toplam** | **3** |

---

**EPIC-2 Toplam: ~35 SP · Tahmini süre: 2-3 hafta (1 kişi)**

---

## 🟣 EPIC-3 · AI Chat Entegrasyonu

> *Kullanıcı, doğal dil ile timeline verilerine soru sorabilmeli ve veri üzerinde işlem yaptırabilmeli.*

### 🔵 STORY-3.1 · Spring AI altyapısı
**"Geliştirici olarak, OpenRouter üzerindeki LLM modellerini Spring AI aracılığıyla kullanabilmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `pom.xml` Spring AI 1.1.2 bağımlılıkları | 1 |
| ⬜ `application.yml` OpenAI uyumlu yapılandırma (api-key, base-url, model) | 2 |
| ⬜ `ChatClientConfiguration` bean | 2 |
| ⬜ OpenRouter header interceptor (`HTTP-Referer`, `X-Title`) | 3 |
| ⬜ `RestClientCustomizer` pattern ile header inject | 2 |
| **Toplam** | **10** |

---

### 🔵 STORY-3.2 · AI Tool Definitions (31 araç)
**"AI asistan olarak, timeline verilerini sorgulayabilmek ve değiştirebilmek için araçlara ihtiyacım var."**

| Subtask | SP |
|---|---|
| ⬜ EM query tools (getAllEMs, getEMById, getEMByName, countEMs) | 3 |
| ⬜ SM query tools (7 araç: byId, byName, forEM, active at time, count) | 5 |
| ⬜ CM query tools (7 araç: byId, byName, forSM, active at time, count) | 5 |
| ⬜ CRUD tools (createEM/SM/CM, updateEM/SM/CM, deleteEM/SM/CM) | 8 |
| ⬜ Utility tools (getCurrentDateTime, getTimelineStats, getServerInfo) | 2 |
| ⬜ `ToolCallbackConfig` + `MethodToolCallbackProvider` wiring | 2 |
| **Toplam** | **25** |

---

### 🔵 STORY-3.3 · Session tabanlı sohbet geçmişi
**"Kullanıcı olarak, 'onun SM'leri neler?' gibi bağlamsal sorular sorabilmek istiyorum — AI önceki mesajları hatırlamalı."**

| Subtask | SP |
|---|---|
| ⬜ `ChatSession` modeli (message history list) | 2 |
| ⬜ `Map<sessionId, ChatSession>` session store | 2 |
| ⬜ Max 20 mesaj FIFO trimming | 2 |
| ⬜ 30 dakika TTL + 5 dakikada bir temizlik (`@Scheduled`) | 3 |
| ⬜ `AIController` + session clear endpoint | 2 |
| **Toplam** | **11** |

---

### 🔵 STORY-3.4 · Frontend chat arayüzü
**"Kullanıcı olarak, doğal dil mesajları yazıp AI'dan anında yanıt alabileceğim bir panel istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `ChatPanel.tsx` temel bileşen (input, send button) | 3 |
| ⬜ Mesaj geçmişi scrollable list (user/assistant ayırt edici) | 2 |
| ⬜ Loading animasyonu (typing indicator) | 1 |
| ⬜ Örnek sorgular / hoşgeldin ekranı | 2 |
| ⬜ Ctrl+Enter / Cmd+Enter gönderme | 1 |
| ⬜ Session yönetimi frontend'de (sessionId saklama) | 2 |
| **Toplam** | **11** |

---

**EPIC-3 Toplam: ~57 SP · Tahmini süre: 4-5 hafta (1 kişi)**

---

## 🟣 EPIC-4 · Ses Tanıma (Speech-to-Text)

> *Kullanıcı, mikrofonla konuşarak AI'a soru sorabilmeli.*

### 🔵 STORY-4.1 · Whisper server entegrasyonu
**"Geliştirici olarak, ses dosyalarını metne çevirmek için Whisper API'yi kullanmak istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `SpeechService` + Whisper HTTP client | 3 |
| ⬜ `SpeechController` (`POST /speech/transcribe`, `GET /speech/health`) | 2 |
| ⬜ `SpeechProperties` yapılandırması (`whisper-url`, `model`, `enabled`) | 2 |
| ⬜ Docker Whisper kurulum script'leri (`start-whisper.sh`, `.ps1`) | 2 |
| **Toplam** | **9** |

---

### 🔵 STORY-4.2 · Mikrofon kaydı ve UI
**"Kullanıcı olarak, bir mikrofon butonuna basarak konuşmak ve transkripti chat'e göndermek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `useSpeechRecording` hook (MediaRecorder API) | 5 |
| ⬜ `MicrophoneButton.tsx` (recording/idle/error state) | 2 |
| ⬜ Ses blob'unu API'ye gönderme ve yanıt işleme | 2 |
| **Toplam** | **9** |

---

### 🔵 STORY-4.3 · Ses ayarları
**"Kullanıcı olarak, ses dilini seçebilmeli ve 'auto-send' modunu açıp kapatabilmeliyim."**

| Subtask | SP |
|---|---|
| ⬜ `SpeechSettings.tsx` (dil dropdown, auto-send toggle) | 3 |
| ⬜ Auto-send modu: transkript → otomatik gönderim | 2 |
| ⬜ Manuel mod: transkript → input'a doldurma | 1 |
| **Toplam** | **6** |

---

**EPIC-4 Toplam: ~24 SP · Tahmini süre: 2 hafta (1 kişi)**

---

## 🟣 EPIC-5 · AI Model Yönetimi

> *Kullanıcı, farklı LLM modelleri arasında geçiş yapabilmeli.*

### 🔵 STORY-5.1 · Model seçimi
**"Kullanıcı olarak, OpenRouter'daki mevcut modeller arasından seçim yapabilmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `ModelService` (mevcut model, model listesi, seçim) | 3 |
| ⬜ `ModelController` REST endpoint'leri | 2 |
| ⬜ OpenRouter model listesi cache (5 dakika TTL) | 2 |
| **Toplam** | **7** |

---

### 🔵 STORY-5.2 · Model Selector UI
**"Kullanıcı olarak, chat panelinde bir dropdown'dan model seçebilmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ `ModelSelector.tsx` dropdown bileşeni | 3 |
| ⬜ Mevcut model gösterimi + liste yenileme butonu | 2 |
| ⬜ Filter checkbox'ları (sadece function-calling destekleyenler) | 2 |
| **Toplam** | **7** |

---

**EPIC-5 Toplam: ~14 SP · Tahmini süre: 1 hafta (1 kişi)**

---

## 🟣 EPIC-6 · Live Feed (Canlı Yayın Simülasyonu)

> *Kullanıcı, timeline verilerinin gerçek zamanlı ilerlediğini SSE stream üzerinden izleyebilmeli.*

### 🔵 STORY-6.1 · SSE tabanlı canlı akış
**"Kullanıcı olarak, timeline'ın gerçek zamanlı güncellendiğini görmek istiyorum."**

| Subtask | SP |
|---|---|
| ⬜ SSE endpoint (`GET /api/timeline/live/stream`) | 3 |
| ⬜ `useLiveFeed` hook (EventSource, yeniden bağlanma) | 3 |
| ⬜ Veri geldiğinde timeline'ın otomatik güncellenmesi | 2 |
| **Toplam** | **8** |

---

### 🔵 STORY-6.2 · Oynatma kontrolleri
**"Kullanıcı olarak, canlı akışı başlatabilmeli, durdurabilmeli, sıfırlayabilmeli ve hızını ayarlayabilmeliyim."**

| Subtask | SP |
|---|---|
| ⬜ Start/stop/reset endpoint'leri + servis mantığı | 3 |
| ⬜ Hız çarpanı (`PUT /live/speed?multiplier=2.0`) | 2 |
| ⬜ Frontend oynatma kontrol UI | 3 |
| **Toplam** | **8** |

---

**EPIC-6 Toplam: ~16 SP · Tahmini süre: 1-1.5 hafta (1 kişi)**

---

## 🟡 TASK'LAR — Altyapı & Teknik Borç

> *Kullanıcıya doğrudan görünür olmayan, ama projenin ayakta durması için şart olan işler.*

| # | Task | SP | Notlar |
|---|---|---|---|
| TASK-1 | Proje iskeleti: Spring Boot + Maven kurulumu | 2 | `pom.xml`, paket yapısı |
| TASK-2 | H2 in-memory veritabanı yapılandırması | 1 | `application.yml`, console aktif etme |
| TASK-3 | React + TypeScript + Vite frontend iskeleti | 2 | `package.json`, `vite.config.ts`, proxy ayarı |
| TASK-4 | `DataInitializer`: 8 EM, gerçekçi test verisi üretimi | 3 | Zaman aralığı, SM kontigüitesi, CM boundary aşımı |
| TASK-5 | Spring profil sistemi (`openrouter` / `lmstudio`) | 3 | İki `application-*.yml`, koşullu bean'ler |
| TASK-6 | `@EnableScheduling` + session cleanup scheduler | 1 | `TimelineApplication.java` |
| TASK-7 | Lombok entegrasyonu (`@Slf4j`, `@RequiredArgsConstructor`) | 1 | Ortak pattern'in oturtulması |
| TASK-8 | `TimelineDTO` ve response mapping | 2 | İç entity'yi frontend'e expose etmeme |
| TASK-9 | CORS yapılandırması (3000 → 8080) | 1 | Vite proxy veya Spring CORS config |
| TASK-10 | DEBUG logging yapılandırması (Spring AI + custom) | 1 | `application.yml` log levels |
| TASK-11 | Dokümantasyon: `CLAUDE.md` proje rehberi | 5 | AI asistanın projeyi anlayabilmesi için |
| TASK-12 | `README.md` + `QUICKSTART.md` | 3 | Yeni geliştiriciler için onboarding |
| TASK-13 | Whisper Docker image ve kurulum script'leri | 2 | `start-whisper.sh`, `.ps1` |
| TASK-14 | Zaman ölçeği güncelleme (gün → dakika/saniye) | 2 | Test verisi + frontend format düzeltmesi |
| TASK-15 | OpenRouter `HTTP-Referer` / `X-Title` header bug fix | 3 | `RestClientCustomizer` pattern, HTTP 405 çözümü |

**Task'lar Toplam: ~32 SP**

---

## Özet Tablo

| Epic | SP | Tahmini Süre |
|---|---|---|
| 🟣 EPIC-1: Veri Yönetimi | 44 | 3-4 hafta |
| 🟣 EPIC-2: Görselleştirme | 35 | 2-3 hafta |
| 🟣 EPIC-3: AI Chat | 57 | 4-5 hafta |
| 🟣 EPIC-4: Ses Tanıma | 24 | 2 hafta |
| 🟣 EPIC-5: Model Yönetimi | 14 | 1 hafta |
| 🟣 EPIC-6: Live Feed | 16 | 1-1.5 hafta |
| 🟡 Tasks (Altyapı) | 32 | 2-3 hafta |
| **TOPLAM** | **~222 SP** | **~16-19 hafta (1 kişi)** |

---

## Önerilen Sprint Sırası

```
Sprint 1-2  ← TASK-1..5 + EPIC-1 (temel veri katmanı)
Sprint 3-4  ← EPIC-2 (görselleştirme) + TASK-6..10
Sprint 5-7  ← EPIC-3 (AI entegrasyonu — en büyük kısım)
Sprint 8    ← EPIC-4 (ses tanıma)
Sprint 9    ← EPIC-5 + EPIC-6 (model yönetimi + live feed)
Sprint 10   ← TASK-11..15 + polish + bugfix
```
