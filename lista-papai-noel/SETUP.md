# Lista do Papai Noel — App + API em Clojure (Leiningen)

```
lista-papai-noel/
├── SETUP.md          ← este arquivo
├── api/              ← lein new compojure api   (regras de negócio + rotas HTTP)
└── app/              ← lein new app app         (prompt infinito, consome a API)
```

**Fluxo:** o `app` lê a entrada (N e os N pares `+ Nome`) → manda um POST com JSON
para a `api` → a `api` filtra, conta e ordena → devolve JSON → o `app` imprime.

---

## 0. Pré-requisitos

```bash
java -version     # JDK 8+ (testado com 21)
lein version      # Leiningen 2.x
```

---

## 1. Criar a estrutura

```bash
mkdir lista-papai-noel
cd lista-papai-noel

lein new compojure api   # template "compojure"  -> pasta api/
lein new app app         # template "app"        -> pasta app/
```

> A sintaxe é `lein new <template> <nome-do-projeto>`.
> O nome do projeto vira o nome da pasta e o namespace raiz (`api.handler`, `app.core`).

---

## 2. Configurar a API (template `compojure`)

O template `compojure` gera um **site** (HTML), e não uma API. Ele vem com
`site-defaults`, que liga a proteção anti-forgery (CSRF): qualquer POST sem token
leva **403 "Invalid anti-forgery token"**. Para ele se comportar como API, são 3 passos:

### 2.1 `api/project.clj`: adicionar o suporte a JSON e fixar a porta

```clojure
(defproject api "0.1.0-SNAPSHOT"
  ...
  :dependencies [[org.clojure/clojure "1.10.0"]
                 [compojure "1.6.1"]
                 [ring/ring-defaults "0.3.2"]
                 [ring/ring-json "0.4.0"]     ; <- NOVO: middlewares de JSON
                 [cheshire "5.8.1"]]          ; <- NOVO: parser JSON
  :plugins [[lein-ring "0.12.5"]]
  :ring {:handler api.handler/app
         :port 3000}                          ; <- NOVO: porta fixa
  ...)
```

### 2.2 `api/src/api/handler.clj`: trocar `site-defaults` por `api-defaults` e ligar o JSON

```clojure
(ns api.handler
  (:require [compojure.core :refer :all]
            [compojure.route :as route]
            [ring.middleware.defaults :refer [wrap-defaults api-defaults]]      ; <- api-defaults
            [ring.middleware.json :refer [wrap-json-body wrap-json-response]]   ; <- NOVO
            [ring.util.response :refer [response]]
            [api.regras :as regras]))

(defroutes app-routes
  (POST "/lista" request
    (let [criancas (get-in request [:body :criancas])]
      (response (regras/processarLista criancas))))
  (route/not-found (response {:erro "Rota nao encontrada"})))

(def app
  (-> app-routes
      (wrap-json-body {:keywords? true})   ; corpo JSON  -> mapa com :keywords
      wrap-json-response                   ; mapa/vetor  -> resposta JSON
      (wrap-defaults api-defaults)))
```

### 2.3 Regras de negócio em `api/src/api/regras.clj`

Ficam aqui as funções da resolução original (`filterAndCountPositives`,
`filterAndCountNegatives`, `orderingNames`) e mais a `processarLista`, que junta
tudo num mapa `{:nomes [...] :comportaram 7 :naoComportaram 9}`.

### 2.4 Rodar e testar a API

```bash
cd api
lein ring server-headless        # sobe em http://localhost:3000 (sem abrir navegador)
# (lein ring server  -> mesmo comando, mas abre o navegador)
```

Em outro terminal:

```bash
curl -X POST localhost:3000/lista \
     -H "Content-Type: application/json" \
     -d '{"criancas": [["+","Tininha"],["-","Carlinhos"],["+","Aninha"]]}'
# {"nomes":["Aninha","Carlinhos","Tininha"],"comportaram":2,"naoComportaram":1}

lein test                        # testes com ring-mock
```

**Contrato da API**

| Método | Rota     | Corpo (JSON)                                   | Resposta (JSON)                                          |
|--------|----------|------------------------------------------------|----------------------------------------------------------|
| GET    | `/`      | –                                              | `{"status": "API Papai Noel no ar"}`                     |
| POST   | `/lista` | `{"criancas": [["+","Nome"], ["-","Nome"]]}`   | `{"nomes": [...], "comportaram": n, "naoComportaram": n}` |

---

## 3. Configurar o App (template `app`)

O template `app` já gera um programa de linha de comando: `-main` em `app.core`
e `:main ^:skip-aot app.core` no `project.clj`. Só é preciso adicionar o cliente HTTP.

### 3.1 `app/project.clj`

```clojure
(defproject app "0.1.0-SNAPSHOT"
  ...
  :dependencies [[org.clojure/clojure "1.12.2"]
                 [clj-http "3.9.1"]       ; <- NOVO: cliente HTTP
                 [cheshire "5.8.1"]]      ; <- NOVO: necessário para :as :json / :content-type :json
  :main ^:skip-aot app.core
  ...)
```

