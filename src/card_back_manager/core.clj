(ns card-back-manager.core
  (:require
    [cljfx.api :as fx]
    [clojure.edn :as edn]
    [clojure.java.io :as io]
    [clojure.string :as str]
    [clojure.set :as set]
    [clojure.pprint :as pp]))

;; ----- IO -----
(defn- png-files [folder] (->> (file-seq (io/file (str "img/card-backs/" folder)))
                               (filter #(.isFile %)) (map #(.getName %))
                               (filter #(str/ends-with? % ".png"))
                               (mapv #(subs % 0 (- (count %) 4)))))
(defn- unknown-files [files data]
  (let [known-files (set (mapv :file (vals data)))] (set/difference (set files) known-files)))
(def data-path "data/card-backs.edn")
(defn- unknown-entry [filename]
  [(keyword filename) {:description "fixme"
                       :name (str "unknown-" filename)
                       :prize true
                       :file filename
                       :side :both}])
(defn load-data []
  (let [images (mapcat png-files ["corp" "runner" "both"])
        data (-> data-path slurp edn/read-string)
        unknown (unknown-files images data)
        unknown-entries (into {} (mapv unknown-entry unknown))]
    (prn unknown)
    (merge data unknown-entries)))
(defn save-data! [data] (spit data-path (with-out-str (pp/write data :dispatch pp/code-dispatch))))
(def groups-path "data/groups.edn")
(defn load-groups [] (vec (edn/read-string (slurp groups-path))))

;; ----- APP STATE -----
(def state (atom {:entries (load-data) :selected-key nil}))
(def groups (atom (load-groups)))
(def sides [:corp :runner :both])

;; ----- HELPERS -----
(defn unwrap-entry [key entries] (when key {:key key :data (key entries)}))
(defn list-items [entries] (sort-by
                             (juxt #(-> % :data :group) #(-> % :data :name))
                             (mapv #(unwrap-entry % entries) (keys entries))))
(defn update-entry [entries k f]
  (mapv #(let [[ek ev] (first %)]
           (if (= ek k)
             {ek (f ev)}
             %))
        entries))
(defn image-path [{:keys [side file] :as data}]
  (when (and side file) (str "file:img/card-backs/" (name side) "/" file ".png")))
(defn find-entry [entries k] (some #(when (= (ffirst %) k) %) entries))

;; ----- COMPONENT HELPERS -----

(defn- label [text] {:fx/type :label :text text :min-width 100})
(defn- wrapped [text c]
  {:fx/type :h-box :spacing 5 :alignment :center-left :children [(label (str text ":")) c]})
(defn- text-field [text data item key]
  (wrapped text {:fx/type :text-field :min-width 400 :prompt-text text :text (item data)
                 :on-text-changed {:event/type ::edit :k key :field item}}))
(defn- combo [text data field items key]
  (wrapped text {:fx/type :combo-box
                 :prompt-text text
                 :value (field data)
                 :items items
                 :on-value-changed {:event/type ::edit :k key :field field}}))
(defn- button [text ev disable?]
  (let [m {:fx/type :button :text text :on-action {:event/type ev}}]
    (if disable? (assoc m :disable disable?) m)))

;; ----- UI STATE -----

(defn editor-panel [{:keys [k data] :as s}]
  {:fx/type :v-box :spacing 10 :padding 10
   :children [(label (str "Editing: " k))
              (text-field "Display name" data :name key)
              (text-field "Description" data :description key)
              (combo "Group" data :group @groups key)
              (wrapped "Prize" {:fx/type :check-box :selected (boolean (:prize data))
                                :on-selected-changed {:event/type ::edit :k key :field :prize}})
              (combo "Side" data :side [:corp :runner :both] key)
              {:fx/type :h-box
               :spacing 10
               :children [{:fx/type :image-view
                           :fit-width 200
                           :preserve-ratio true
                           :image {:fx/type :image :url (image-path data)}}]}]})

(defn view [{:keys [entries selected-key]}]
  (let [selected (unwrap-entry selected-key entries)]
    {:fx/type :stage
     :showing true
     :title "Card Back Manager"
     :width 900
     :height 900
     :scene {:fx/type :scene
             :root {:fx/type :border-pane
                    :left {:fx/type :v-box :spacing 10 :padding 10
                           :children [(label "Entries")
                                      {:fx/type :list-view
                                       :items (list-items entries)
                                       :on-selected-item-changed {:event/type ::select}
                                       :cell-factory {:fx/cell-type :list-cell
                                                       :describe (fn [{:keys [data]}]
                                                                   {:text (:name data)})}}]}
                    :center (if selected (editor-panel selected) {:fx/type :pane})
                    :bottom {:fx/type :h-box :spacing 10 :padding 10
                             :children [(button "Save" ::save nil)]}}}}))

(defn handle-event [{:keys [event/type fx/event k field] :as e}]
  (case type
    ::select (swap! state assoc :selected-key (:key event))
    ::edit (let [selected (:selected-key @state)]
             (swap! state assoc-in [:entries selected field] event))
    ::save (save-data! (:entries @state))
    nil))

(def renderer (fx/create-renderer
                :middleware (fx/wrap-map-desc assoc :fx/type view)
                :opts {:fx.opt/map-event-handler handle-event}))

(fx/mount-renderer state renderer)
