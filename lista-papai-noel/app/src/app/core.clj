(ns app.core
  (:require [clj-http.client :as client])
  (:gen-class))

(def apiUrl "http://localhost:3000/lista")

;; Lê os N pares "+ Nome" usando take sobre uma sequência infinita de read.
;; doall força a leitura agora (take/repeatedly são preguiçosos).
(defn lerCriancas [n]
    (let
        [
            tokens (take (* 2 n) (repeatedly read))
            input  (partition 2 tokens)
        ]

        (doall (map (fn [[c nome]] [(str c) (str nome)]) input))
    )
)

;; Envia a lista para a API e devolve o JSON da resposta já como mapa.
(defn consultarApi [input]
    (let
        [
            resposta (client/post apiUrl {:form-params  {:criancas input}
                                          :content-type :json
                                          :as           :json})
        ]

        (:body resposta)
    )
)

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
    (let
        [
            n     (read)
            input (lerCriancas n)
        ]

        (try
            (imprimirResultado (consultarApi input))
            (catch java.net.ConnectException _
                (println "Erro: API fora do ar em" apiUrl)
            )
        )
    )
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

;; Mostra o menu e lê a opção digitada.
(defn lerOpcao []
    (mostrarMenu)
    (read)
)

;; cond da interface: devolve true para continuar e false para encerrar.
(defn executarOpcao [opcao]
    (cond
        (= opcao 1) (do (processarLista) true)
        (= opcao 0) (do (println "Ate o proximo natal!") false)
        :else       (do (println "Opcao invalida:" opcao) true)
    )
)


;; Sem loop: (repeatedly lerOpcao) é uma sequência lazy e infinita de opções.
;; Cada opção só é lida quando a anterior termina; take-while para no primeiro false (opção 0).
(defn -main [& args]
    (->> (repeatedly lerOpcao)
         (map executarOpcao)
         (take-while true?)
         (dorun))
)
