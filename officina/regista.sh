#!/bin/bash
# Sul Proxmox: accende l'officina, le passa i difetti, installa la memoria nuova, controlla che funzioni e se no rimette quella di prima. Non esegue mai codice scritto dal modello:
# quello gira solo dentro i due contenitori. Uso: regista.sh notte | torna [VERSIONE] | nuova VERSIONE "TITOLO" < sorgenti.tgz | differenze | stato
set -uo pipefail
. /etc/officina.conf      # MEM, OFF e TG: i numeri dei contenitori; HA: indirizzo di Home Assistant; COPIE: dove salvare la storia delle versioni
exec 9>/run/officina.lock; flock -w 5400 9 || exit 1
dentro() { pct exec $MEM -- setpriv --reuid=memoria --regid=memoria --clear-groups sh -c "$1"; }     # la cartella la scrive la memoria: da root sull'host si potrebbe essere portati altrove con un collegamento
officina() { pct exec $OFF -- python3 /opt/officina/officina.py "$@"; }
campo() { python3 -c 'import json,sys
try: v=json.load(sys.stdin).get(sys.argv[1],"")
except Exception: v=""
print(v if isinstance(v,str) else json.dumps(v))' "$1"; }
fase() { officina stato | python3 -c 'import json,sys; d=json.load(sys.stdin); d["fase"]=sys.argv[1]; print(json.dumps(d,ensure_ascii=False))' "$1" | dentro 'mkdir -p /copie/officina && cat > /copie/officina/stato.json.n && mv -T /copie/officina/stato.json.n /copie/officina/stato.json'; }
accendi() { [ "$(pct status $OFF)" = "status: running" ] || { pct start $OFF; sleep 8; }; }
# finito: salva fuori la storia delle versioni e spegne
chiudi() { fase ""; pct exec $OFF -- git -C /opt/officina/sorgenti bundle create -q - --all > $COPIE/officina.bundle.n && mv $COPIE/officina.bundle.n $COPIE/officina.bundle; pct shutdown $OFF --timeout 60 || pct stop $OFF; }

# prima una copia dei ricordi, poi le prove (con l'utente del servizio), poi il controllo dal vivo
memoria() {
  dentro 'python3 -c "import sqlite3; a=sqlite3.connect(\"/opt/memoria/dati/memoria.db\"); b=sqlite3.connect(\"/copie/prima-officina.db\"); a.backup(b)"' || return 1
  pct exec $OFF -- tar -C /opt/officina/sorgenti/memoria -czf - . > /tmp/officina-m.tgz && pct push $MEM /tmp/officina-m.tgz /tmp/m.tgz || return 1
  rm -f /tmp/officina-m.tgz
  pct exec $MEM -- sh -c "rm -rf /tmp/m; mkdir /tmp/m && cd /tmp/m && tar xzf /tmp/m.tgz --no-same-owner && bash installa.sh $HA; e=\$?; rm -rf /tmp/m /tmp/m.tgz; exit \$e" >&2 || return 1
  sleep 5
  pct exec $MEM -- python3 - >&2 <<'P' || return 1
import json, subprocess, time, urllib.request
k = open("/opt/memoria/dati/chiave").read()
def chiedi(strada, d):
    t = time.time(); r = urllib.request.Request("http://127.0.0.1:8098" + strada, json.dumps(d).encode(), {"Authorization": "Bearer " + k})
    return json.loads(urllib.request.urlopen(r, timeout=8).read()), time.time() - t
for x in ("che cosa ti ricordi di me?", "come ti senti oggi?", "cosa hai imparato?"):
    r, t = chiedi("/ricorda", {"persona": "", "conv": "officina", "domanda": x}); assert "nota" in r and "carattere" in r and t < 1.5, (r.keys(), t)
assert "suoni" in chiedi("/suoni", {})[0]
u = subprocess.run("journalctl -u memoria-bot --since -30s --no-pager", shell=True, capture_output=True, text=True).stdout; assert "Traceback" not in u and "errore:" not in u
P
}

# Rimette una versione; se neanche quella si installa lo dice, e la memoria di adesso resta com'è
rimetti() {
  r=$(officina torna "$@"); echo "$r"
  [ "$(campo memoria <<< "$r")" = true ] || return 1
  memoria || { officina esito male "Non sono riuscito a rimettere la versione $1: serve una persona"; return 1; }
}

case ${1:-} in
  notte)
    acceso=$(dentro 'cat /copie/officina/acceso 2>/dev/null'); [ "$acceso" = si ] && acceso=true || acceso=false
    for i in 1 2 3 4 5 6; do pct exec $TG -- grep -q '"stato": "in preparazione' /opt/tg/stato.json || break; sleep 600; done          # il TG ha la precedenza
    problema=$(dentro 'cat /copie/officina/problema.json 2>/dev/null' | head -c 4000); [ -n "$problema" ] || problema=null
    # degli errori solo dove e che tipo: il testo può contenere cose di casa
    da=$(pct exec $MEM -- stat -c %Y /opt/memoria/memoria.py); ieri=$(date -d -24hours +%s)          # e solo quelli del programma in uso adesso
    errori=$(pct exec $MEM -- journalctl -u memoria-bot --since "@$((da > ieri ? da : ieri))" --no-pager -o cat | python3 -c 'import re,sys; print("\n".join(re.sub(r"^(\w+(\.\w+)*(Error|Exception)).*",r"\1",x.rstrip()) for x in sys.stdin if re.match(r"\s+File \"/opt/memoria|\w+(\.\w+)*(Error|Exception)\b",x))[-1500:])')
    accendi; fase "Sto controllando se c'è qualcosa da correggere"
    r=$(python3 -c 'import json,sys
try: p=json.loads(sys.argv[2])
except ValueError: p=None
print(json.dumps({"acceso":sys.argv[1]=="true","problema":p,"errori":sys.argv[3]}))' "$acceso" "$problema" "$errori" | officina notte); echo "$r"
    if [ "$(campo memoria <<< "$r")" = true ]; then
      prima=$(campo prima <<< "$r")
      if memoria; then [ -z "$prima" ] || officina esito bene ""
      elif [ -n "$prima" ]; then rimetti "$prima" "quella nuova non ha superato il controllo" scarta; fi
    fi
    dentro 'rm -f /copie/officina/problema.json'; chiudi ;;
  torna)
    v=${2:-$(dentro 'cat /copie/officina/torna 2>/dev/null' | head -c 20)}; dentro 'rm -f /copie/officina/torna'
    [[ $v =~ ^[0-9]+(\.[0-9]+){1,2}$ ]] || exit 1
    accendi; fase "Sto rimettendo la versione $v"; rimetti "$v"; chiudi ;;
  nuova) accendi; officina nuova "$2" "$3"; chiudi ;;
  differenze)      # che cosa ha cambiato da sola dall'ultima versione fatta a mano
    accendi; pct exec $OFF -- python3 -c 'import json,subprocess
v=json.load(open("/opt/officina/registro.json"))["versioni"]; m=max((x for x in v if not x["sua"]),key=lambda x:x["ora"]); u=next(x for x in v if x["stato"]=="in uso")
print("a mano:",m["versione"],"- in uso:",u["versione"],flush=True); subprocess.run(["git","-C","/opt/officina/sorgenti","diff","v"+m["versione"],"v"+u["versione"]])'; chiudi ;;
  stato) dentro 'cat /copie/officina/stato.json' ;;
  *) sed -n 2,3p "$0"; exit 1 ;;
esac
