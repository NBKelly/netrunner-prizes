(defproject card-back-manager "0.1.0-SNAPSHOT"
  :description "Simple GUI for managing card-backs.edn"
  :dependencies [[org.clojure/clojure "1.11.1"]
                 [cljfx "1.7.23"]
                 [org.openjfx/javafx-base "21"]
                 [org.openjfx/javafx-controls "21"]  ;; add controls
                 [org.openjfx/javafx-graphics "21"]]
  :main card-back-manager.core
  :jvm-opts ["-Dprism.order=sw"]
  :repl-options {:init-ns card-back-manager.core})
