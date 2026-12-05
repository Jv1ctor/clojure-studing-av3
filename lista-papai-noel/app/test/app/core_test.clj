(ns app.core-test
  (:require [clojure.test :refer :all]
            [app.core :refer :all]))

(deftest test-lerCriancas
  (testing "le N pares do stdin com take"
    (is (= [["+" "Tininha"] ["-" "Carlinhos"]]
           (with-in-str "+ Tininha\n- Carlinhos\n" (lerCriancas 2))))))

(deftest test-executarOpcao
  (testing "opcao invalida avisa o usuario"
    (is (re-find #"Opcao invalida: 9" (with-out-str (executarOpcao "9"))))))

(deftest test-main-sem-loop
  (testing "para na opcao 0 e nao le o que vem depois"
    (let [saida (with-out-str (with-in-str "9\n0\n1\n" (-main)))]
      (is (re-find #"Opcao invalida: 9" saida))
      (is (re-find #"Ate o proximo natal!" saida)))))
