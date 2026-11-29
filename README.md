# user-service

REST API для управления пользователями на Spring Boot 4, Spring Data JPA и PostgreSQL.

## Стек

- Java 17
- Spring Boot 4.0.9 (Web MVC, Data JPA, Validation)
- PostgreSQL 16 (в Docker)
- JUnit 5, Mockito, MockMvc, Testcontainers

## Требования

- JDK 17+
- Docker и Docker Compose
- Maven (или запуск из IntelliJ IDEA)

## Запуск

### 1. База данных

В корне проекта лежат `docker-compose.yml` и `init.sql`. Таблица `users` создаётся автоматически из `init.sql` при первом запуске.

```bash
docker compose up -d
```

Проверить, что БД поднялась:

```bash
docker compose ps
docker compose logs -f postgres
```

Параметры подключения (совпадают с `application.properties`):

| Параметр | Значение     |
|----------|--------------|
| Хост     | localhost    |
| Порт     | 5432         |
| База     | user_service |
| Логин    | postgres     |
| Пароль   | postgres     |

### 2. Приложение

```bash
mvn spring-boot:run
```

или запустить класс `UserServiceApplication` из IDE. Приложение стартует на `http://localhost:8080`.

### 3. Остановка

```bash
docker compose stop     # остановить БД, данные сохраняются
docker compose start    # запустить снова
docker compose down     # удалить контейнер, данные остаются в томе pgdata
```

Полный сброс БД (данные будут удалены):

```bash
docker compose down -v
docker compose up -d
```

Скрипт `init.sql` выполняется только при первом запуске с пустым томом. Если меняешь структуру таблицы, пересоздай том командой выше.

## API

Базовый URL: `http://localhost:8080/api/users`

| Метод  | URL               | Описание                    | Успех            | Ошибки        |
|--------|-------------------|-----------------------------|------------------|---------------|
| GET    | `/api/users`      | Список всех пользователей   | 200              |               |
| GET    | `/api/users/{id}` | Пользователь по id          | 200              | 404           |
| POST   | `/api/users`      | Создать пользователя        | 201 + `Location` | 400, 409      |
| PUT    | `/api/users/{id}` | Обновить пользователя       | 200              | 400, 404, 409 |
| DELETE | `/api/users/{id}` | Удалить пользователя        | 204              | 404           |

### Тело запроса (POST и PUT)

```json
{
  "name": "Иван",
  "email": "ivan@mail.ru",
  "age": 25
}
```

| Поле  | Правила                                           |
|-------|---------------------------------------------------|
| name  | обязательное, до 100 символов                     |
| email | обязательное, корректный формат, до 150 символов  |
| age   | обязательное, от 0 до 150                         |

Имя обрезается по краям, email приводится к нижнему регистру. Email должен быть уникальным.

### Ответ

```json
{
  "id": 1,
  "name": "Иван",
  "email": "ivan@mail.ru",
  "age": 25,
  "createdAt": "2026-11-29T12:00:00.123456"
}
```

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

| Статус | Когда                                                      |
|--------|------------------------------------------------------------|
| 400    | невалидные данные, сломанный JSON, id не число             |
| 404    | пользователь не найден                                     |
| 409    | email уже занят                                            |

## Тесты

```bash
mvn test
```

| Класс                     | Тип                                                  | Docker |
|---------------------------|------------------------------------------------------|--------|
| `UserControllerTest`      | API через MockMvc, сервис замокан                    | не нужен |
| `UserServiceTest`         | юнит-тесты, Mockito                                  | не нужен |
| `UserApiIntegrationTest`  | сквозные тесты на PostgreSQL в Testcontainers        | **нужен** |

Тестовая БД поднимается и удаляется автоматически и не затрагивает БД из `docker-compose.yml`. Схема в ней создаётся из `init.sql`, перед каждым тестом таблица очищается.

## Структура проекта

```
src/main/java/ru/rudnev/userservice/
├── UserServiceApplication.java
├── controller/   UserController
├── dto/          UserRequest, UserResponse, ApiError
├── entity/       User
├── exception/    UserNotFoundException, EmailAlreadyExistsException, GlobalExceptionHandler
├── mapper/       UserMapper
├── repository/   UserRepository (Spring Data JPA)
└── service/      UserService
```

Entity наружу не отдаётся: контроллер работает только с DTO.

## Логи

Пишутся в консоль (INFO и выше) и в файл `logs/user-service.log`. В файл также попадают SQL-запросы к БД. Настройка в `src/main/resources/logback.xml`.