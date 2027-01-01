# Крипто-протокол (каноническая спецификация)

> **Статус:** каноника. Обоснования и сравнение альтернатив — [messenger-crypto-architecture.md](../messenger-crypto-architecture.md) (legacy overview), решение — [ADR-0004](../adr/0004-controlled-escrow.md).
> Библиотека: **Kodium** ([ADR-0005](../adr/0005-kodium-readiness-gate.md)). Область применения — по [матрице](../01-product/content-security-matrix.md): всё, кроме публичного контента.

## 1. Принцип

> **Ratchet — для PFS. Wrapped keys — для доставки. Escrow — для юридического доступа.**

Три независимых механизма. Контент всегда шифруется конвертом; потеря ratchet-сессии не означает потерю сообщений.

> **Храповик отменён (2026-10-06, [ADR-0036](../adr/0036-forward-secrecy-device-epochs.md), решение Р4 плана ПС).** Слой 3 не делается: поле
> `ratchet_envelope` в конверте остаётся и всегда пустое, формат ради храповика не меняется. Прямая
> секретность закрыта иначе — ключ шифрования устройства на месяц и срок обёрток 31–61 день (ADR-0036
> §3–§4); с 2026-10-29 обёртки личных живут до доставки и стираются через запас после неё (ADR-0036, поправка
> 2026-10-29; план КК, КК10). Ниже упоминания ratchet (§1 «Слой 3», §2, §3.1–§3.4) описывают отменённый замысел и оставлены
> ради истории решения.

```
Слой 1  Конверт     SecretBox(zstd(protobuf(msg)), message_key)      — всегда
Слой 2  Escrow      ML-KEM-768(Escrow_Public) → wrap(message_key)    — всегда
Слой 3  Ratchet     DoubleRatchet(payload)                            — ОТМЕНЁН (ADR-0036), поле всегда пустое
Слой 4  Wrapped     Box(ephemeral, device_identity, message_key)      — всегда (план Б, путь B)
```

## 2. Ключи

