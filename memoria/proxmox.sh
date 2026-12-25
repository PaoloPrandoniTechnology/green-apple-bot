#!/bin/bash
# Dal Proxmox, in questa cartella: crea un container Debian piccolo piccolo e ci installa la memoria.
# Uso: bash proxmox.sh INDIRIZZO_DI_HOME_ASSISTANT [INDIRIZZO_DEL_CONTAINER/24 GATEWAY]     senza indirizzo lo dà il router (DHCP)
# Per riconoscere anche le canzoni: MUSICA=si bash proxmox.sh …     Se servono: PONTE=vmbr1 DISCO=local-zfs MODELLI=local bash proxmox.sh …
set -euo pipefail
cd "$(dirname "$0")"
casa=${1:-}; ip=${2:-dhcp}; gw=${3:-}
[[ $casa =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}$ ]] || { sed -n 2,4p "$0"; exit 1; }
modelli=${MODELLI:-local}
modello=$(pveam list "$modelli" | awk '/debian-1[23]-standard/{print $1}' | tail -1)
if [ -z "$modello" ]; then
  pveam update >/dev/null
  nome=$(pveam available --section system | awk '/debian-13-standard/{print $2}' | tail -1)
  pveam download "$modelli" "$nome"; modello="$modelli:vztmpl/$nome"
fi
id=$(pvesh get /cluster/nextid)
pct create "$id" "$modello" --hostname memoria-bot --memory 256 --swap 256 --cores 1 --rootfs "${DISCO:-local-lvm}:3" --unprivileged 1 --features nesting=1 \
  --onboot 1 --timezone host --description "Memoria del bot Green Apple" --net0 "name=eth0,bridge=${PONTE:-vmbr0},ip=$ip${gw:+,gw=$gw}"
pct start "$id"
for _ in $(seq 30); do pct exec "$id" -- getent hosts deb.debian.org >/dev/null 2>&1 && break; sleep 2; done
tar c ./*.py installa.sh memoria-bot.service | pct exec "$id" -- bash -c 'mkdir -p /root/memoria-bot && tar x -C /root/memoria-bot'
pct exec "$id" -- env MUSICA="${MUSICA:-}" bash /root/memoria-bot/installa.sh "$casa"
echo "Container $id. Per aggiornare: copia i file nuovi e rilancia installa.sh dentro il container."
