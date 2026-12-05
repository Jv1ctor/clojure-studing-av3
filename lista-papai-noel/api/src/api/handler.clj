(ns api.handler
  (:require [compojure.core :refer :all]
            [compojure.route :as route]
            [ring.middleware.defaults :refer [wrap-defaults api-defaults]]
            [ring.middleware.json :refer [wrap-json-body wrap-json-response]]
            [ring.util.response :refer [response]]
            [api.regras :as regras]))

(defroutes app-routes
  (GET "/" [] (response {:status "API Papai Noel no ar"}))

  ;; Recebe: {"criancas": [["+", "Tininha"], ["-", "Carlinhos"], ...]}
  ;; Devolve: {"nomes": [...], "comportaram": 7, "naoComportaram": 9}
  (POST "/lista" request
    (let [criancas (get-in request [:body :criancas])]
      (response (regras/processarLista criancas))))

  (route/not-found (response {:erro "Rota nao encontrada"})))

(def app
  (-> app-routes
      (wrap-json-body {:keywords? true})   ;; JSON do corpo -> mapa Clojure
      wrap-json-response                   ;; mapa Clojure -> JSON na resposta
      (wrap-defaults api-defaults)))       ;; api-defaults: sem anti-forgery (CSRF)
