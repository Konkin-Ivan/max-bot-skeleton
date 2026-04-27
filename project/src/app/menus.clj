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
