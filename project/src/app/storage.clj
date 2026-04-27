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
