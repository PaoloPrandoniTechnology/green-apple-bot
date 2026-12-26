#!/bin/bash
# Installa la ricerca per significato su un computer Debian o Ubuntu (circa 165 MB da scaricare, 500 MB di memoria). È facoltativa.
# Uso, da questa cartella: sudo bash installa.sh INDIRIZZO_DELLA_MEMORIA [PYTHON]      PYTHON: uno che ha già onnxruntime e tokenizers; se manca se ne prepara uno
set -euo pipefail
cd "$(dirname "$0")"
chi=${1:-}; py=${2:-}
[[ $chi =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}$ ]] || { echo "Uso: sudo bash installa.sh INDIRIZZO_DELLA_MEMORIA [PYTHON]"; exit 1; }
[ "$(id -u)" = 0 ] || { echo "Serve sudo."; exit 1; }
install -d /opt/significato
da=https://huggingface.co/hotchpotch/bekko-embedding-v1-a8m/resolve/c721113d59a1d91b447450324f51c4b3332c924a
prendi() { echo "$3  /opt/significato/$1" | sha256sum -c --status 2>/dev/null || { curl -fL -o "/opt/significato/$1.n" "$da/$2"; echo "$3  /opt/significato/$1.n" | sha256sum -c --status || { rm "/opt/significato/$1.n"; echo "File diverso da quello atteso: mi fermo."; exit 1; }; mv "/opt/significato/$1.n" "/opt/significato/$1"; }; }
prendi model.onnx onnx/model.onnx 96d8cc6199e96357b21b2fb12f6d7ffd2d4abc7b182fe94b5468fbd6dc819af7
prendi tokenizer.json tokenizer.json 8bd47075711f75a143d1b78e01a41cc65c1c591b00d3cfeffc23db07adce1392
if [ -z "$py" ]; then
  apt-get update -qq; DEBIAN_FRONTEND=noninteractive apt-get install -y -qq python3-venv >/dev/null
  python3 -m venv /opt/significato/venv && /opt/significato/venv/bin/pip install -q --no-cache-dir --only-binary :all: onnxruntime tokenizers numpy
  py=/opt/significato/venv/bin/python
fi
install -m 644 significato.py /opt/significato/
chmod -R a+rX /opt/significato
sed "s#INDIRIZZO#$chi#; s#=PYTHON #=$py #" significato.service > /etc/systemd/system/significato.service
systemctl daemon-reload; systemctl enable -q significato; systemctl restart significato
sleep 4; systemctl is-active -q significato || { journalctl -u significato -n 20 --no-pager; exit 1; }
echo "Fatto. Sul computer della memoria: echo http://$(hostname -I | cut -d' ' -f1):8100/ > /opt/memoria/dati/significato-indirizzo"
