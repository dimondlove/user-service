# user-service

REST API для управления пользователями на Spring Boot 4, Spring Data JPA и PostgreSQL. Один из микросервисов системы: регистрируется в Eureka, получает настройки от config-server и доступен клиентам через api-gateway. При создании или удалении пользователя отправляет событие в Apache Kafka, по которому `notification-service` рассылает email-уведомления.

## Стек

- Java 17
- Spring Boot 4.0.11 (Web MVC, Data JPA, Validation)
- Spring Cloud 2025.1.6 (Config Client, Netflix Eureka Client)
- Spring Kafka (Kafka Producer)
- Spring HATEOAS (ссылки в формате HAL)
- springdoc-openapi (Swagger UI)
- PostgreSQL 16 (в Docker)
- Apache Kafka (в Docker, KRaft)
- JUnit 5, Mockito, MockMvc, Testcontainers

## Требования

- JDK 17+
- Docker и Docker Compose
- Maven (или запуск из IntelliJ IDEA)

## Архитектура системы

Система состоит из двух микросервисов и трёх инфраструктурных модулей.

```text
                         клиент
                           |
                           v
                   +---------------+  настройки   +---------------+
                   |  api-gateway  |------------->| config-server |
                   |     :8080     |              |     :8888     |
                   +-------+-------+              +-------+-------+
                           | lb://                        ^
                           v                              | настройки
                   +---------------+                      |
                   |discovery-server| <---- регистрация --+---- user-service :8082
                   |  Eureka :8761  | <---- регистрация ------- notification-service :8081
                   +---------------+

   user-service ---- событие CREATED / DELETED ----> Apache Kafka (user-events)
                                                          |
                                                          v
                                                 notification-service ---> email
```

| Компонент              | Порт | Назначение                                            |
|------------------------|------|-------------------------------------------------------|
| `api-gateway`          | 8080 | единая точка входа, маршрутизация, circuit breaker    |
| `user-service`         | 8082 | управление пользователями (этот проект)               |
| `notification-service` | 8081 | email-уведомления                                     |
| `discovery-server`     | 8761 | Eureka: обнаружение сервисов                          |
| `config-server`        | 8888 | Spring Cloud Config: внешняя конфигурация             |
| PostgreSQL             | 5432 | база данных                                           |
| Apache Kafka           | 9092 | брокер сообщений                                      |

Клиенты обращаются к API через шлюз: `http://localhost:8080/api/...`. Напрямую сервис доступен на `http://localhost:8082`, это удобно для отладки и Swagger UI.

## Конфигурация

Настройки сервиса хранятся на `config-server`. В самом проекте остаются только имя приложения и адрес config-server.

`src/main/resources/application.properties`:

```properties
spring.application.name=user-service
spring.config.import=configserver:${CONFIG_SERVER_URL:http://localhost:8888}
```

Адрес config-server можно переопределить переменной окружения `CONFIG_SERVER_URL` (по умолчанию `http://localhost:8888`).

Остальные настройки лежат в `config-server` в файле `configurations/user-service.properties`:

```properties
server.port=8082
# строить ссылки HATEOAS по адресу, с которым пришёл клиент (шлюз), а не по адресу сервиса
server.forward-headers-strategy=framework

spring.datasource.url=jdbc:postgresql://localhost:5432/user_service
spring.datasource.username=postgres
spring.datasource.password=postgres

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.jpa.properties.hibernate.format_sql=true

spring.kafka.bootstrap-servers=localhost:9092
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JacksonJsonSerializer
app.kafka.topic.user-events=user-events

springdoc.api-docs.path=/v3/api-docs
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.operations-sorter=method
```

Общие настройки регистрации в Eureka лежат в `configurations/application.yml` и применяются ко всем сервисам.

Проверить, какие настройки отдаёт config-server: `http://localhost:8888/user-service/default`.

Config-server должен быть запущен до сервиса, иначе `user-service` не стартует (это сознательное поведение).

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

Проверить состояние контейнеров и логи:

