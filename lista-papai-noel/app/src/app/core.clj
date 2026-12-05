(ns app.core
  (:require [clj-http.client :as client]
            [cheshire.core :as json])
  (:gen-class))

(def apiUrl "http://localhost:3000/lista")

;; Lê os N pares "+ Nome": cada (read) pega um token ("+" e depois "Tininha").
;; mapv é ansioso (não preguiçoso), então a leitura acontece agora, sem doall.
(defn lerCriancas [n]
    (mapv (fn [_] [(str (read)) (str (read))]) (range n))
)

;; Cheshire: mapa -> texto JSON (envio) e texto JSON -> mapa (resposta).
(defn consultarApi [input]
    (let
        [
            corpo    (json/generate-string {:criancas input})
            resposta (client/post apiUrl {:body corpo :content-type :json})
        ]

        (json/parse-string (:body resposta) true)
    )
)

;; Alternativa: deixar o clj-http converter sozinho (ele usa o cheshire por baixo dos panos).
;; :form-params + :content-type :json -> mapa vira JSON no envio
;; :as :json                          -> resposta JSON já vem como mapa com :keywords
;;
;; (defn consultarApi [input]
;;     (let
;;         [
;;             resposta (client/post apiUrl {:form-params  {:criancas input}
;;                                           :content-type :json
;;                                           :as           :json})
;;         ]
;;
;;         (:body resposta)
;;     )
;; )

(defn imprimirResultado [{:keys [nomes comportaram naoComportaram]}]
    (mapv println nomes)
    (println)
    (println
        (str "Se comportaram: " comportaram " | Nao se comportaram: " naoComportaram)
    )
)

;; Opção 1: lê N e as crianças, consulta a API e imprime.
(defn processarLista []
    (println "Digite N e, em seguida, as N linhas (ex: + Tininha):")
    (imprimirResultado (consultarApi (lerCriancas (read))))
)


;; ---------------- Interface (menu) ----------------

(defn mostrarMenu []
    (println)
    (println "===== Lista do Papai Noel =====")
    (println "1 - Processar lista de criancas")
    (println "0 - Sair")
    (print "Opcao: ")
    (flush)
)

;; Mostra o menu e lê a opção digitada como texto ("1", "0", ...).
(defn lerOpcao []
    (mostrarMenu)
    (str (read))
)

(defn executarOpcao [opcao]
    (cond
        (= opcao "1") (processarLista)
        :else         (println "Opcao invalida:" opcao)
    )
)


;; Sem loop: (repeatedly lerOpcao) é uma sequência lazy e infinita de opções.
;; take-while para quando a opção lida for "0"; cada opção só é lida quando a anterior termina.
;; O corpo do defn já roda as expressões em ordem: primeiro o menu, depois a despedida.
(defn -main [& args]
    (->> (repeatedly lerOpcao)
         (take-while #(not= % "0"))
         (map executarOpcao)
         (dorun))
    (println "Ate o proximo natal!")
)
