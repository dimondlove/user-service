# user-service

REST API для управления пользователями на Spring Boot 4, Spring Data JPA и PostgreSQL. При создании или удалении пользователя сервис отправляет событие в Apache Kafka для последующей отправки email-уведомления микросервисом `notification-service`.

## Стек

- Java 17
- Spring Boot 4.0.9 (Web MVC, Data JPA, Validation)
- Spring Kafka (Kafka Producer)
- PostgreSQL 16 (в Docker)
- Apache Kafka (в Docker, KRaft)
- JUnit 5, Mockito, MockMvc, Testcontainers
- Spring HATEOAS (ссылки в формате HAL)
- springdoc-openapi (Swagger UI)

## Требования

- JDK 17+
- Docker и Docker Compose
- Maven (или запуск из IntelliJ IDEA)

## Архитектура взаимодействия

При создании или удалении пользователя `user-service` отправляет событие в Kafka. Микросервис `notification-service` получает событие и отправляет соответствующее уведомление на email пользователя.

```text
       user-service
            |
            | Создание / удаление пользователя
            |
            v
       UserService
            |
            v
    UserEventProducer
            |
            v
       Apache Kafka
       Topic: user-events
            |
            v
    notification-service
            |
            v
       EmailService
            |
            v
       Email пользователя
```

### Формат событий Kafka

При создании пользователя:

```json
{
  "email": "ivan@mail.ru",
  "operation": "CREATED"
}
```

При удалении пользователя:

```json
{
  "email": "ivan@mail.ru",
  "operation": "DELETED"
}
```

Поддерживаемые операции:

| Операция | Описание |
|----------|----------|
| `CREATED` | Пользователь успешно создан |
| `DELETED` | Пользователь удалён |

Событие содержит email пользователя и тип операции.

Отправка события выполняется после успешного завершения транзакции базы данных.

## Запуск

### 1. База данных и Kafka

В корне проекта лежат `docker-compose.yml` и `init.sql`. Таблица `users` создаётся автоматически из `init.sql` при первом запуске.

В `docker-compose.yml` должен быть настроен сервис PostgreSQL и добавлен Kafka.

Пример конфигурации Kafka (добавить в существующий `docker-compose.yml`, сохранив настройки PostgreSQL):

```yaml
  kafka:
    image: apache/kafka:3.9.1
    container_name: kafka
    ports:
      - "9092:9092"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller

      KAFKA_LISTENERS: PLAINTEXT://:9092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT

      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT

      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0

      CLUSTER_ID: MkU3OEVBNTcwNTJENDM2Qk

    volumes:
      - kafka-data:/var/lib/kafka/data
```

В секцию `volumes` верхнего уровня добавь:

```yaml
  kafka-data:
```

Запуск PostgreSQL и Kafka:

```bash
docker compose up -d
```

Проверить состояние контейнеров:

```bash
docker compose ps
```

Посмотреть логи Kafka:

```bash
docker logs -f kafka
```

Посмотреть логи PostgreSQL:

```bash
docker compose logs -f postgres
```

### 2. Создание Kafka Topic

Для обмена событиями используется топик `user-events`.

Создать топик:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh \
  --create \
  --topic user-events \
  --bootstrap-server localhost:9092 \
  --partitions 1 \
  --replication-factor 1
```

Проверить существующие топики:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh \
  --list \
  --bootstrap-server localhost:9092
```

Посмотреть информацию о топике:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh \
  --describe \
  --topic user-events \
  --bootstrap-server localhost:9092
```

### 3. Параметры подключения к PostgreSQL

Параметры подключения (совпадают с `application.properties`):

| Параметр | Значение |
|----------|----------|
| Хост | localhost |
| Порт | 5432 |
| База | user_service |
| Логин | postgres |
| Пароль | postgres |

### 4. Настройки Kafka

В `src/main/resources/application.properties`:

```properties
spring.kafka.bootstrap-servers=localhost:9092

spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JacksonJsonSerializer

app.kafka.topic.user-events=user-events
```

Kafka Producer отправляет сообщения в топик `user-events`.

В качестве ключа сообщения используется email пользователя.

### 5. Запуск приложения

```bash
mvn spring-boot:run
```

или запустить класс `UserServiceApplication` из IDE.

Приложение стартует на `http://localhost:8080`.

### 6. Остановка

```bash
docker compose stop     # остановить БД и Kafka, данные сохраняются
docker compose start    # запустить снова
docker compose down     # удалить контейнеры, данные остаются в томах
```

Полный сброс БД и Kafka (данные будут удалены):

```bash
docker compose down -v
docker compose up -d
```

Скрипт `init.sql` выполняется только при первом запуске с пустым томом PostgreSQL. Если меняешь структуру таблицы, пересоздай том командой выше.

### 7. Запуск всей системы

Для полноценной работы уведомлений необходимо запустить оба микросервиса.

Порядок запуска:

1. Запустить PostgreSQL и Kafka через Docker Compose.
2. Создать топик `user-events`.
3. Запустить `notification-service`.
4. Запустить `user-service`.

После этого оба приложения смогут взаимодействовать через Kafka.

## API

Базовый URL: `http://localhost:8080/api`

| Метод  | URL               | Описание                                   | Успех            | Ошибки        |
|--------|-------------------|--------------------------------------------|------------------|---------------|
| GET    | `/api`            | Корневой ресурс со ссылками на ресурсы     | 200              |               |
| GET    | `/api/users`      | Список всех пользователей                  | 200              |               |
| GET    | `/api/users/{id}` | Пользователь по id                         | 200              | 400, 404      |
| POST   | `/api/users`      | Создать пользователя                       | 201 + `Location` | 400, 409      |
| PUT    | `/api/users/{id}` | Обновить пользователя                      | 200              | 400, 404, 409 |
| DELETE | `/api/users/{id}` | Удалить пользователя                       | 204              | 404           |


### Тело запроса (POST и PUT)

```json
{
  "name": "Иван",
  "email": "ivan@mail.ru",
  "age": 25
}
```

| Поле | Правила |
|------|---------|
| name | обязательное, до 100 символов |
| email | обязательное, корректный формат, до 150 символов |
| age | обязательное, от 0 до 150 |

Имя обрезается по краям, email приводится к нижнему регистру. Email должен быть уникальным.

### Ответ (один пользователь)

```json
{
  "id": 1,
  "name": "Иван",
  "email": "ivan@mail.ru",
  "age": 25,
  "createdAt": "2026-12-12T12:00:00.123456",
  "_links": {
    "self":  { "href": "http://localhost:8080/api/users/1" },
    "users": { "href": "http://localhost:8080/api/users" }
  }
}
```

### Ответ (список)

```json
{
  "_embedded": {
    "users": [
      {
        "id": 1,
        "name": "Иван",
        "email": "ivan@mail.ru",
        "age": 25,
        "createdAt": "2026-12-12T12:00:00.123456",
        "_links": {
          "self":  { "href": "http://localhost:8080/api/users/1" },
          "users": { "href": "http://localhost:8080/api/users" }
        }
      }
    ]
  },
  "_links": {
    "self": { "href": "http://localhost:8080/api/users" }
  }
}
```

Если пользователей нет, поле `_embedded` в ответе отсутствует.

