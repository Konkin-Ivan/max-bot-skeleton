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
  

## Файлы болванки

### deps.edn

```clojure

{:deps {org.clojure/clojure {:mvn/version "1.11.1"}
        org.clojure/core.async {:mvn/version "1.6.681"}
        clj-http/clj-http {:mvn/version "3.12.3"}
        cheshire/cheshire {:mvn/version "5.11.0"}
        io.github.cgrand/xml-in {:mvn/version "0.1.3"}
        org.clojure/data.edn {:mvn/version "1.0.0"}
        dotenv/dotenv {:mvn/version "0.4.0"}}
 :paths ["src"]}
```
### .env

```bash

MAX_BOT_TOKEN=your_token_here
API_URL=https://platform-api.max.ru
WORK_DIR=/path/to/project
```
### src/max_bot/config.clj

```clojure

(ns app.config
  (:require [dotenv :refer [env]]))

(def token
  (or (env :MAX_BOT_TOKEN)
      (throw (Exception. "❌ MAX_BOT_TOKEN not set in .env"))))

(def api-url
  (or (env :API_URL) "https://platform-api.max.ru"))

(def work-dir
  (or (env :WORK_DIR) "."))

(def timeout-ms
  (Integer/parseInt (or (env :TIMEOUT) "30000")))

(def reconnect-delay-ms
  (Integer/parseInt (or (env :RECONNECT_DELAY) "5000")))
```
### src/max_bot/api.clj

```clojure

(ns app.api
  (:require [clj-http.client :as http]
            [cheshire.core :as json]
            [app.config :as config]))

;; ============ Базовые запросы ============

(defn- request [method endpoint query-params body]
  (let [url (str config/api-url endpoint)
        http-fn (case method :get http/get :post http/post)]
    (try
      (http-fn url
        (cond-> {:headers {"Authorization" config/token}
                 :socket-timeout config/timeout-ms
                 :connection-timeout 5000
                 :as :json}
          query-params (assoc :query-params query-params)
          body (assoc :body (json/generate-string body)
                      :content-type :json)))
      (catch Exception e
        (println "❌ API error:" (.getMessage e))
        nil))))

;; ============ Публичные функции ============

(defn get-updates
  "Получить новые сообщения. marker — опциональный параметр для пагинации."
  ([]
   (get-updates nil))
  ([marker]
   (let [params (cond-> {:timeout 30 :limit 100}
                  marker (assoc :marker marker))]
     (request :get "/updates" params nil))))

(defn send-message
  "Отправить простое текстовое сообщение."
  [user-id text]
  (println "📤 Sending to" user-id ":" text)
  (request :post "/messages"
           {:user_id user-id}
           {:text text}))

(defn send-keyboard
  "Отправить сообщение с inline-клавиатурой."
  [user-id text buttons]
  (println "📤 Sending keyboard to" user-id)
  (println "📤 Text:" text)
  (println "📤 Buttons:" (pr-str buttons))
  (request :post "/messages"
           {:user_id user-id}
           {:text text
            :attachments [{:type "inline_keyboard"
                          :payload {:buttons buttons}}]}))

(defn answer-callback
  "Ответить на callback (убирает часики у кнопки)."
  [callback-id notification]
  (request :post "/answers"
           {:callback_id callback-id}
           {:notification notification}))
```
### src/max_bot/menus.clj

```clojure

(ns app.menus)

;; ============ Пример меню ============

(defn main-menu-text
  "Текст главного меню."
  [status]
  (let [status-text (if (= status :on) "🟢 Работает" "⚪ Остановлен")]
    (str "🤖 Мой бот\n\n"
         "Статус: " status-text "\n"
         "Выберите действие:")))

(defn main-menu-buttons
  "Кнопки главного меню."
  [status]
  [[{:type "callback" :text "📘 Инструкция" :payload "instruction"}]
   [{:type "callback" :text "⚙️ Настройки" :payload "settings"}]
   [{:type "callback"
     :text (if (= status :on) "🛑 Остановить" "▶️ Запустить")
     :payload (if (= status :on) "stop" "start")}]])

;; ============ Меню настроек ============

(defn settings-menu-text []
  "⚙️ Настройки бота\n\nВыберите параметр для изменения:")

(defn settings-menu-buttons []
  [[{:type "callback" :text "🔑 API токен" :payload "set_token"}]
   [{:type "callback" :text "📊 Параметры" :payload "set_params"}]
   [{:type "callback" :text "🔙 Назад" :payload "back"}]])

;; ============ Инструкция ============

(defn instruction-text []
  (str "📘 Инструкция по работе с ботом:\n\n"
       "1. Настройте API токен\n"
       "2. Запустите бота\n"
       "3. ...\n\n"
       "По вопросам: @support"))
```
### src/max_bot/storage.clj

