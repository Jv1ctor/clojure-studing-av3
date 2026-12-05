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
                 [cheshire "5.8.1"]]      ; <- NOVO: JSON (usado direto no core e também pelo clj-http)
  :main ^:skip-aot app.core
  ...)
```

### 3.2 `app/src/app/core.clj`: menu (`cond`) + `repeatedly read` lazy + consumo da API

Versão simples: sem `do`, `try`, `catch` e `doall`.

```clojure
(ns app.core
  (:require [clj-http.client :as client]
            [cheshire.core :as json])                    ; <- cheshire usado direto
  (:gen-class))

(def apiUrl "http://localhost:3000/lista")

(defn lerCriancas [n]                                    ; mapv é ansioso: lê tudo agora, sem doall
  (mapv (fn [_] [(str (read)) (str (read))]) (range n)))

(defn consultarApi [input]
  (let [corpo    (json/generate-string {:criancas input})              ; mapa  -> texto JSON
        resposta (client/post apiUrl {:body corpo :content-type :json})]
    (json/parse-string (:body resposta) true)))                         ; texto JSON -> mapa com :keywords

(defn processarLista []
  (println "Digite N e, em seguida, as N linhas (ex: + Tininha):")
  (imprimirResultado (consultarApi (lerCriancas (read)))))

;; ---- Interface: menu com cond ----
(defn lerOpcao []
  (mostrarMenu)                 ; imprime "1 - Processar lista / 0 - Sair / Opcao: "
  (str (read)))                 ; lê a opção como texto: "1", "0", ...

(defn executarOpcao [opcao]
  (cond
    (= opcao "1") (processarLista)
    :else         (println "Opcao invalida:" opcao)))

;; ---- Sem loop/recur: sequência lazy infinita de opções ----
(defn -main [& args]
  (->> (repeatedly lerOpcao)        ; lazy e infinita: só lê a próxima opção quando precisa
       (take-while #(not= % "0"))   ; para quando a opção lida for "0"
       (map executarOpcao)          ; executa cada opção (também lazy)
       (dorun))                     ; força a sequência a rodar (sem guardar nada na memória)
  (println "Ate o proximo natal!")) ; o corpo do defn roda em ordem, então não precisa de do
```

**Como o "prompt infinito" funciona sem `loop`:**
- `(repeatedly lerOpcao)` descreve infinitas leituras, mas nada é lido até alguém pedir o próximo item.
- O `dorun` pede um item por vez → o `map` pede ao `take-while` → o `take-while` pede ao `repeatedly`,
  que mostra o menu e chama `read` → se não for `"0"`, o `executarOpcao` roda o `cond`.
- Quando chega o `"0"`, o `take-while` para, nenhuma opção a mais é lida e o `-main` imprime a despedida.
- A opção precisa ser **texto** (`(str (read))`): o `read` sozinho devolve o número `0`, e
  `(not= 0 "0")` é sempre `true`, ou seja, o menu nunca pararia.
- Isso funciona um item por vez porque `repeatedly` **não é chunked**. Uma seq chunked, como `(range 100)` ou um vetor, realizaria 32 itens de uma vez.

Observações:
- `mapv` (e não `map`) faz a leitura das crianças acontecer **na hora**. Com `map`, que é
  preguiçoso, seria preciso um `doall` para a leitura não acontecer depois, já fora do lugar certo.
- O vetor `[(str (read)) (str (read))]` é avaliado da esquerda para a direita: primeiro o
  `+`/`-`, depois o nome.
- `read` lê `+` e `Tininha` como **símbolos**; o `(str ...)` transforma em string antes de
  mandar para a API.
- Sem `try`/`catch`, se a API estiver fora do ar o programa para com `ConnectException`.

### 3.2.1 JSON: cheshire direto × conversão automática do clj-http

Há duas formas de enviar e receber JSON com o clj-http. As duas usam o cheshire. A
diferença é **quem** chama o cheshire.

**Forma 1, a usada no código: chamar o cheshire direto**

```clojure
(let [corpo    (json/generate-string {:criancas input})               ; mapa -> "{\"criancas\":[...]}"
      resposta (client/post apiUrl {:body corpo :content-type :json})]
  (json/parse-string (:body resposta) true))                          ; "{...}" -> {:nomes [...] ...}
```

**Forma 2, a alternativa comentada no `core.clj`: o clj-http converte sozinho**

```clojure
(:body (client/post apiUrl {:form-params  {:criancas input}   ; mapa Clojure
                            :content-type :json              ; clj-http transforma em JSON
                            :as           :json}))           ; clj-http lê a resposta como mapa
```

Na forma 2, o clj-http procura o cheshire no projeto e usa ele por baixo dos panos. Por
isso o `[cheshire "..."]` precisa estar no `project.clj` mesmo sem nenhum `require` dele:
sem a dependência, `:as :json` e `:content-type :json` com `:form-params` dão erro.

| O que faz | Forma 1 (cheshire direto) | Forma 2 (clj-http automático) |
|---|---|---|
| Mapa → JSON no envio | `:body (json/generate-string {...})` | `:form-params {...}` |
| Avisar a API que é JSON (cabeçalho) | `:content-type :json` | `:content-type :json` |
| JSON → mapa na resposta | `(json/parse-string (:body resposta) true)` | `:as :json` e depois `(:body resposta)` |
| `require` no `ns` | `[cheshire.core :as json]` | não precisa |

O resultado é o mesmo. Na forma 1 a conversão aparece no código; na forma 2 fica escondida
nas opções do clj-http. O `true` no `parse-string` faz as chaves virarem keywords
(`:nomes`), o mesmo que o `:as :json` faz.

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
| `clj-http: cheshire not found` / `:as :json` não funciona / `Could not locate cheshire/core` | Adicione `[cheshire "..."]` nas dependências do app (as duas formas da seção 3.2.1 precisam dele). |
| Menu nunca para ao digitar `0` | A opção foi lida como número. Use `(str (read))` para comparar com `"0"`. |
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
