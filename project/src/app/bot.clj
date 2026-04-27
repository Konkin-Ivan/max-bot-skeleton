(ns app.bot
  (:require [clj-http.client :as http]
            [cheshire.core :as json]
            [dotenv :refer [env]]))

(def token (env :MAX_BOT_TOKEN))
(def api-url "https://platform-api.max.ru")

(defn get-updates [marker]
  (try
    (let [params (cond-> {"timeout" 30
                          "limit" 100}
                   marker (assoc "marker" marker))]
      (http/get (str api-url "/updates")
                {:headers {"Authorization" token}
                 :query-params params
                 :as :json
                 :socket-timeout 35000
                 :connection-timeout 5000}))
    (catch Exception e
      (println "Long poll error:" (.getMessage e))
      nil)))

(defn send-message [user-id text]
  (try
    (println "📤 Sending to user" user-id ":" text)
    (let [response (http/post (str api-url "/messages")
                    {:headers {"Authorization" token
                               "Content-Type" "application/json"}
                     :query-params {"user_id" user-id}
                     :body (json/generate-string {:text text})
                     :content-type :json
                     :accept :json
                     :as :json
                     :socket-timeout 10000
                     :connection-timeout 5000})]
      (println "✅ Message sent successfully")
      response)
    (catch Exception e
      (println "❌ Send message error:" (.getMessage e))
      (when-let [data (ex-data e)]
        (println "Status:" (:status data))
        (when (:body data)
          (println "Response body:" (:body data))))
      nil)))

(defn send-message-with-keyboard [user-id text buttons]
  (try
    (println "📤 Sending to user" user-id "with keyboard")
    (println "📤 Text:" text)
    (println "📤 Buttons:" (pr-str buttons))
    
    (let [body-json {:text text
                     :attachments [{:type "inline_keyboard"
                                   :payload {:buttons buttons}}]}
          _ (println "📤 Full JSON:" (json/generate-string body-json))
          
          response (http/post (str api-url "/messages")
                    {:headers {"Authorization" token
                               "Content-Type" "application/json"}
                     :query-params {"user_id" user-id}
                     :body (json/generate-string body-json)
                     :content-type :json
                     :accept :json
                     :as :json
                     :socket-timeout 10000
                     :connection-timeout 5000})]
      (println "✅ Menu sent successfully")
      response)
    (catch Exception e
      (println "❌ Send message error:" (.getMessage e))
      (when-let [data (ex-data e)]
        (println "Status:" (:status data))
        (when (:body data)
          (println "Response body:" (:body data))))
      nil)))

(defn answer-callback [callback-id notification]
  (http/post (str api-url "/answers")
    {:headers {"Authorization" token}
     :query-params {"callback_id" callback-id}
     :body (json/generate-string {:notification notification})
     :as :json}))
