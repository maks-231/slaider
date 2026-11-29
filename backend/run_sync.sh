#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

export PATH="/opt/python3.12/bin:$PATH"

if [ ! -d .venv ]; then
    echo "error: .venv not found in $(pwd) — run: /opt/python3.12/bin/python3.12 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt" >&2
    exit 1
fi

source .venv/bin/activate

if [ -f catalog.db ]; then
    backup="catalog.db.bak.$(date +%Y%m%d_%H%M%S)"
    cp catalog.db "$backup"
    echo "backed up catalog.db -> $backup"
fi

python3 -m app.sync.run
    