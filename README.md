# Notification Service

Сервис, который доставляет уведомления (Email, SMS, Telegram, Push) вместо других сервисов.
Принимает запрос по REST, ставит его в очередь Kafka и отправляет в фоне.

**Стек:** Java 21, Spring Boot 3.4, Kafka, PostgreSQL 16, Redis 7, FreeMarker, Resilience4j, Flyway, Docker, Testcontainers.

## Как это работает

```mermaid
flowchart LR
    A[REST API] --> DB[(PostgreSQL)]
    A --> K[Kafka]
    K --> P[Pipeline]
    P --> R[(Redis: дубли и лимиты)]
    P --> C[Email / SMS / Telegram / Push]
    P -- временная ошибка --> RT[retry 1m → 10m → 1h]
    RT --> P
    P -- не получилось --> DLQ[DLQ]
```

## Что умеет

- **Защита от дублей:** `idempotencyKey` + `SET NX` в Redis + UNIQUE в базе.
- **Повторы:** три retry-топика, после них DLQ. Фатальная ошибка попадает в DLQ сразу.
- **Резервный канал:** для `HIGH` сразу при сбое, для остальных после всех повторов (на Email, а для Email на Telegram).
- **Лимиты (Token Bucket):** 30 сообщений/сек на канал, 5 SMS в час на пользователя, 1 письмо с `LOW` в сутки.
- **Тихие часы:** не `HIGH` откладываются до утра.
- **Приоритеты:** у `HIGH` отдельный топик и свои consumers.
- **Паттерны:** Strategy и Factory (каналы), Template Method (pipeline).

## Запуск

Нужен только Docker.

```bash
docker compose up --build
```

| Что | Адрес |
|---|---|
| Swagger | http://localhost:8080/swagger-ui.html |
| Письма (MailHog) | http://localhost:8025 |
| Метрики | http://localhost:8080/actuator/prometheus |

Чтобы не ждать час при проверке повторов (bash):

```bash
RETRY_DELAYS=10s,20s,30s docker compose up --build
```

В Windows PowerShell: `$env:RETRY_DELAYS="10s,20s,30s"; docker compose up --build`

## Проверка в Swagger

Тестовый пользователь `usr_demo` уже есть в базе.

### 1. Отправить письмо
`POST /api/v1/notifications/send`

```json
{
  "recipientId": "usr_demo",
  "channel": "EMAIL",
  "priority": "HIGH",
  "templateCode": "BOOKING_CONFIRMATION",
  "templateData": {"bookingId": "BK-1", "customerName": "Алексей", "totalAmount": "1500 KGS"},
  "idempotencyKey": "test-1"
}
```
Ожидается `202` и `trackingId`. Письмо появится в MailHog, а `GET /api/v1/notifications/{trackingId}` покажет `SENT`.

### 2. Дубликат
Отправьте тот же запрос ещё раз: вернётся тот же `trackingId`, второго письма не будет.

### 3. Повторы (retry)
`PUT /api/v1/notifications/preferences/usr_test`

```json
{"channels": {"SMS": true}, "contacts": {"phone": "fail-temp"}}
```
Затем отправьте:
```json
{"recipientId": "usr_test", "channel": "SMS", "priority": "MEDIUM",
 "templateCode": "OTP_CODE", "templateData": {"code": "1234"}, "idempotencyKey": "test-2"}
```
Статус: `RETRYING`, а после трёх повторов `FAILED`.

### 4. DLQ и повторный запуск
Поставьте `"phone": "fail-fatal"` и отправьте запрос с `"idempotencyKey": "test-3"`: статус сразу `FAILED`.
Верните нормальный номер и вызовите `POST /api/v1/notifications/{trackingId}/replay`: статус станет `SENT`.

Посмотреть DLQ:
```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic notifications.dlq --from-beginning
```

### 5. Лимит
Отправьте 6 SMS на `usr_demo` с разными `idempotencyKey`: шестое получит статус `SCHEDULED`.

### 6. История и шаблоны
- `GET /api/v1/notifications/history/usr_demo`
- `POST /api/v1/templates` создаёт новый шаблон или новую версию.

## Статусы

`QUEUED` в очереди, `SENT` отправлено, `RETRYING` ждёт повтора, `SCHEDULED` отложено,
`SKIPPED` канал отключён или нет контакта, `FAILED` не доставлено.

## Тесты

```bash
mvn test
```
Unit-тесты и интеграционный тест на Testcontainers (ему нужен запущенный Docker).

## Что упрощено

- SMS и Push это заглушки, они пишут в лог. Telegram настоящий, если задать `TELEGRAM_BOT_TOKEN`.
- Статуса `DELIVERED` нет: для него нужны webhooks от провайдеров.
- Дубль всё ещё возможен, если сервис упадёт между отправкой и записью результата.
- Нет авторизации и дашбордов Grafana: API нельзя открывать в интернет как есть.
