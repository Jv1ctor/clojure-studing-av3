(ns api.regras)

;; Regras de negócio (mesmas funções da resolução original).
;; Cada entrada é um par ["+" "Tininha"] ou ["-" "Carlinhos"].

(defn filterAndCountPositives [inputs]
    (let
        [
            data (filter #(= (str (first %)) "+") inputs)
            countData (count data)
        ]

        (list data countData)
    )
)


(defn filterAndCountNegatives [inputs]
    (let
        [
            data (filter #(= (str (first %)) "-") inputs)
            countData (count data)
        ]

        (list data countData)
    )
)

(defn orderingNames [inputs]
    (let
        [
            names (map #(str (second %)) inputs)
            result (sort names)
        ]

        result
    )
)


;; Junta tudo num mapa, que a API devolve como JSON.
(defn processarLista [inputs]
    (let
        [
            [listN countN] (filterAndCountNegatives inputs)
            [listP countP] (filterAndCountPositives inputs)
        ]

        {:nomes          (orderingNames inputs)
         :comportaram    countP
         :naoComportaram countN}
    )
)
