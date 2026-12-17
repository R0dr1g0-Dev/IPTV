// edits_t39_html.mjs — login, detalhe enriquecido, trailer, sheet de toque longo (T39)
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/index.html';
let s = fs.readFileSync(P, 'utf8');
const ok = [];
function rep(a, b) { const t = s.includes(a); s = s.replace(a, b); ok.push(t); }

/* 1 — sprite: copiar, info, sair */
rep(`    <symbol id="i-series" viewBox="0 0 24 24"><path d="M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z"/></symbol>
  </svg>`,
`    <symbol id="i-series" viewBox="0 0 24 24"><path d="M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z"/></symbol>
    <symbol id="i-copiar" viewBox="0 0 24 24"><path d="M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z"/></symbol>
    <symbol id="i-info" viewBox="0 0 24 24"><path d="M11 7h2v2h-2zm0 4h2v6h-2zm1-9C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z"/></symbol>
    <symbol id="i-sair" viewBox="0 0 24 24"><path d="M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z"/></symbol>
  </svg>`);

/* 2 — tela de login (overlay antes do boot) */
rep(`<body>
`, `<body>

  <div id="viewLogin" hidden>
    <form id="formLogin" autocomplete="on">
      <div class="marca">MeuApp <b>IPTV</b></div>
      <p class="dica">Entre com a conta Firebase do app</p>
      <label>E-mail
        <input id="cfgEmail" type="email" inputmode="email" autocomplete="email" placeholder="seu@email.com">
      </label>
      <label>Senha
        <input id="cfgSenha" type="password" autocomplete="current-password" placeholder="Sua senha">
      </label>
      <div id="loginErro" class="vazio" hidden></div>
      <button id="btnEntrar" type="submit" class="btnAssistir">Entrar</button>
    </form>
  </div>
`);

/* 3 — detalhe: sinopse + sugestões */
rep(`        <div id="detalheMeta"></div>`,
`        <div id="detalheMeta"></div>
        <div id="detalheSinopse" class="sinopse"></div>`);
rep(`        <div id="detalheLista"></div>`,
`        <div id="detalheLista"></div>
        <div id="detalheSugestoes" hidden>
          <h3>Sugestões</h3>
          <div id="sugRow" class="sugRow"></div>
        </div>`);

/* 4 — trailer overlay + sheet de toque longo */
rep(`  <div id="dlgSettings" hidden>`,
`  <div id="trailerOvl" hidden>
    <button id="btnFechaTrailer" class="focavel" title="Fechar"><svg class="ico"><use href="#i-voltar"/></svg></button>
    <iframe id="ifrTrailer" allow="autoplay; encrypted-media; picture-in-picture" allowfullscreen></iframe>
  </div>

  <div id="sheet" hidden>
    <div id="sheetItens"></div>
  </div>

  <div id="dlgSettings" hidden>`);

/* 5 — sair da conta nas configurações */
rep(`        <button id="btnCfgCancelar" class="focavel">Cancelar</button>`,
`        <button id="btnSair" class="focavel"><svg class="ico"><use href="#i-sair"/></svg>Sair</button>
        <button id="btnCfgCancelar" class="focavel">Cancelar</button>`);

/* 6 — script tmdb.js antes do app.js */
rep(`  <script src="js/app.js"></script>`,
`  <script src="js/tmdb.js"></script>
  <script src="js/app.js"></script>`);

fs.writeFileSync(P, s);
console.log('html =', ok.join(','));