(ns app.core
  (:require [app.api :as api]
            [app.handlers :as handlers]
            [app.config :as config]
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
