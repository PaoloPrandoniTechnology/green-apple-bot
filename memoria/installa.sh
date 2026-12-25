#!/bin/bash
# Installa o aggiorna la memoria su un computer Debian, Ubuntu o Raspberry Pi OS. I ricordi non si toccano.
# Uso, da questa cartella: sudo bash installa.sh INDIRIZZO_DI_HOME_ASSISTANT     (per esempio 192.168.1.10)
# Per riconoscere anche le canzoni (serve internet, circa 60 MB): sudo MUSICA=si bash installa.sh INDIRIZZO. Una volta sola, poi resta.
set -euo pipefail
cd "$(dirname "$0")"
casa=${1:-}
[[ $casa =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}$ ]] || { echo "Uso: sudo bash installa.sh INDIRIZZO_DI_HOME_ASSISTANT, solo numeri: per esempio 192.168.1.10"; exit 1; }
[ "$(id -u)" = 0 ] || { echo "Serve sudo."; exit 1; }
command -v python3 >/dev/null || { apt-get update -qq; DEBIAN_FRONTEND=noninteractive apt-get install -y -qq python3 >/dev/null; }
id memoria >/dev/null 2>&1 || useradd -r memoria
# le prove girano con l'utente del servizio, mai da root; se una non passa ci si ferma qui, e il servizio di prima resta com'era
P=$(mktemp -d); cp -r ./*.py prove_notte "$P" 2>/dev/null || cp ./*.py "$P"; chmod -R a+rX "$P"
(cd "$P" && setpriv --reuid=memoria --regid=memoria --clear-groups env PYTHONDONTWRITEBYTECODE=1 python3 prova.py); rm -rf "$P"
install -d /opt/memoria
install -d -o memoria -g memoria -m 700 /opt/memoria/dati /copie
install -m 644 ./*.py /opt/memoria/
if [ "${MUSICA:-}" = si ]; then          # se non riesce tutto il resto funziona lo stesso
  { dpkg -s python3-venv >/dev/null 2>&1 || { apt-get update -qq; DEBIAN_FRONTEND=noninteractive apt-get install -y -qq python3-venv >/dev/null; }
    python3 -m venv /opt/memoria/shazam && /opt/memoria/shazam/bin/pip install -q --no-cache-dir --only-binary :all: shazamio==0.9.0; } || { rm -rf /opt/memoria/shazam; echo "Attenzione: il riconoscimento delle canzoni non si è installato."; }
fi
sed "s/^Environment=CASA=.*/Environment=CASA=$casa/" memoria-bot.service > /etc/systemd/system/memoria-bot.service
systemctl daemon-reload
systemctl enable -q memoria-bot
systemctl restart memoria-bot
sleep 2
systemctl is-active -q memoria-bot || { journalctl -u memoria-bot -n 20 --no-pager; exit 1; }
echo "Fatto. In local.properties dell'app:  memoria.url=http://$(hostname -I | cut -d' ' -f1):8098"