> **Привязка к Kodium (сверено с исходниками `io.kodium`, 2026-07-12).** Пакет — `io.kodium`, координата Maven — `eu.livotov.labs:kodium`. Одна пара `KodiumPrivateKey` (генерируется `Kodium.generateKeyPair()`) даёт **и** encryption-ключ (X25519, для Box/wrapped), **и** signing-ключ (Ed25519) — оба выводятся из одного 32-байтного seed; публичная часть — `KodiumPublicKey(encryptionKey, signingKey)`. **Все операции возвращают `Result<T>`** — обязательна обработка (`getOrElse`/`fold`), «тихого» исключения нет.
>
> **Исключение — ML-KEM-768:** реализация Kodium 1.0.0 не интероперабельна с FIPS 203 (KAT-канарейка сработала, [ADR-0005 Поправка-1](../adr/0005-kodium-readiness-gate.md)); escrow использует провайдер `Mlkem768` из `messenger-crypto` с тем же API (`encapsulate` → `Pair(shared, ct)`). **С 2026-10-29 под ним снова Kodium — 1.1.0, нижний пакет `io.kodium.core.fips203`** ([ADR-0005 Поправка-3](../adr/0005-kodium-readiness-gate.md)): автор исправил дефект (#11). До того (2026-08-14 — 2026-10-29) — форк KyberKotlin в `mavenLocal`. Kodium 1.1.0 выбирает схему по открытому ключу и оставил сломанную схему 1.0.0 вариантом `LEGACY`, поэтому `Mlkem768.encapsulate` на ключ, опознанный как `LEGACY`, отказывает: такой блок escrow анклав (Go, только FIPS 203) не открыл бы.

| Ключ | Тип | Где живёт | Назначение |
|------|-----|-----------|-----------|
| Device key pair (`KodiumPrivateKey`) | X25519 + Ed25519 из одного seed | Приватный — Keystore / Secure Enclave (экспорт `exportToEncryptedString`) | encryption-часть — разворачивание wrapped keys; signing-часть — подпись сообщений |
| `message_key` | 32 байта random | Одноразовый, не хранится в открытом виде | Конверт одного сообщения |
| `GK` (Group Key) | 32 байта random | На клиентах участников; версии в `group_key_history` | Личные группы |
| `media_key` | 32 байта random | Внутри encrypted_payload сообщения-указателя | Медиа-объект |
| Escrow key pair | ML-KEM-768 | Public — у клиентов; private — только HSM/анклав | Юридический доступ |
| ~~Ratchet-состояние~~ | ~~X3DH + Double Ratchet~~ | — | **отменено** ([ADR-0036](../adr/0036-forward-secrecy-device-epochs.md)); вместо — ключ устройства на месяц |
| `shelf_key` | 32 байта random | Wrapped на устройства владельца и грантополучателей; escrow per версия | Личная полка избранного ([feed-ranking.md](../04-data/feed-ranking.md) §2) |
| `collection_key` / `story_key` | 32 байта random | Wrapped на устройства участников/аудитории; escrow через period/blob | Личные коллекции и истории |
| Ключи ВП (identity + signing) | Curve25519 / Ed25519 | **Только wrapped** на устройства владельца и операторов (не в Keystore); ротация при смене команды/передаче | Виртуальные пользователи ([key-lifecycle.md](./key-lifecycle.md) §8) |

Жизненный цикл (генерация, ротация, отзыв, восстановление) — [key-lifecycle.md](./key-lifecycle.md).

## 3. Личные чаты (1:1)

### 3.1. Формат сообщения

```text
PersonalMessage {
    message_id, chat_id, sender_id, sender_device            // метаданные (plaintext)

    encrypted_payload:    SecretBox(zstd(protobuf(body)), message_key)   // nonce внутри вывода Kodium
    escrow_blob:          MLKEM_ct(1088) ‖ SecretBox(message_key, hkdf(mlkem_shared))
    sender_ephemeral_pub: KodiumPublicKey   // нужен получателю для разворачивания wrapped_key
    ratchet_envelope:     RatchetMessage | null                  // путь A — отменён (ADR-0036), всегда пусто
    signature:            Ed25519(device_signing, canonical_bytes)
}
// Отдельно, в personal_message_keys (по одной на устройство получателя И отправителя):
wrapped_key[device] = Kodium.encrypt(sender_ephemeral_priv, device_public, message_key)
```

### 3.2. Отправка

```kotlin
// Все Kodium-вызовы возвращают Result<T> — .getOrThrow() для краткости
val messageKey = Kodium.generateHighEntropyKey()                         // ByteArray(32)
val plaintext  = zstd(protobuf(body))                                    // сжатие ДО шифрования

val payload = Kodium.encryptSymmetric(messageKey, plaintext).getOrThrow()  // слой 1 (nonce+box)

// слой 2 — escrow. ВНИМАНИЕ порядок: encapsulate возвращает Pair(sharedSecret, ciphertext)
val (kemShared, kemCt) = Mlkem768.encapsulate(escrowPublicKey)           // Kodium 1.1.0 fips203, отказ на LEGACY (ADR-0005 Поправка-3)
val escrowBlob = kemCt + Kodium.encryptSymmetric(hkdf(kemShared), messageKey).getOrThrow()  // ct=1088 B

// слой 4 — обёртки: Kodium.encrypt(myPrivate, theirPublic, data); эфемерная пара отправителя
val wrapped = (recipientDevices + myOtherDevices).associate { dev ->
    val eph = Kodium.generateKeyPair()
    dev.id to Kodium.encrypt(eph, dev.identityPublicKey, messageKey).getOrThrow()  // nonce+box
}
val ratchetEnv = ratchetSession?.encrypt(payload)?.getOrThrow()          // слой 3 — отменён (ADR-0036): не вызывается, поле пустое
val signature  = Kodium.signDetached(myDeviceKey, canonicalBytes).getOrThrow()  // Ed25519 из device key pair
```

Wrapped keys создаются **и для собственных устройств отправителя** — так работает мультиустройство и история на новом устройстве.

### 3.3. Получение (два пути)

```kotlin
fun decrypt(msg: PersonalMessage): ByteArray {
    msg.ratchetEnvelope?.let { env ->                 // Путь A: ratchet — отменён (ADR-0036), не бывает
        ratchetSession?.decrypt(env)?.getOrNull()?.let { return it }
    }
    // Путь B: Kodium.decrypt(myPrivate, senderEphemeralPublic, cipher) → Result
    val key = Kodium.decrypt(myDeviceKey, msg.senderEphemeralPublic, msg.wrappedKeyForThisDevice).getOrThrow()
    return unzstd(Kodium.decryptSymmetric(key, msg.encryptedPayload).getOrThrow())
}
```

> `Kodium.decrypt`/`decryptSymmetric` возвращают `Result` (null-исключений нет). Для wrapped-ключа получателю нужен **публичный эфемерный ключ отправителя** — он кладётся в конверт рядом с `wrapped_key` (в `personal_message_keys` или в заголовке сообщения).

Путь B делает `MAX_SKIP`-desync, офлайн любой длительности и переустановку нефатальными.

> **С 2026-10-29 (план КК, КК9–КК10; клиент 231):** развернув обёртку, устройство кладёт `message_key` в местную
> базу (`message_keys`, под ключом покоя) и отмечает на сервере «забрано» (`POST /chats/{id}/keys/taken`). Обёртка
> стирается через запас после отметки; не забранная ждёт, пока лежит сообщение.

### 3.4. Ratchet (фаза 5) — отменён

> **Отменено 2026-10-06** решением заказчика (Р4 плана ПС, [ADR-0036](../adr/0036-forward-secrecy-device-epochs.md)): храповик не делается, `ratchet_envelope`
> всегда пуст. Прямая секретность — по месяцам: ключ шифрования устройства на эпоху (ПС3) и срок обёрток
> (ПС2). Пункты ниже — прежний замысел, для истории.

- X3DH по PreKey bundle (`prekeys`), **с верификацией Signed PreKey** (обязательное условие gate).
- `DoubleRatchetSession` Kodium; `maxSkippedMessages = 2000`; экспорт состояния — `exportToEncryptedString()` в локальную БД.
- Отказ ratchet — не ошибка доставки: клиент молча падает на путь B и пересоздаёт сессию в фоне.
- PQ-вариант (`PQDoubleRatchetSession`, PQXDH) — после classical, отдельным флагом.

## 4. Личные группы (Sender Keys / GK)

### 4.1. Модель

```
payload      = SecretBox(zstd(protobuf(body)), GK, nonce)          // одно шифрование на сообщение
wrapped_GK   = Box(ephemeral, member_device_identity, GK)          // per устройство, при ротации
escrow_blob  = MLKEM(Escrow_Public) wrap GK                        // ОДИН на версию GK
```

### 4.2. Ротация GK

Решение и обоснование — [ADR-0017](../adr/0017-group-key-rotation.md).

| Триггер | Действие | Роль |
|---------|----------|------|
| **Смена эпохи escrow** | Ротация при первой активности в новой эпохе | гарантия |
| Вход участника | Немедленная ротация (новичок не читает прошлое) | гарантия |
| Выход / исключение | Немедленная ротация; исключённым wrapped_GK не выдаётся | гарантия |
| Компрометация устройства | Ротация всех групп участника | гарантия |
| Каждые 10 000 сообщений | Новая версия GK | оптимизация |

**Инвариант, ради которого введён эпохальный триггер:**

> Для группы, в которой в эпоху E была отправка, последняя версия GK имеет
> `escrow_epoch = E`.

Причина: escrow-блоб у группы **один на версию GK** и заворачивается на эпоху,
действующую в момент ротации, а ключ эпохи уничтожается физически (§4.1, ADR-0012).
Без временного триггера версия GK в тихой группе живёт неограниченно, и свежее
сообщение наследует давно уничтоженную эпоху — то есть оказывается невосстановимым
по ордеру в день отправки, при том что участники читают его нормально.

Счётчик сообщений этого не лечит: он срабатывает там, где трафик есть, а дыра — там,
где его нет. Поэтому счётчик остаётся оптимизацией (ограничивает объём данных под
одним ключом) с порогом 10 000, а не 100.

**Любая ротация закрывает вопрос эпохи**: она выпускает новый escrow-блоб на текущую
эпоху, и отсчёт начинается заново. В живой группе эпохальный триггер поэтому почти
никогда не срабатывает.

GK генерирует **клиент-инициатор**, не сервер. Ротировать может **любой действующий
участник** (кроме заблокированного и исключённого): эпохальный триггер привязан к
календарю, и право, привязанное к присутствию админа, сделало бы гарантию зависимой
от чужого отпуска. Ротация прав не выдаёт — она заново заворачивает ключ на тот же
состав, который знает сервер.

Сервер:

- распределяет `wrapped_GK` и хранит `group_key_history` с эпохой выпуска;
- **проверяет названную причину** по своему состоянию (эпоха последней версии, число
  сообщений после ротации, факт правки состава, факт отзыва устройства); не
  подтвердившаяся отвергается как `rotation_not_needed`. Для клиента этот отказ по
  причине `epoch` — успех: ключ уже привязан к текущей эпохе;
- **отвергает ротацию, не покрывающую все действующие устройства участников**
  (`missing_recipients`). Без этой проверки ротация с устаревшим списком молча
  выключает человека из группы;
- ограничивает частоту несрочных ротаций (`epoch`, `periodic`) порогом 15 минут;
  ротации по составу и компрометации из-под порога выведены;
- рассылает `group.rotation_needed`: с причиной `epoch` — при смене эпохи; с `member_join` и `member_leave` — сразу, когда в
  личную группу вошли по приглашению или заявке либо из неё вышли. Без первого вошедший оставался без ключа до новой эпохи.

Старые версии GK остаются у участников для чтения истории и **никогда не
перезаворачиваются** на новую эпоху: перезаворачивание продлевало бы ордерный доступ
бесконечно и уничтожило бы смысл срока хранения. На сервере старые wrapped_GK
архивируются (TTL 30 дней после исключения — окно апелляции).

### 4.3. Витрина: одно сообщение вне E2E

Личной группе разрешено **одно нешифрованное сообщение** — витрина
([ADR-0018](../adr/0018-personal-group-visibility.md) п. 9). Оно лежит на сервере
открытым текстом рядом с названием и отдаётся тому, кому передана карточка группы, — то
есть тому, у кого GK нет и не будет.

Это **не исключение из принципа §1, а его следствие**: витрина существует ровно для
того, чтобы её прочёл посторонний. Шифровать её групповым ключом означало бы отдать GK
тому, кого ещё не приняли в группу.

Границы жёсткие:

- витрина **не входит** в `group_message_canonical_bytes` и не подписывается как
  сообщение — это поле группы, а не запись переписки;
- **escrow к ней не применяется**: нечего восстанавливать, она и так открыта;
- переписка от наличия витрины не меняется: `payload` по-прежнему `SecretBox(…, GK)`.

**Личные группы не ищутся.** Ни серверным индексом, ни глобальным поиском: название и
витрина видны адресно — тому, кому карточку передали, — а не всем, кто набрал слово.

### 4.4. `GroupKeyManager` (модуль `messenger-crypto`)

```kotlin
class GroupKeyManager {
    fun rotate(groupId: UUID, devices: List<DeviceIdentity>): GroupKeyRotation {
        val gk = Kodium.generateHighEntropyKey()
        val wrapped = devices.associate {
            it.deviceId to Kodium.encrypt(Kodium.generateKeyPair(), it.identityPub, gk)
        }
        return GroupKeyRotation(gkVersion + 1, wrapped, escrowModule.wrap(gk))
    }
}
```

## 5. Медиа

Единый паттерн для фото, голосовых, видео, файлов ([media-storage.md](../04-data/media-storage.md)):

```
1. plaintext → (публичное: SHA-256 для CAS) → media_key = random(32)
2. ciphertext = SecretBox(plaintext, media_key)          // < 10 MB целиком
   большие файлы: chunk_key[i] = HKDF(media_key, "chunk:i"); SecretBox по чанкам
3. upload ciphertext → MinIO (presigned, мимо бэкенда)
4. Сообщение-указатель: {media_ref, метаданные} внутри обычного конверта §3;
   media_key передаётся внутри encrypted_payload (или wrapped отдельно)
```

- Голосовые: запись → Opus → этот же паттерн. **Не** LiveKit ([ADR-0006](../adr/0006-livekit-media-policy.md)).
- CAS-дедупликация по SHA-256 plaintext — **только публичные медиа** (для приватных — утечка «файл уже есть в системе»; opt-in запрещён на MVP).

## 6. Escrow

- На каждый `message_key` (1:1) или версию `GK`/`period_id` (группы, медиа) создаётся `escrow_blob` — ML-KEM-768 инкапсуляция на `Escrow_Public`.
- Нормативная деривация ключа обёртки (контракт клиент ↔ HSM): `wrap_key = HKDF-SHA256(ikm = mlkem_shared, salt = пусто, info = "tima/escrow/v1", len = 32)`; сама обёртка — `SecretBox(message_key, wrap_key)` → `nonce‖box`.
- Приватный ключ escrow существует **только** в HSM/анклаве; доступ M-of-N (Shamir) по юридическому запросу, каждый доступ — в append-only audit log.
- MVP: stub-анклав (изолированный контейнер с тем же API); production HSM — gate фазы 6.
- Процедуры, политика периодов и формулировки для пользователей — [escrow-legal-access.md](./escrow-legal-access.md).

## 7. Подписи и целостность

- Каждое сообщение подписано Ed25519-ключом устройства (`canonical_bytes` = детерминированная сериализация полей без подписи).
- Сервер проверяет подпись при приёме (публичный ключ из `devices`), клиенты — при получении.
- **Ключ подписи автора у получателя** (с 2026-10-29, план КК, КК13): хранится в местной базе (`sender_keys`) и
  закрепляется при первой встрече — другой ключ у того же `device_id` — тревога, сообщение не открывается. Сервер
  отдаёт ключи подписи и отозванных устройств (`/keys/devices?revoked=1`): всё, что от них лежит на сервере,
  записано до отзыва. Исходы проверки:
  - подпись сошлась — показ как обычно (ключом отозванного — тоже, кроме отзыва по краже `disputed`);
  - не сходится — содержимое не показывается;
  - ключа нет ни у кого (сервер ответил, устройства нет ни среди действующих, ни среди отозванных) или отозвано по
    краже — текст показывается с пометкой **«Не подтверждено»**, обязательство по ключу (ADR-0013) проверяется;
    пересылать такое нельзя, проверка повторяется при повторе разбора недоступного.

  Подробнее — [ADR-0037](../adr/0037-device-trust-require-and-keys-on-request.md), поправка 2026-10-29.
- **Исключение — сообщения от имени сущности** (боты/система, `sender_type='entity'`, только публичные группы): клиентской подписи нет, аутентичность гарантирует сервер (bot token + HMAC, [bot-api.md](../05-api/bot-api.md) §4); в защищённом контуре таких сообщений не бывает.
- Смена identity-ключа собеседника → предупреждение в UI (safety number, [16-profile-popup](../doc_UI/16-profile-popup.md)).
  *Новый клиент (2026-10-02):* кода безопасности нет; предупреждение — строкой в переписке «Собеседник
  сменил ключ личности» (`doc_mig/ПЛАН-(ДУ+ИУ)-УСТРОЙСТВ-И-ИСТОРИИ.md` ДУ6).

## 8. Транспорт

TLS 1.3 + certificate pinning (SPKI) на всех соединениях (REST, WS, LiveKit signaling). TLS — дополнение, не замена клиентского шифрования: компрометация сервера раскрывает только ciphertext + метаданные.

## 9. Форматы и сериализация

- Все конверты — **Protobuf** (schema-репозиторий, версионирование через поля `oneof` + `reserved`).
- Сжатие **zstd** строго до шифрования (после — бессмысленно).
- Кодировка при передаче — бинарная (BYTEA/base64url в JSON REST — только для отладки).
- Тест-векторы всех форматов — обязательная часть `messenger-crypto` (gate).

## 10. Что сервер знает и чего не знает

| Сервер видит | Сервер не видит |
|--------------|-----------------|
| chat_id, sender, timestamps, размеры | Текст и медиа защищённых чатов |
| Факт и тип сообщения (text/voice/…) | message_key, GK, media_key |
| Подписки; **списки «кому открыта карточка личной группы»** — их присылает клиент | Ratchet-состояния |
| Название и витрину личной группы (открытым текстом, ADR-0018) | **Адресную книгу целиком**: контактов сервер не хранит, клиент отдаёт только получателей конкретной карточки |
| wrapped keys (не может развернуть) | Приватные ключи устройств |
| escrow_blob (не может развернуть без HSM M-of-N) | |
