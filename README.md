# W.S. Finance

Finanças pessoais e patrimônio global: fluxo de caixa, contas e cartões, dívidas, hábitos com cofrinho, investimentos no Brasil, no exterior e em cripto.

## Instalar no Android

1. No celular, baixe **[ws-finance.apk](../../releases/latest/download/ws-finance.apk)**. O link sempre aponta para a versão mais nova.
2. Abra o arquivo. Se o Android pedir, permita "instalar apps desta fonte" para o navegador que você usou.
3. Entre com o seu e-mail e senha.
4. Em **Avisos no celular**, toque em **Ativar avisos neste celular** e permita as notificações.
5. Samsung: em Configurações › Apps › W.S. Finance › Bateria, escolha **Sem restrições**. Assim os avisos não atrasam.

Para atualizar, baixe o APK de novo e instale por cima. Os seus dados ficam no banco, não no celular.

## Versão web

Publicada pelo GitHub Pages a partir da pasta `web/`. Abre em qualquer navegador e pede login.

## Como funciona

- `web/`: o app (um único `index.html`), o manifest e o service worker.
- `android/`: o app Android em Kotlin. Ele abre a versão web num WebView e, a cada ~15 minutos, busca os avisos novos com um token só deste aparelho. O token não é a sessão de login nem a senha.
- `.github/workflows/`: `pages.yml` publica a versão web; `android.yml` compila o APK e o publica em Releases.
- Os avisos são montados no banco (Supabase) a cada 15 minutos: datas (salário, adiantamento, compra de dólar), faturas e contas, cotações, hábitos e resumo do dia.

## Segurança

O código só leva a chave **pública** (publishable) do Supabase. Todos os dados ficam protegidos por login e por regras do banco, onde cada linha pertence ao seu usuário. Sem login não se lê nada.