### Формат ошибки

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Ошибка валидации данных",
  "fieldErrors": {
    "email": "Некорректный формат email (пример: name@example.com)"
  },
  "timestamp": "2026-11-29T12:00:00.123456"
}
```

| Статус | Когда |
|--------|-------|
| 400 | невалидные данные, сломанный JSON, id не число |
| 404 | пользователь не найден |
| 409 | email уже занят |

## Swagger / OpenAPI

Документация API генерируется библиотекой springdoc-openapi. После запуска приложения:

| Что                        | URL                                       |
|----------------------------|-------------------------------------------|
| Swagger UI (тестирование)  | http://localhost:8080/swagger-ui.html     |
| Спецификация OpenAPI (JSON)| http://localhost:8080/v3/api-docs         |
| Спецификация OpenAPI (YAML)| http://localhost:8080/v3/api-docs.yaml    |

В Swagger UI можно изучить все эндпоинты, схемы запросов и ответов, коды ошибок и выполнить запросы кнопкой **Try it out**.

## HATEOAS

Ответы содержат ссылки в формате HAL (`application/hal+json`), по которым клиент может перемещаться по API.

| Ресурс        | Ссылки                                 |
|---------------|----------------------------------------|
| `/api`        | `self`, `users`                        |
| `/api/users`  | `self` (и `self`, `users` у каждого пользователя в `_embedded.users`) |
| `/api/users/{id}` | `self`, `users`                    |

Начать можно с `GET /api`, дальше переходить по ссылкам из `_links`. Адрес созданного пользователя также возвращается в заголовке `Location`.

## Kafka Producer

За отправку событий отвечает класс `UserEventProducer`.

События отправляются в следующих случаях:

| Метод UserService | Событие Kafka |
|-------------------|---------------|
| `create()` | `CREATED` |
| `delete()` | `DELETED` |
| `update()` | Событие не отправляется |

Отправка выполняется после успешного commit транзакции БД.

Если транзакция откатывается, событие не отправляется.

Важно: текущая реализация не гарантирует доставку события при недоступности Kafka после commit БД. Для гарантированной доставки в дальнейшем можно использовать Transactional Outbox Pattern.

## Тесты

```bash
mvn test
```

| Класс | Тип | Docker |
|-------|-----|--------|
| `UserControllerTest` | API через MockMvc, сервис замокан | не нужен |
| `UserServiceImplTest` | юнит-тесты, Mockito | не нужен |
| `UserEventProducerImplTest` | юнит-тест, `KafkaTemplate` замокан | не нужен |
| `UserApiIntegrationTest` | сквозные тесты на PostgreSQL в Testcontainers (продюсер Kafka замокан) | **нужен** |
| `ApiRootControllerTest`  | корневой ресурс API через MockMvc            | не нужен |
| `UserModelAssemblerTest` | юнит-тест формирования ссылок HATEOAS        | не нужен |

Тестовая БД поднимается и удаляется автоматически и не затрагивает БД из `docker-compose.yml`. Схема в ней создаётся из `init.sql`, перед каждым тестом таблица очищается.

## Структура проекта

```text
src/main/java/ru/rudnev/userservice/
├── UserServiceApplication.java
├── assembler/
│   └── UserModelAssembler
├── config/
│   └── OpenApiConfig
├── controller/
│   ├── ApiRootController
│   └── UserController
├── dto/
│   ├── ApiError
│   ├── UserEvent
│   ├── UserRequest
│   └── UserResponse
├── entity/
│   └── UserEntity
├── enums/
│   └── UserEventType
├── exception/
│   ├── UserNotFoundException
│   ├── EmailAlreadyExistsException
│   └── GlobalExceptionHandler
├── mapper/
│   └── UserMapper
├── producer/
│   ├── UserEventProducer          (интерфейс)
│   └── impl/
│       └── UserEventProducerImpl  (реализация)
├── repository/
│   └── UserRepository
└── service/
    ├── UserService            (интерфейс)
    └── impl/
        └── UserServiceImpl    (реализация)
```

Контроллер зависит от интерфейса `UserService`, реализацию подставляет Spring. Entity наружу не отдаётся: контроллер работает только с DTO.

## Логи

Пишутся в консоль (INFO и выше) и в файл `logs/user-service.log`. В файл также попадают SQL-запросы к БД. Настройка в `src/main/resources/logback.xml`.

В логах Kafka Producer можно увидеть информацию об отправке событий и возможных ошибках.

