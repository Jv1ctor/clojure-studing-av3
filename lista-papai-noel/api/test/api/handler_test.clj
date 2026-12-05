(ns api.handler-test
  (:require [clojure.test :refer :all]
            [ring.mock.request :as mock]
            [cheshire.core :as json]
            [api.handler :refer :all]))

(deftest test-app
  (testing "rota /lista ordena e conta"
    (let [corpo    {:criancas [["+" "Tininha"] ["-" "Carlinhos"] ["+" "Aninha"]]}
          response (app (-> (mock/request :post "/lista")
                            (mock/json-body corpo)))
          dados    (json/parse-string (:body response) true)]
      (is (= 200 (:status response)))
      (is (= ["Aninha" "Carlinhos" "Tininha"] (:nomes dados)))
      (is (= 2 (:comportaram dados)))
      (is (= 1 (:naoComportaram dados)))))

  (testing "not-found route"
    (let [response (app (mock/request :get "/invalid"))]
      (is (= (:status response) 404)))))
