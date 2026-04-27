# Макс-бот на Clojure: Производственный-шаблон за 15 минут

Основано на документации: [https://dev.max.ru/docs-api](https://dev.max.ru/docs-api)

## Этапы создания

### Этап 1. Long-polling цикл

Бот постоянно ходит в `GET /updates` с маркером. Получает новые сообщения → обрабатывает → повторяет с новым маркером.

### Этап 2. Обработка двух типов апдейтов

- `message_created` — пользователь написал текст
- `message_callback` — пользователь нажал кнопку

### Этап 3. Ответы бота

- Простой текст → `POST /messages`
- С кнопками → `POST /messages` c `attachments: [{type: "inline_keyboard"}]`
- На любой callback → `POST /answers` (убирает часики у кнопки)

### Этап 4. State machine для диалогов

Храните в atom `{user-id {:step :broker :temp-data ...}}`. При каждом сообщении смотрю, на каком шаге пользователь.

### Этап 5. Хранение данных

- `clojure.edn/read-string` — безопасно
- Валидация user-id в путях (`#"\d+"`)
- Блокировка файлов при записи (`locking`)

### Этап 6. Graceful shutdown

ShutdownHook → отменить go-loop → сохранить данные → exit

**Итог:** Цикл → обновление → ответы → состояния → файлы → graceful shutdown. Всё.

## Структура проекта

```text

max-bot-template/
├── src/
│   └── app/
│       ├── core.clj
│       ├── api.clj
│       ├── handlers.clj
│       ├── menus.clj
│       ├── storage.clj
│       └── config.clj
├── .env
├── deps.edn
└── run.sh
```
![](./doc/2026-04-27_14-49-52.png)
![](./doc/2026-04-27_14-57-53.png)

## Быстрый старт

```bash

# 1. Создать проект
mkdir my-bot && cd my-bot
mkdir -p src/max_bot data

# 2. Скопировать все файлы болванки

# 3. Заполнить .env
echo "MAX_BOT_TOKEN=ваш_токен" > .env

# 4. Запустить
chmod +x run.sh
./run.sh
```
  

## Куда добавлять свою логику

|   |   |
|---|---|
|Файл|Что менять|
|handlers.clj|Всю бизнес-логику|
|menus.clj|Тексты и кнопки|
|storage.clj|Какие данные сохраняются|
|api.clj|Почти не трогать|

  

## Типовой сценарий добавления команды

2. Добавить кнопку в `menus.clj`
3. Добавить обработку payload в `handlers.clj` → `handle-callback`
4. При необходимости добавить поле в `storage.clj`