```bash
docker compose ps
docker logs -f kafka
docker compose logs -f postgres
```

Параметры подключения к PostgreSQL (совпадают с `user-service.properties` на config-server):

| Параметр | Значение     |
|----------|--------------|
| Хост     | localhost    |
| Порт     | 5432         |
| База     | user_service |
| Логин    | postgres     |
| Пароль   | postgres     |

### 2. Создание Kafka Topic

Для обмена событиями используется топик `user-events`.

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

### 3. Запуск всей системы

Порядок запуска (каждый модуль запускается отдельно, например из IntelliJ IDEA):

1. PostgreSQL и Kafka: `docker compose up -d`
2. Создать топик `user-events` (один раз)
3. `discovery-server`, затем открыть http://localhost:8761
4. `config-server`, затем проверить http://localhost:8888/user-service/default
5. `user-service` и `notification-service`: через несколько секунд оба появятся в дашборде Eureka
6. `api-gateway`

Для запуска только этого сервиса достаточно шагов 1-4, затем:

```bash
mvn spring-boot:run
```

или запустить класс `UserServiceApplication` из IDE. Приложение стартует на `http://localhost:8082`.

### 4. Остановка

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

## API

Базовый URL (через шлюз): `http://localhost:8080/api`

Напрямую к сервису: `http://localhost:8082/api`

| Метод  | URL               | Описание                                   | Успех            | Ошибки        |
|--------|-------------------|--------------------------------------------|------------------|---------------|
| GET    | `/api`            | Корневой ресурс со ссылками на ресурсы     | 200              |               |
| GET    | `/api/users`      | Список всех пользователей                  | 200              |               |
| GET    | `/api/users/{id}` | Пользователь по id                         | 200              | 400, 404      |
| POST   | `/api/users`      | Создать пользователя                       | 201 + `Location` | 400, 409      |
| PUT    | `/api/users/{id}` | Обновить пользователя                      | 200              | 400, 404, 409 |
| DELETE | `/api/users/{id}` | Удалить пользователя                       | 204              | 404           |

Если `user-service` недоступен, шлюз возвращает 503 (см. раздел «Отказоустойчивость»).

### Тело запроса (POST и PUT)

```json
{
  "name": "Иван",
  "email": "ivan@mail.ru",
  "age": 25
}
```

| Поле  | Правила                                          |
|-------|--------------------------------------------------|
| name  | обязательное, до 100 символов                    |
| email | обязательное, корректный формат, до 150 символов |
| age   | обязательное, от 0 до 150                        |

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