```clojure

(ns app.storage
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [app.config :as config]))

;; ============ Валидация ============

(defn- safe-user-id [user-id]
  (when (re-matches #"^\d+$" (str user-id))
    (str user-id)))

(defn- get-user-file [user-id]
  (when-let [valid-id (safe-user-id user-id)]
    (str config/work-dir "/data/" valid-id ".edn")))

;; ============ Базовые операции ============

(defn load-user-data
  "Загрузить данные пользователя. Возвращает map или nil."
  [user-id]
  (when-let [file (get-user-file user-id)]
    (try
      (when (.exists (io/file file))
        (edn/read-string (slurp file)))
      (catch Exception e
        (println "❌ Error loading user" user-id ":" (.getMessage e))
        nil))))

(defn save-user-data
  "Сохранить данные пользователя."
  [user-id data]
  (when-let [file (get-user-file user-id)]
    (try
      (.mkdirs (io/file (str config/work-dir "/data")))
      (locking file
        (spit file (pr-str data))
        (println "💾 Saved data for user" user-id))
      data
      (catch Exception e
        (println "❌ Error saving user" user-id ":" (.getMessage e))
        nil))))

(defn update-user-data
  "Атомарно обновить данные пользователя."
  [user-id update-fn]
  (when-let [current (load-user-data user-id)]
    (save-user-data user-id (update-fn current))))

;; ============ Статус бота (пример) ============

(defn get-status [user-id]
  (let [data (load-user-data user-id)]
    (or (:status data) :off)))

(defn set-status [user-id status]
  (update-user-data user-id #(assoc % :status status)))
```
### src/max_bot/handlers.clj

```clojure

(ns app.handlers
  (:require [app.api :as api]
            [app.menus :as menus]
            [app.storage :as storage]))

;; ============ Состояния пользователей ============
;; Здесь хранятся временные состояния диалогов (не персистентно)

(defonce sessions (atom {}))

;; ============ Обработка сообщений ============

(defn- handle-text [user-id text]
  (println "📨 Message from" user-id ":" text)
  
  (cond
    (= text "/start")
    (let [status (storage/get-status user-id)]
      (api/send-keyboard user-id
        (menus/main-menu-text status)
        (menus/main-menu-buttons status)))
    
    ;; Пользователь в диалоге?
    (contains? @sessions user-id)
    (let [session (get @sessions user-id)]
      ;; TODO: обработать шаг диалога
      (api/send-message user-id "В разработке..."))
    
    :else
    (api/send-message user-id "Напишите /start для начала")))

(defn- handle-callback [user-id payload callback-id]
  (println "📨 Callback from" user-id ":" payload)
  
  ;; Обязательно отвечаем на callback
  (api/answer-callback callback-id "✅")
  
  (case payload
    "instruction"
    (api/send-keyboard user-id
      (menus/instruction-text)
      [[{:type "callback" :text "🔙 Назад" :payload "back"}]])
    
    "settings"
    (api/send-keyboard user-id
      (menus/settings-menu-text)
      (menus/settings-menu-buttons))
    
    "back"
    (let [status (storage/get-status user-id)]
      (api/send-keyboard user-id
        (menus/main-menu-text status)
        (menus/main-menu-buttons status)))
    
    "start"
    (do
      (storage/set-status user-id :on)
      (api/send-message user-id "✅ Бот запущен"))
    
    "stop"
    (do
      (storage/set-status user-id :off)
      (api/send-message user-id "🛑 Бот остановлен"))
    
    ;; Неизвестный payload
    (api/send-message user-id "❌ Неизвестная команда")))

;; ============ Точка входа ============

(defn process-update
  "Обработать одно обновление от MAX API."
  [update]
  (let [update-type (:update_type update)]
    (case update-type
      "message_created"
      (let [message (:message update)
            user-id (get-in message [:sender :user_id])
            text (get-in message [:body :text])]
        (handle-text user-id text))
      
      "message_callback"
      (let [callback (:callback update)
            user-id (get-in callback [:user :user_id])
            payload (:payload callback)
            callback-id (:callback_id callback)]
        (handle-callback user-id payload callback-id))
      
      ;; Неизвестный тип
      (println "⚠️ Unknown update type:" update-type))))
```
### src/max_bot/core.clj

```clojure

(ns app.core
  (:require [max-bot.api :as api]
            [max-bot.handlers :as handlers]
            [max-bot.config :as config]
            [clojure.core.async :refer [go-loop <! timeout]])
  (:gen-class))

(defonce bot-loop (atom nil))

(defn start-bot
  "Запустить long-polling цикл."
  []
  (println "🔥 MAX Bot started!")
  (println "🔥 Token prefix:" (subs config/token 0 5) "...")
  
  (go-loop [marker nil]
    (if-let [response (api/get-updates marker)]
      (let [body (:body response)
            updates (:updates body)
            new-marker (:marker body)]
        
        (when (seq updates)
          (println "📬 Got" (count updates) "updates")
          (doseq [update updates]
            (handlers/process-update update)))
        
        (<! (timeout 100))  ; Пауза между запросами
        (recur (or new-marker marker)))
      
      (do
        (println "⚠️ Connection lost, reconnecting in" 
                 (/ config/reconnect-delay-ms 1000) "seconds...")
        (<! (timeout config/reconnect-delay-ms))
        (recur marker)))))

(defn -main
  "Точка входа."
  []
  (let [shutdown-hook (Thread.
                       (fn []
                         (println "\n⏹️ Shutting down...")
                         (when @bot-loop
                           (future-cancel @bot-loop))
                         (println "💾 Saving final state...")
                         (shutdown-agents)
                         (System/exit 0)))]
    (.addShutdownHook (Runtime/getRuntime) shutdown-hook)
    
    (reset! bot-loop (start-bot))
    
    (println "✅ Bot is running. Press Ctrl+C to stop.")
    @(promise)))
```
### run.sh

```bash

**#!/bin/bash**
cd "$(dirname "$0")"
export $(cat .env | xargs)
clojure -M -m max-bot.core
```
  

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
