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
