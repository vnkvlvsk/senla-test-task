# Price Service

Сервис по расписанию забирает среднюю цену торговой пары (по умолчанию `BNBUSDT`) из
[Binance API](https://api.binance.com/api/v3/avgPrice?symbol=BNBUSDT), сохраняет её в PostgreSQL и отдаёт через REST.

**Стек:** Java 17, Spring Boot 3.5, Spring Data JPA, PostgreSQL, Liquibase, JUnit 5, Mockito, Testcontainers, WireMock.

## Запуск

Нужны Docker и Java 17+. Сначала база, затем приложение:

```bash
docker compose up -d --wait
./mvnw spring-boot:run
```

Сервис будет доступен на `http://localhost:8080`. С другими настройками:

```bash
BINANCE_POLL_INTERVAL=PT10S SERVER_PORT=8081 ./mvnw spring-boot:run
```

Тесты (нужен запущенный Docker для Testcontainers):

```bash
./mvnw test
```

## Переменные окружения

| Переменная | По умолчанию | Описание |
|---|---|---|
| `BINANCE_POLL_INTERVAL` | `PT30S` | Интервал опроса Binance, ISO-8601 |
| `BINANCE_SYMBOL` | `BNBUSDT` | Торговая пара |
| `SERVER_PORT` | `8080` | Порт сервиса |
| `POSTGRES_PORT` | `5434` | Порт PostgreSQL в Docker Compose. Если меняете его, укажите новый порт и в `DB_URL` |
| `BINANCE_BASE_URL` | `https://api.binance.com` | Адрес Binance API |
| `DB_URL` | `jdbc:postgresql://localhost:5434/price_service` | Адрес БД |
| `DB_USERNAME`, `DB_PASSWORD` | `price_service` | Логин и пароль БД |

## API

`from` и `to` — дата и время в ISO-8601 UTC (`2026-09-01T00:00:00Z`), обе границы включены в период.

### Последняя сохранённая цена

```bash
curl "http://localhost:8080/api/v1/prices/latest"
```

```json
{"symbol": "BNBUSDT", "price": "451.69066491", "fetchedAt": "2026-09-01T10:00:00Z"}
```

### Средняя цена за период

```bash
curl "http://localhost:8080/api/v1/prices/average?from=2026-09-01T00:00:00Z&to=2026-09-30T23:59:59Z"
```

```json
{"averagePrice": 451.69066491}
```

### Записи за период

Сначала новые. `page` начинается с 0, `size` от 1 до 100 (по умолчанию 20).

```bash
curl "http://localhost:8080/api/v1/prices?from=2026-09-01T00:00:00Z&to=2026-09-30T23:59:59Z&page=0&size=20"
```

```json
{
  "items": [{"symbol": "BNBUSDT", "price": "451.69066491", "fetchedAt": "2026-09-01T10:00:00Z"}],
  "page": 0,
  "size": 20,
  "totalElements": 135,
  "hasNext": true
}
```

### Тренд за период

```bash
curl "http://localhost:8080/api/v1/prices/trend?from=2026-09-01T00:00:00Z&to=2026-09-30T23:59:59Z"
```

```json
{
  "symbol": "BNBUSDT",
  "start_date": "2026-09-01T00:00:00Z",
  "end_date": "2026-09-30T23:59:59Z",
  "trend": "UPWARD"
}
```

Записи периода делятся пополам, сравнивается средняя цена половин. Если она изменилась не больше чем на
0.1%, тренд `FLAT`, иначе `UPWARD` или `DOWNWARD`.

### Ошибки

```json
{"status": 400, "message": "'from' must not be after 'to'"}
```

- `400` — параметр не передан, неверный формат, `from` позже `to`
- `404` — нет данных за период (для тренда нужно минимум две записи). Список записей в этом случае просто пустой

## Как обрабатываются сбои

- **429 и 418 (превышен лимит, IP заблокирован)** — опрос приостанавливается на время из заголовка `Retry-After`.
- **Остальные ошибки (5xx, таймаут, неверная пара)** — пишутся в лог, следующий запрос уходит по расписанию.
- **Дубли** — вместе с ценой Binance отдаёт `closeTime` (время последней сделки). На пару `symbol + close_time` стоит
  уникальное ограничение, повторно полученная цена не сохраняется.

Один запрос `avgPrice` весит 2 при лимите 6000 в минуту на IP, поэтому опрос раз в 30 секунд далёк от ограничения.

**Ограничение:** `avgPrice` отдаёт только текущую цену. Если Binance или БД недоступны,
цены за это время не сохранятся. Уже сохранённые данные при этом не теряются.