### 3.2 `app/src/app/core.clj`: menu (`cond`) + `repeatedly read` lazy + consumo da API

```clojure
(ns app.core
  (:require [clj-http.client :as client])
  (:gen-class))

(def apiUrl "http://localhost:3000/lista")

(defn lerCriancas [n]                                    ; take sobre uma sequência infinita de read
  (doall (map (fn [[c nome]] [(str c) (str nome)])
              (partition 2 (take (* 2 n) (repeatedly read))))))

(defn consultarApi [input]
  (:body (client/post apiUrl {:form-params  {:criancas input}
                              :content-type :json        ; envia como JSON
                              :as           :json})))    ; já converte a resposta em mapa

;; ---- Interface: menu com cond ----
(defn lerOpcao []
  (mostrarMenu)                 ; imprime "1 - Processar lista / 0 - Sair / Opcao: "
  (read))                       ; lê a opção digitada (sair sempre com 0)

(defn executarOpcao [opcao]     ; true = continua, false = encerra
  (cond
    (= opcao 1) (do (processarLista) true)
    (= opcao 0) (do (println "Ate o proximo natal!") false)
    :else       (do (println "Opcao invalida:" opcao) true)))

;; ---- Sem loop/recur: sequência lazy infinita de opções ----
(defn -main [& args]
  (->> (repeatedly lerOpcao)    ; lazy e infinita: só lê a próxima opção quando precisa
       (map executarOpcao)      ; executa cada opção (também lazy)
       (take-while true?)       ; corta no primeiro false, ou seja, na opção 0
       (dorun)))                ; força a sequência a rodar (sem guardar nada na memória)
```

**Como o "prompt infinito" funciona sem `loop`:**
- `(repeatedly lerOpcao)` descreve infinitas leituras, mas nada é lido até alguém pedir o próximo item.
- O `dorun` pede um item por vez → `take-while` pede ao `map` → o `map` pede ao `repeatedly`,
  que mostra o menu e chama `read` → o `executarOpcao` roda o `cond`.
- Quando o `cond` devolve `false` (opção `0`), o `take-while` para e nenhuma opção a mais é lida.
- Isso funciona um item por vez porque `repeatedly` **não é chunked**. Uma seq chunked, como `(range 100)` ou um vetor, realizaria 32 itens de uma vez.

Observações:
- `(repeatedly read)` é **infinita**, e o `take` pega só os `2*N` tokens necessários.
- `doall` é obrigatório: `take` e `map` são preguiçosos, e sem ele a leitura poderia
  acontecer depois, já fora do lugar certo.
- `read` lê `+` e `Tininha` como **símbolos**; o `(str ...)` transforma em string antes de
  mandar para a API.

### 3.3 Rodar o App (com a API já no ar)

```bash
cd app
lein run                    # interativo: 1 = processar lista, 0 = sair
lein run < entrada.txt      # arquivo de exemplo: "1" antes de cada lista e "0" no fim
lein test
```

---

## 4. Rodando tudo (resumo)

```bash
# Terminal 1
cd lista-papai-noel/api && lein ring server-headless

# Terminal 2
cd lista-papai-noel/app && lein run < entrada.txt
```

---

## 5. Erros comuns

| Sintoma | Causa / Solução |
|---|---|
| `403 Invalid anti-forgery token` no POST | Ainda está com `site-defaults`. Troque por `api-defaults`. |
| `:body` chega como `nil` ou como stream na rota | Faltou `wrap-json-body`, ou ele está fora de ordem no `->`. |
| Resposta sai como texto `{:nomes ...}` e não como JSON | Faltou `wrap-json-response`. |
| `Connection refused` no app | A API não está rodando, ou está em outra porta (confira `:port 3000`). |
| `clj-http: cheshire not found` / `:as :json` não funciona | Adicione `[cheshire "..."]` nas dependências do app. |
| App fica parado esperando | É o prompt: ele está esperando a opção (ou o N, depois do `1`). Digite a entrada ou use `< entrada.txt`. |
| Menu aparece 32 vezes / lê opções demais | A sequência ficou chunked (ex.: `(map f (range 100))` ou um vetor). Use `repeatedly`. |

---

## 6. Alternativa: template `compojure-api` (metosin)

Se a prova usar `lein new compojure-api api` em vez de `lein new compojure api`,
**não é preciso configurar JSON**: o template já vem com Muuntaja (JSON automático),
Swagger em `/` e validação com `schema`. A rota fica assim:

```clojure
(ns api.handler
  (:require [compojure.api.sweet :refer :all]
            [ring.util.http-response :refer :all]
            [schema.core :as s]
            [api.regras :as regras]))

(def app
  (api
    {:swagger {:ui "/" :spec "/swagger.json"}}
    (context "/api" []
      (POST "/lista" []
        :body [corpo {:criancas [[s/Str]]}]
        (ok (regras/processarLista (:criancas corpo)))))))
```

Nesse caso o app só muda a URL: `http://localhost:3000/api/lista`.