Адреса в `_links` строятся по адресу, с которым пришёл клиент: при запросе через шлюз это порт 8080, при прямом обращении к сервису порт 8082.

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
  "timestamp": "2026-12-12T12:00:00.123456"
}
```

| Статус | Когда                                          |
|--------|------------------------------------------------|
| 400    | невалидные данные, сломанный JSON, id не число |
| 404    | пользователь не найден                         |
| 409    | email уже занят                                |

## Swagger / OpenAPI

Документация API генерируется библиотекой springdoc-openapi. Swagger UI доступен напрямую у сервиса:

| Что                         | URL                                      |
|-----------------------------|------------------------------------------|
| Swagger UI (тестирование)   | http://localhost:8082/swagger-ui.html    |
| Спецификация OpenAPI (JSON) | http://localhost:8082/v3/api-docs        |
| Спецификация OpenAPI (YAML) | http://localhost:8082/v3/api-docs.yaml   |

В Swagger UI можно изучить все эндпоинты, схемы запросов и ответов, коды ошибок и выполнить запросы кнопкой **Try it out**.

## HATEOAS

Ответы содержат ссылки в формате HAL (`application/hal+json`), по которым клиент может перемещаться по API.

| Ресурс            | Ссылки                                                                   |
|-------------------|--------------------------------------------------------------------------|
| `/api`            | `self`, `users`                                                          |
| `/api/users`      | `self` (и `self`, `users` у каждого пользователя в `_embedded.users`)    |
| `/api/users/{id}` | `self`, `users`                                                          |

Начать можно с `GET /api`, дальше переходить по ссылкам из `_links`. Адрес созданного пользователя также возвращается в заголовке `Location`.

## Kafka Producer

За отправку событий отвечает класс `UserEventProducerImpl` (интерфейс `UserEventProducer`). В качестве ключа сообщения используется email пользователя.

События отправляются в следующих случаях:

| Метод `UserService` | Событие Kafka           |
|---------------------|-------------------------|
| `create()`          | `CREATED`               |
| `delete()`          | `DELETED`               |
| `update()`          | событие не отправляется |

Формат событий:

```json
{
  "email": "ivan@mail.ru",
  "operation": "CREATED"
}
```

| Операция  | Описание                    |
|-----------|-----------------------------|
| `CREATED` | Пользователь успешно создан |
| `DELETED` | Пользователь удалён         |

Отправка выполняется после успешного commit транзакции БД. Если транзакция откатывается, событие не отправляется.

Важно: текущая реализация не гарантирует доставку события при недоступности Kafka после commit БД. Для гарантированной доставки в дальнейшем можно использовать Transactional Outbox Pattern.

## Отказоустойчивость

Запросы к сервису проходят через `api-gateway`, где настроен circuit breaker (Resilience4j):

- если `user-service` не отвечает или не успевает ответить за 5 секунд, шлюз возвращает ответ **503** с JSON-описанием;
- когда доля неудачных вызовов превышает 50% (после 5 вызовов), цепь размыкается и запросы сразу получают 503, не нагружая упавший сервис;
- через 10 секунд шлюз пропускает пробные запросы, и при успехе работа восстанавливается.

Пример ответа шлюза:

```json
{
  "status": 503,
  "error": "Service Unavailable",
  "service": "user-service",
  "message": "Сервис user-service временно недоступен. Повторите запрос позже.",
  "timestamp": "2026-12-12T12:00:00.123456"
}
```

Параметры circuit breaker лежат на config-server в `configurations/api-gateway.yml`. Ответы сервиса с ошибками 4xx и 5xx шлюз передаёт клиенту как есть.

## Тесты

```bash
mvn test
```

| Класс                       | Тип                                                                    | Docker   |
|-----------------------------|------------------------------------------------------------------------|----------|
| `UserControllerTest`        | API через MockMvc, сервис замокан                                      | не нужен |
| `ApiRootControllerTest`     | корневой ресурс API через MockMvc                                      | не нужен |
| `UserModelAssemblerTest`    | юнит-тест формирования ссылок HATEOAS                                  | не нужен |
| `UserServiceImplTest`       | юнит-тесты, Mockito                                                    | не нужен |
| `UserEventProducerImplTest` | юнит-тест, `KafkaTemplate` замокан                                     | не нужен |
| `UserApiIntegrationTest`    | сквозные тесты на PostgreSQL в Testcontainers (продюсер Kafka замокан) | **нужен** |

Тестовая БД поднимается и удаляется автоматически и не затрагивает БД из `docker-compose.yml`. Схема в ней создаётся из `init.sql`, перед каждым тестом таблица очищается.

Для тестов используется отдельный `src/test/resources/application.properties`: в нём отключены config-server и Eureka, поэтому тесты не требуют запущенной инфраструктуры.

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
│   ├── UserEventProducer          
│   └── impl/
│       └── UserEventProducerImpl  
├── repository/
│   └── UserRepository
└── service/
    ├── UserService               
    └── impl/
        └── UserServiceImpl        

src/main/resources/
├── application.properties         
└── logback.xml
```

Контроллер зависит от интерфейса `UserService`, реализацию подставляет Spring. Entity наружу не отдаётся: контроллер работает только с DTO.

## Логи

Пишутся в консоль (INFO и выше) и в файл `logs/user-service.log`. В файл также попадают SQL-запросы к БД. Настройка в `src/main/resources/logback.xml`.

В логах Kafka Producer можно увидеть информацию об отправке событий и возможных ошибках.