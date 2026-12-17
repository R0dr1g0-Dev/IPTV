#!/usr/bin/env bash
# avisa.sh — push de notificações no Telegram (@R0MEU26).
# Uso: ./avisa.sh "mensagem"   (cmd, PowerShell e Git Bash)
# A mensagem vai por ARQUIVO temporário pro curl (argv do MSYS corromperia acentos).
TOKEN="9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc"
CHAT="1063084889"
MSG="${1:-@Drael: ping}"
TMP="$(dirname "$0")/.avisa_msg.tmp"
printf '%s' "$MSG" > "$TMP"
curl -s "https://api.telegram.org/bot${TOKEN}/sendMessage" -d chat_id="${CHAT}" --data-urlencode "text@${TMP}"
echo
rm -f "$TMP"
