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
