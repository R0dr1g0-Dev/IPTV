#!/usr/bin/env bash
# avisa.sh — push de notificações no Telegram (@R0MEU26).
# Uso: ./avisa.sh "mensagem"   (cmd, PowerShell e Git Bash)
# A mensagem vai por ARQUIVO temporário pro curl (argv do MSYS corromperia acentos).
TOKEN="9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc"
CHAT="1063084889"
MSG="${1:-@Drael: ping}"
# @arquivo? → conteúdo do arquivo vira a mensagem (permite quebras de linha reais)
case "$MSG" in
  @*) [ -f "${MSG:1}" ] && MSG="$(cat "${MSG:1}")" ;;
esac
TMP="$(dirname "$0")/.avisa_msg.tmp"
# AVISA_CAP=arquivo → legenda/foto caption vem do arquivo (UTF-8 garantido)
if [ -n "$AVISA_CAP" ] && [ -f "$AVISA_CAP" ]; then MSG="$(cat "$AVISA_CAP")"; fi
# AVISA_FOTO=caminho.png → manda a FOTO; a mensagem (1º arg) vira legenda
if [ -n "$AVISA_FOTO" ] && [ -f "$AVISA_FOTO" ]; then
  curl -s "https://api.telegram.org/bot${TOKEN}/sendPhoto" -F chat_id="${CHAT}" -F photo="@${AVISA_FOTO}" ${AVISA_HTML:+-F parse_mode=HTML} --form-string "caption=$MSG"
  echo
  rm -f "$(dirname "$0")/_tmp/.drael_typing"
  exit 0
fi
printf '%s' "$MSG" > "$TMP"
EXTRA=""
case "$AVISA_HTML" in 1*|true*|sim*) EXTRA="-d parse_mode=HTML" ;; esac
curl -s "https://api.telegram.org/bot${TOKEN}/sendMessage" -d chat_id="${CHAT}" $EXTRA --data-urlencode "text@${TMP}"
echo
rm -f "$(dirname "$0")/_tmp/.drael_typing"
rm -f "$TMP"
