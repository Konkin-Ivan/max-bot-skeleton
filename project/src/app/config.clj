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
  (Integer/parseInt (or (env :TIMEOUT) "35000")))

(def reconnect-delay-ms
  (Integer/parseInt (or (env :RECONNECT_DELAY) "5000")))
